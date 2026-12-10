package com.gnakrylive.app.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.gnakrylive.app.App
import com.gnakrylive.app.R
import com.gnakrylive.app.domain.FavoriteKind
import com.gnakrylive.app.domain.Quartier
import com.gnakrylive.app.domain.QuartierCatalog
import com.gnakrylive.app.location.LocationProvider
import com.gnakrylive.app.ui.onboarding.OnboardingState.Step
import kotlinx.coroutines.launch

/**
 * Première ouverture en 4 étapes courtes : bienvenue (langue), quartier,
 * lieux favoris (1 à 3), accord pour la mesure réseau.
 */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val app = LocalContext.current.applicationContext as App
    OnboardingFlow(OnboardingState(quartierId = app.quartiers.resolve(app.settings.quartier)?.id), onDone, onCancel = {})
}

/**
 * Modifier mon quartier, mes lieux et l'accord de mesure depuis la carte :
 * mêmes écrans que la première ouverture, pré-remplis, sans l'étape de bienvenue.
 */
@Composable
fun EditPlacesScreen(onDone: () -> Unit) {
    val app = LocalContext.current.applicationContext as App
    val initial by produceState<OnboardingState?>(null) {
        val favorites = app.db.favorites().list()
            .mapNotNull { f -> FavoriteKind.of(f.kind)?.let { k -> f.quartier?.let { k to it } } }
            .toMap()
        value = OnboardingState.forEdit(app.quartiers.resolve(app.settings.quartier)?.id, favorites, app.settings.networkMeasureConsent)
    }
    // Pendant la lecture des favoris (quelques ms) : « retour » ramène à la carte.
    BackHandler(enabled = initial == null) { onDone() }
    initial?.let { OnboardingFlow(it, onDone, onCancel = onDone) }
}

@Composable
private fun OnboardingFlow(initial: OnboardingState, onDone: () -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as App
    val catalog = app.quartiers
    val scope = rememberCoroutineScope()
    var state by rememberSaveable(stateSaver = StateSaver) { mutableStateOf(initial) }
    // Bouton « retour » du téléphone : étape précédente, ou quitter la modification.
    var saving by remember { mutableStateOf(false) }
    // Pendant l'enregistrement, « retour » est ignoré (sinon le bouton resterait bloqué).
    BackHandler(enabled = state.canGoBack || state.editing || saving) {
        if (saving) return@BackHandler
        if (state.canGoBack) state = state.back() else onCancel()
    }

    val finish: () -> Unit = {
        scope.launch {
            OnboardingSaver(app).save(state)
            onDone()
        }
    }
    // À la fin : position (pour placer les signalements) et, sur Android 13+, notifications (alertes).
    // Quel que soit le choix de l'usager, l'appli fonctionne ; on enregistre puis on ouvre la carte.
    val finalPermissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { finish() }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.onboarding_step, state.stepNumber, state.stepCount),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (state.step) {
                Step.WELCOME -> WelcomeStep()
                Step.QUARTIER -> QuartierStep(catalog, state.quartierId) { state = state.selectQuartier(it) }
                Step.FAVORITES -> FavoritesStep(catalog, state.favorites) { kind, id -> state = state.setFavorite(kind, id) }
                Step.MEASURE -> MeasureStep(state.measureConsent) { state = state.setMeasureConsent(it) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.canGoBack || state.editing) {
                OutlinedButton(
                    onClick = { if (state.canGoBack) state = state.back() else onCancel() },
                    enabled = !saving,
                    modifier = Modifier.weight(1f).height(64.dp).testTag("onboarding-back"),
                ) {
                    Text(stringResource(R.string.onboarding_back))
                }
            }
            Button(
                onClick = {
                    if (!state.isLast) {
                        state = state.next()
                    } else if (!saving) {
                        saving = true
                        // En modification, les permissions ont déjà été demandées à la première ouverture.
                        if (state.editing) {
                            finish()
                        } else {
                            finalPermissions.launch(
                                buildList {
                                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                                    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
                                }.toTypedArray()
                            )
                        }
                    }
                },
                enabled = state.canContinue && !saving,
                modifier = Modifier.weight(1f).height(64.dp),
            ) {
                Text(
                    stringResource(
                        when {
                            !state.isLast -> R.string.onboarding_next
                            state.editing -> R.string.edit_places_save
                            else -> R.string.onboarding_start
                        }
                    )
                )
            }
        }
    }
}

@Composable
private fun WelcomeStep() {
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("📍 " + stringResource(R.string.onboarding_title), style = MaterialTheme.typography.titleLarge)
        Text("🚦 💡 📶", fontSize = 40.sp)
        Text(stringResource(R.string.onboarding_intro), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.onboarding_language), style = MaterialTheme.typography.titleMedium)
        // Une seule langue au MVP ; d'autres (soussou, pular, malinké en audio) pourront s'ajouter ici.
        FilterChip(selected = true, onClick = {}, label = { Text("🇫🇷 " + stringResource(R.string.onboarding_language_fr)) })
    }
}

