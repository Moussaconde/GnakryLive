package com.gnakrylive.app.ui.map

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gnakrylive.app.App
import com.gnakrylive.app.domain.Layer
import com.gnakrylive.app.domain.LiveReport
import com.gnakrylive.app.domain.LiveState
import com.gnakrylive.app.domain.ReportPolicy
import com.gnakrylive.app.domain.ReportType
import com.gnakrylive.app.location.LocationProvider
import com.gnakrylive.app.map.MapLayers
import com.gnakrylive.app.map.MapMark
import com.gnakrylive.app.map.MapMarks
import com.gnakrylive.app.network.CellReader
import com.gnakrylive.app.network.SpeedTest
import com.gnakrylive.app.work.Schedules
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.osmdroid.util.GeoPoint

sealed interface UiEvent {
    /** Signalement enregistré ; [queued] = pas de réseau, envoi automatique plus tard. */
    data class Reported(val type: ReportType, val queued: Boolean) : UiEvent
    /** Trafic sans position : [type] est re-signalé automatiquement si l'usager accorde la permission. */
    data class NeedsLocation(val type: ReportType, val why: LocationProvider.Missing) : UiEvent
    data object OutsideCity : UiEvent
    data class TooSoon(val waitSeconds: Int) : UiEvent
    data object Failed : UiEvent
    /** Réponse « toujours là ? » enregistrée ; [agree] = oui. */
    data class Voted(val agree: Boolean) : UiEvent
    data object AlreadyVoted : UiEvent
    data object OwnReport : UiEvent
}

/** [status] null = aucune info récente pour ce quartier. */
data class PowerHere(val quartier: String, val status: com.gnakrylive.app.domain.PowerStatus?)

/** Résultat du test de débit, mis en forme par l'écran. */
sealed interface SpeedOutcome {
    /** [operator]/[tech] null si la SIM n'est pas lisible ; [wifi] = mesuré en Wi-Fi (non partagé). */
    data class Done(val operator: String?, val tech: String?, val kbps: Int, val wifi: Boolean) : SpeedOutcome
    data object Unavailable : SpeedOutcome
    data class TooSoon(val waitMinutes: Int) : SpeedOutcome
}

data class SpeedUi(val running: Boolean = false, val outcome: SpeedOutcome? = null)

class MapViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    private val repo = app.reports

    private val _layers = MutableStateFlow(MapLayers.decode(app.settings.mapLayers))
    val layers: StateFlow<MapLayers> = _layers.asStateFlow()

    private val _state = MutableStateFlow(repo.cachedState())
    val state: StateFlow<LiveState> = _state.asStateFlow()

    /** Mon quartier, relu à chaque ouverture de la carte (il peut changer depuis ⚙️). */
    private val _quartier = MutableStateFlow(app.settings.quartier)

    /**
     * Mes signalements en file d'attente, affichés tout de suite sur la carte ;
     * sans position (courant), ils sont placés au centre du quartier déclaré.
     */
    private val mine = repo.pendingReports.map { list ->
        list.mapNotNull { p ->
            val q = app.quartiers.resolve(p.quartier)
            val lat = p.lat ?: q?.lat ?: return@mapNotNull null
            val lon = p.lon ?: q?.lon ?: return@mapNotNull null
            LiveReport(0, p.type, lat, lon, false)
        }
    }

    /** Éléments à dessiner, recalculés quand l'état, les couches ou mes signalements changent. */
    val marks: StateFlow<List<MapMark>> = combine(_state, _layers, mine) { s, l, m -> MapMarks.build(s, l.visible, app.quartiers, m) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Signalement touché sur la carte : la bulle « Toujours bouché ? oui / non » s'affiche. */
    private val _selected = MutableStateFlow<LiveReport?>(null)
    val selected: StateFlow<LiveReport?> = _selected.asStateFlow()

    fun selectReport(id: Long) {
        val r = _state.value.reports.firstOrNull { it.id == id } ?: return
        val refusal = when {
            r.mine -> UiEvent.OwnReport
            repo.hasVoted(id) -> UiEvent.AlreadyVoted
            else -> null
        }
        if (refusal != null) {
            _selected.value = null
            _events.trySend(refusal)
            return
        }
        _selected.value = r
    }

    fun dismissReport() { _selected.value = null }

    fun vote(agree: Boolean) {
        val r = _selected.value ?: return
        _selected.value = null
        viewModelScope.launch {
            val event = try {
                if (repo.vote(r.id, agree, clock())) UiEvent.Voted(agree) else UiEvent.AlreadyVoted
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                UiEvent.Failed
            }
            _events.send(event)
        }
    }

    /** Le courant dans mon quartier, affiché en tête du panneau « Courant ». */
    val powerHere: StateFlow<PowerHere?> = combine(_state, _quartier) { s, raw ->
        // Clé serveur = id du référentiel, ou texte déclaré par les anciennes versions.
        app.quartiers.resolve(raw)?.let { q -> PowerHere(q.nom, s.power[q.id] ?: raw?.let { s.power[it] }) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Type en cours de signalement (recherche de la position) : boutons désactivés pendant ce temps. */
    private val _reporting = MutableStateFlow<ReportType?>(null)
    val reporting: StateFlow<ReportType?> = _reporting.asStateFlow()

    /** Remplaçables dans les tests. */
    internal var locate: suspend () -> Pair<Double, Double>? = {
        LocationProvider.current(app, timeoutMs = 6_000)?.let { it.latitude to it.longitude }
    }
    internal var clock: () -> Long = System::currentTimeMillis
    internal var online: () -> Boolean = ::isOnline
    internal var whyNoLocation: () -> LocationProvider.Missing = { LocationProvider.whyMissing(app) }

    /** Centre de la carte à l'ouverture : le quartier de l'usager. */
    /** Relu à chaque ouverture de la carte : suit un changement de quartier fait depuis ⚙️. */
    val center: GeoPoint? get() = app.quartiers.resolve(app.settings.quartier)?.let { GeoPoint(it.lat, it.lon) }

    val pending: StateFlow<Int> = repo.pendingCount.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** Événements à afficher une seule fois (message en bas de l'écran). */
    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events: Flow<UiEvent> = _events.receiveAsFlow()

    private val _speed = MutableStateFlow(SpeedUi())
    val speed: StateFlow<SpeedUi> = _speed.asStateFlow()

    private var refreshJob: Job? = null

    /** Mes lieux favoris (maison, travail, boutique), à jour dès qu'ils changent. */
    val places: StateFlow<List<com.gnakrylive.app.data.local.Favorite>> = app.db.favorites().all()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Ce qui se passe près de chez moi : courant de mes quartiers, puis signalements proches. */
    val alerts: StateFlow<List<com.gnakrylive.app.domain.Alert>> = combine(_state, _quartier, places) { s, q, favs ->
        com.gnakrylive.app.domain.Alerts.build(s, app.quartiers, listOf(q) + favs.map { it.quartier })
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Onglet Trafic, Courant ou Réseau : la carte ne montre que cette couche. */
    fun showLayer(l: Layer) {
        if (_layers.value.visible != setOf(l)) _layers.value = MapLayers(setOf(l), l)
    }

    /** Alerte « courant » d'un lieu activée ou coupée (abonnement push mis à jour). */
    fun setPowerAlert(place: com.gnakrylive.app.data.local.Favorite, on: Boolean) {
        viewModelScope.launch {
            app.db.favorites().upsert(place.copy(alertPower = on))
            runCatching { app.syncPushTopics() }
        }
    }

    /** Mesure réseau automatique (réglages). */
    private val _measure = MutableStateFlow(app.settings.networkMeasureConsent)
    val measure: StateFlow<Boolean> = _measure.asStateFlow()

    fun setMeasure(on: Boolean) {
        app.settings.networkMeasureConsent = on
        _measure.value = on
        if (on) Schedules.enableNetworkMeasure(app) else Schedules.disableNetworkMeasure(app)
    }

    /** Quartier de l'usager (id ou ancien texte), pour l'en-tête et les écrans. */
    val quartierFlow: StateFlow<String?> = _quartier.asStateFlow()

    fun selectLayer(l: Layer) {
        _layers.value = _layers.value.select(l)
        app.settings.mapLayers = _layers.value.encode()
    }

    /** Rafraîchit l'état toutes les 2 min tant que l'écran est visible (≈ 3 Ko par appel). */
    fun startRefreshing() {
        _quartier.value = app.settings.quartier
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            while (isActive) {
                runCatching { repo.refreshState() }.onSuccess { _state.value = it }
                delay(120_000)
            }
        }
    }

    fun stopRefreshing() { refreshJob?.cancel() }

    init {
        // La bulle se ferme si son signalement a disparu de la carte (expiré, démenti).
        viewModelScope.launch {
            _state.collect { s -> _selected.value?.let { sel -> if (s.reports.none { it.id == sel.id }) _selected.value = null } }
        }
    }

    init {
        // Dès qu'un envoi réussit (la file diminue), on recharge l'état : mon signalement
        // passe de « en attente » à « sur la carte » sans attendre 2 min.
        viewModelScope.launch {
            var previous = Int.MAX_VALUE
            repo.pendingCount.collect { n ->
                if (n < previous && previous != Int.MAX_VALUE) runCatching { repo.refreshState() }.onSuccess { _state.value = it }
                previous = n
            }
        }
    }

    /**
     * Signalement en 1 geste : position automatique, contrôles locaux, mise en file d'attente.
     * Un seul signalement à la fois ; l'anti double appui est vérifié avant d'attendre la position.
     */
    fun report(type: ReportType) {
        if (_reporting.value != null) return
        _reporting.value = type
        viewModelScope.launch {
            val event = try {
                decideAndQueue(type)
            } catch (e: CancellationException) {
                _reporting.value = null
                throw e
            } catch (e: Exception) {
                // Ex. permission retirée pendant la recherche de position : pas de plantage.
                UiEvent.Failed
            }
            // Boutons réactivés AVANT d'annoncer le résultat : un nouvel appui juste après
            // le message n'est jamais ignoré en silence.
            _reporting.value = null
            _events.send(event)
        }
    }

    private suspend fun decideAndQueue(type: ReportType): UiEvent {
        ReportPolicy.waitSeconds(clock(), repo.lastReportedAt(type))?.let { return UiEvent.TooSoon(it) }
        val loc = locate()
        val now = clock()
        return when (val d = ReportPolicy.decide(type, loc?.first, loc?.second, now, repo.lastReportedAt(type))) {
            ReportPolicy.Decision.Accept -> {
                repo.report(type, loc?.first, loc?.second, now)
                UiEvent.Reported(type, queued = !online())
            }
            ReportPolicy.Decision.NeedsLocation -> UiEvent.NeedsLocation(type, whyNoLocation())
            ReportPolicy.Decision.OutsideCity -> UiEvent.OutsideCity
            is ReportPolicy.Decision.TooSoon -> UiEvent.TooSoon(d.waitSeconds)
        }
    }

    /** Remplaçables dans les tests. */
    internal var speedTest: suspend () -> com.gnakrylive.app.network.SpeedResult? = { SpeedTest.run() }
    internal var readCell: () -> com.gnakrylive.app.network.CellSnapshot? = { CellReader(app).read() }
    internal var onCellular: () -> Boolean = ::isCellular

    val quartierName: String? get() = _quartier.value?.let { raw -> app.quartiers.resolve(raw)?.nom ?: raw }

    /** Réseau de mon quartier sur 7 jours, meilleur opérateur en premier. */
    val networkHere: StateFlow<List<com.gnakrylive.app.domain.OperatorScore>> = combine(_state, _quartier) { s, raw ->
        com.gnakrylive.app.domain.NetworkQuality.forQuartier(s, listOf(app.quartiers.resolve(raw)?.id, raw))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /**
     * Test de débit léger (≈ 0,25 Mo), au plus un toutes les [SPEED_TEST_GAP_MS] pour tenir le budget data.
     * Le résultat n'est partagé que s'il est mesuré sur le réseau mobile et si l'usager a accepté la mesure.
     */
    fun runSpeedTest() {
        if (_speed.value.running) return
        val now = clock()
        val elapsed = now - app.settings.lastSpeedTestAt
        if (elapsed in 0 until SPEED_TEST_GAP_MS) {
            val minutes = ((SPEED_TEST_GAP_MS - elapsed + 59_999) / 60_000).toInt()
            _speed.value = SpeedUi(outcome = SpeedOutcome.TooSoon(minutes))
            return
        }
        _speed.value = SpeedUi(running = true)
        // Compté dès le départ : un test interrompu a déjà consommé des données.
        app.settings.lastSpeedTestAt = now
        viewModelScope.launch {
            val outcome = try {
                val cellular = onCellular()
                val cell = if (cellular) readCell() else null
                val result = speedTest()
                if (result == null) {
                    SpeedOutcome.Unavailable
                } else {
                    if (cell != null && app.settings.networkMeasureConsent) {
                        app.db.measurements().add(
                            cell.toMeasurement(app.settings.quartier).copy(downKbps = result.downKbps, latencyMs = result.latencyMs)
                        )
                        Schedules.syncNow(app)
                    }
                    SpeedOutcome.Done(cell?.operatorName, cell?.tech, result.downKbps, wifi = !cellular)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SpeedOutcome.Unavailable
            }
            _speed.value = SpeedUi(outcome = outcome)
        }
    }

    private fun isCellular(): Boolean {
        val cm = app.getSystemService(android.net.ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR)
    }

    private fun isOnline(): Boolean {
        val cm = app.getSystemService(android.net.ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private companion object {
        const val SPEED_TEST_GAP_MS = 10 * 60_000L
    }
}
