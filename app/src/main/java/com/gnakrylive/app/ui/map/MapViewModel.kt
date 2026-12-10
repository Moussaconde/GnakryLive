package com.gnakrylive.app.ui.map

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gnakrylive.app.App
import com.gnakrylive.app.domain.Layer
import com.gnakrylive.app.domain.LiveState
import com.gnakrylive.app.domain.ReportType
import com.gnakrylive.app.location.LocationProvider
import com.gnakrylive.app.map.MapLayers
import com.gnakrylive.app.map.MapMark
import com.gnakrylive.app.map.MapMarks
import com.gnakrylive.app.network.CellReader
import com.gnakrylive.app.network.SpeedTest
import com.gnakrylive.app.work.Schedules
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.osmdroid.util.GeoPoint

sealed interface UiEvent {
    data object Sent : UiEvent
    data object Queued : UiEvent
}

data class SpeedUi(val running: Boolean = false, val text: String? = null)

class MapViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    private val repo = app.reports

    private val _layers = MutableStateFlow(MapLayers.decode(app.settings.mapLayers))
    val layers: StateFlow<MapLayers> = _layers.asStateFlow()

    private val _state = MutableStateFlow(repo.cachedState())
    val state: StateFlow<LiveState> = _state.asStateFlow()

    /** Éléments à dessiner, recalculés quand l'état ou les couches changent. */
    val marks: StateFlow<List<MapMark>> = combine(_state, _layers) { s, l -> MapMarks.build(s, l.visible, app.quartiers) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Centre de la carte à l'ouverture : le quartier de l'usager. */
    val center: GeoPoint? = app.quartiers.resolve(app.settings.quartier)?.let { GeoPoint(it.lat, it.lon) }

    val pending: StateFlow<Int> = repo.pendingCount.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _events = MutableStateFlow<UiEvent?>(null)
    val events: StateFlow<UiEvent?> = _events.asStateFlow()

    private val _speed = MutableStateFlow(SpeedUi())
    val speed: StateFlow<SpeedUi> = _speed.asStateFlow()

    private var refreshJob: Job? = null

    fun selectLayer(l: Layer) {
        _layers.value = _layers.value.select(l)
        app.settings.mapLayers = _layers.value.encode()
    }

    /** Rafraîchit l'état toutes les 2 min tant que l'écran est visible (≈ 3 Ko par appel). */
    fun startRefreshing() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            while (isActive) {
                runCatching { repo.refreshState() }.onSuccess { _state.value = it }
                delay(120_000)
            }
        }
    }

    fun stopRefreshing() { refreshJob?.cancel() }

    fun report(type: ReportType) = viewModelScope.launch {
        val loc = LocationProvider.current(app)
        repo.report(type, loc?.latitude, loc?.longitude)
        _events.value = if (isOnline()) UiEvent.Sent else UiEvent.Queued
    }

    fun runSpeedTest(labelFormatter: (operator: String, tech: String, kbps: Int) -> String, unavailable: String) =
        viewModelScope.launch {
            _speed.value = SpeedUi(running = true)
            val cell = CellReader(app).read()
            val result = SpeedTest.run()
            if (result == null) {
                _speed.value = SpeedUi(text = unavailable)
                return@launch
            }
            // Sans SIM lisible (ex. Wi-Fi seul), on affiche le résultat sans l'enregistrer.
            cell?.toMeasurement(app.settings.quartier)
                ?.copy(downKbps = result.downKbps, latencyMs = result.latencyMs)
                ?.let {
                    app.db.measurements().add(it)
                    Schedules.syncNow(app)
                }
            _speed.value = SpeedUi(text = labelFormatter(cell?.operatorName ?: "?", cell?.tech ?: "?", result.downKbps))
        }

    fun consumeEvent() { _events.value = null }

    private fun isOnline(): Boolean {
        val cm = app.getSystemService(android.net.ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}