@Composable
private fun QuartierStep(catalog: QuartierCatalog, selectedId: String?, onSelect: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var locating by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }

    val locate: () -> Unit = {
        locating = true
        error = null
        scope.launch {
            val loc = LocationProvider.current(context)
            val found = loc?.let { catalog.nearest(it.latitude, it.longitude) }
            locating = false
            if (found != null) onSelect(found.id) else error = R.string.onboarding_location_failed
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) locate() else error = R.string.onboarding_location_denied
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("🏘️ " + stringResource(R.string.onboarding_quartier), style = MaterialTheme.typography.titleLarge)
        OutlinedButton(
            onClick = {
                if (LocationProvider.hasPermission(context)) locate()
                else permission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
            },
            enabled = !locating,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) {
            Text("📍 " + stringResource(if (locating) R.string.onboarding_locating else R.string.onboarding_use_location))
        }
        error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        QuartierPicker(catalog, selectedId, { id ->
            error = null
            onSelect(id)
        }, Modifier.weight(1f))
    }
}

/** Champ de recherche + liste des quartiers (gros éléments faciles à toucher). */
@Composable
fun QuartierPicker(catalog: QuartierCatalog, selectedId: String?, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(query) { catalog.search(query) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.onboarding_quartier_hint)) },
            leadingIcon = { Text("🔍") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("quartier-search"),
        )
        if (results.isEmpty()) Text(stringResource(R.string.onboarding_no_result))
        LazyColumn(Modifier.fillMaxWidth().testTag("quartier-list")) {
            items(results, key = { it.id }) { q ->
                QuartierRow(q, selected = q.id == selectedId) { onSelect(q.id) }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun QuartierRow(q: Quartier, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .testTag("quartier-${q.id}")
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (selected) "✅" else "⚪", fontSize = 22.sp)
        Column(Modifier.padding(start = 12.dp)) {
            Text(q.nom, style = MaterialTheme.typography.bodyLarge)
            Text(q.commune, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FavoritesStep(catalog: QuartierCatalog, favorites: Map<FavoriteKind, String>, onChange: (FavoriteKind, String?) -> Unit) {
    var editing by remember { mutableStateOf<FavoriteKind?>(null) }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("⭐ " + stringResource(R.string.onboarding_favorites_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.onboarding_favorites_body), style = MaterialTheme.typography.bodyLarge)
        FavoriteKind.entries.forEach { kind ->
            val q = catalog.byId(favorites[kind])
            Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.clickable { editing = kind }.padding(12.dp).testTag("favorite-${kind.code}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(kind.icon, fontSize = 32.sp)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(stringResource(kind.label()), style = MaterialTheme.typography.titleMedium)
                        Text(q?.nom ?: ("➕ " + stringResource(R.string.favorite_add)), style = MaterialTheme.typography.bodyLarge)
                    }
                    if (q != null) {
                        TextButton(onClick = { onChange(kind, null) }) { Text("✕ " + stringResource(R.string.favorite_remove)) }
                    }
                }
            }
        }
    }
    editing?.let { kind ->
        Dialog(onDismissRequest = { editing = null }) {
            Surface(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().fillMaxHeight(0.85f)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(kind.icon + " " + stringResource(R.string.favorite_pick_title), style = MaterialTheme.typography.titleMedium)
                    QuartierPicker(catalog, favorites[kind], { id ->
                        onChange(kind, id)
                        editing = null
                    }, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MeasureStep(consent: Boolean, onConsent: (Boolean) -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("📶 " + stringResource(R.string.onboarding_measure_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.onboarding_measure_body), style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Switch(checked = consent, onCheckedChange = onConsent, modifier = Modifier.testTag("measure-switch"))
            Text(stringResource(R.string.onboarding_measure_yes), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

fun FavoriteKind.label(): Int = when (this) {
    FavoriteKind.HOME -> R.string.favorite_home
    FavoriteKind.WORK -> R.string.favorite_work
    FavoriteKind.SHOP -> R.string.favorite_shop
}

/** Conserve la progression si l'écran est recréé (rotation, appli mise en arrière-plan). */
private val StateSaver = Saver<OnboardingState, String>(
    save = { s ->
        listOf(
            s.step.name,
            s.quartierId.orEmpty(),
            s.favorites.entries.joinToString(";") { "${it.key.code}=${it.value}" },
            s.measureConsent.toString(),
            s.editing.toString(),
        ).joinToString("|")
    },
    restore = { raw ->
        val p = raw.split("|")
        OnboardingState(
            step = Step.valueOf(p[0]),
            quartierId = p[1].ifEmpty { null },
            favorites = p[2].split(";").filter { it.isNotEmpty() }.mapNotNull { e ->
                val (k, v) = e.split("=", limit = 2)
                FavoriteKind.of(k)?.let { it to v }
            }.toMap(),
            measureConsent = p[3].toBoolean(),
            editing = p.getOrNull(4).toBoolean(),
        )
    },
)
