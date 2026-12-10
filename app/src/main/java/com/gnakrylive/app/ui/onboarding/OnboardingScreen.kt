package com.gnakrylive.app.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.gnakrylive.app.App
import com.gnakrylive.app.R
import com.gnakrylive.app.domain.FavoriteKind
import com.gnakrylive.app.domain.Quartier
import com.gnakrylive.app.domain.QuartierCatalog
import com.gnakrylive.app.location.LocationProvider
import com.gnakrylive.app.ui.components.CircleGlyph
import com.gnakrylive.app.ui.components.GlyphIcon
import com.gnakrylive.app.ui.components.Panel
import com.gnakrylive.app.ui.components.PrimaryButton
import com.gnakrylive.app.ui.components.StepDots
import com.gnakrylive.app.ui.components.TopBar
import com.gnakrylive.app.ui.onboarding.OnboardingState.Step
import com.gnakrylive.app.ui.places.color
import com.gnakrylive.app.ui.places.glyph
import com.gnakrylive.app.ui.theme.Glyph
import com.gnakrylive.app.ui.theme.Green
import com.gnakrylive.app.ui.theme.InkSoft
import com.gnakrylive.app.ui.theme.Navy
import com.gnakrylive.app.ui.theme.NetworkBlue
import com.gnakrylive.app.ui.theme.Page
import com.gnakrylive.app.ui.theme.PowerGreen
import com.gnakrylive.app.ui.theme.TrafficRed
import kotlinx.coroutines.launch

/**
 * Première ouverture : écran de présentation, puis 5 étapes courtes (bienvenue, quartier,
 * 1 à 3 lieux favoris, accord pour la mesure réseau, « c'est parti »).
 */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val app = LocalContext.current.applicationContext as App
    var started by rememberSaveable { mutableStateOf(false) }
    if (!started) {
        SplashScreen(onStart = { started = true })
    } else {
        OnboardingFlow(OnboardingState(quartierId = app.quartiers.resolve(app.settings.quartier)?.id), onDone, onCancel = { started = false })
    }
}

/** Présentation sur fond bleu nuit : repère, nom de l'appli, les 3 thèmes en couleur, « Commencer ». */
@Composable
private fun SplashScreen(onStart: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Navy).safeDrawingPadding().padding(24.dp).testTag("splash"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(112.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
            GlyphIcon(Glyph.PIN, TrafficRed, 80.dp)
        }
        Spacer(Modifier.height(20.dp))
        Text("CONAKRY", fontSize = 40.sp, fontWeight = FontWeight.Black, color = Color.White, letterSpacing = 1.sp)
        Text("EN DIRECT", fontSize = 40.sp, fontWeight = FontWeight.Black, color = Color(0xFF4CC264), letterSpacing = 1.sp)
        Spacer(Modifier.height(10.dp))
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = Color(0xFFFF6B5E))) { append(stringResource(R.string.tab_traffic)) }
                append("  •  ")
                withStyle(SpanStyle(color = Color(0xFF4CC264))) { append(stringResource(R.string.tab_power)) }
                append("  •  ")
                withStyle(SpanStyle(color = Color(0xFF6FA8FF))) { append(stringResource(R.string.tab_network)) }
            },
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.splash_tagline), color = Color.White, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.weight(1.3f))
        PrimaryButton(stringResource(R.string.onboarding_start), onStart, Modifier.testTag("splash-start"), color = PowerGreen)
    }
}

/**
 * Modifier mon quartier, mes lieux et l'accord de mesure depuis l'appli :
 * mêmes écrans que la première ouverture, pré-remplis, sans bienvenue ni « c'est parti ».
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
    // Pendant la lecture des favoris (quelques ms) : « retour » ramène à l'appli.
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
    var saving by remember { mutableStateOf(false) }
    // Bouton « retour » du téléphone : étape précédente, ou quitter.
    // Pendant l'enregistrement, « retour » est ignoré (sinon le bouton resterait bloqué).
    BackHandler {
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
    // Quel que soit le choix de l'usager, l'appli fonctionne ; on enregistre puis on ouvre l'appli.
    val finalPermissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { finish() }
    val complete: () -> Unit = {
        if (!saving) {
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
    }
    val advance: () -> Unit = { if (state.isLast) complete() else state = state.next() }

    Column(Modifier.fillMaxSize().background(Color.White)) {
        TopBar(
            stringResource(
                when (state.step) {
                    Step.WELCOME -> R.string.onboarding_step_welcome
                    Step.QUARTIER -> R.string.onboarding_step_quartier
                    Step.FAVORITES -> R.string.onboarding_step_favorites
                    Step.MEASURE -> R.string.onboarding_step_measure
                    Step.DONE -> R.string.onboarding_step_done
                }
            ),
            onBack = { if (state.canGoBack) state = state.back() else onCancel() },
            backLabel = stringResource(R.string.onboarding_back),
        )
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
            when (state.step) {
                Step.WELCOME -> WelcomeStep()
                Step.QUARTIER -> QuartierStep(catalog, state.quartierId) { state = state.selectQuartier(it) }
                Step.FAVORITES -> FavoritesStep(catalog, state.favorites) { kind, id -> state = state.setFavorite(kind, id) }
                Step.MEASURE -> MeasureStep(
                    editing = state.editing,
                    consent = state.measureConsent,
                    onConsent = { state = state.setMeasureConsent(it) },
                    saving = saving,
                    onAccept = { state = state.setMeasureConsent(true); advance() },
                    onLater = { state = state.setMeasureConsent(false); advance() },
                )
                Step.DONE -> DoneStep()
            }
        }
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!state.editing) StepDots(state.stepNumber - 1, state.stepCount)
            // La mesure réseau a ses deux boutons à elle (« J'accepte » / « Plus tard »).
            // En modification, un interrupteur et « Enregistrer » à la place.
            if (state.step != Step.MEASURE || state.editing) {
                PrimaryButton(
                    stringResource(
                        when {
                            state.step == Step.DONE -> R.string.onboarding_done_cta
                            state.editing && state.isLast -> R.string.edit_places_save
                            else -> R.string.onboarding_next
                        }
                    ),
                    onClick = advance,
                    enabled = state.canContinue && !saving,
                    modifier = Modifier.testTag("onboarding-next"),
                )
            }
        }
    }
}

@Composable
private fun WelcomeStep() {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.size(168.dp).clip(CircleShape).background(Page), contentAlignment = Alignment.Center) {
            GlyphIcon(Glyph.PIN, PowerGreen, 96.dp)
        }
        Text(stringResource(R.string.onboarding_welcome_title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(stringResource(R.string.onboarding_intro), style = MaterialTheme.typography.bodyLarge, color = InkSoft, textAlign = TextAlign.Center)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            CircleGlyph(Glyph.CAR, TrafficRed, 56.dp)
            CircleGlyph(Glyph.BOLT, PowerGreen, 56.dp)
            CircleGlyph(Glyph.SIGNAL, NetworkBlue, 56.dp)
        }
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
        Text(stringResource(R.string.onboarding_quartier_question), style = MaterialTheme.typography.titleLarge)
        OutlinedButton(
            onClick = {
                if (LocationProvider.hasPermission(context)) locate()
                else permission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
            },
            enabled = !locating,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
        ) {
            GlyphIcon(Glyph.MY_LOCATION, NetworkBlue, 22.dp, Modifier.padding(end = 10.dp))
            Text(
                stringResource(if (locating) R.string.onboarding_locating else R.string.onboarding_use_location),
                style = MaterialTheme.typography.titleMedium,
                color = NetworkBlue,
            )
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
            leadingIcon = { GlyphIcon(Glyph.SEARCH, InkSoft) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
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
            .background(if (selected) Color(0xFFE8F5EC) else Color.Transparent)
            .heightIn(min = 60.dp)
            .clickable(onClick = onClick)
            .testTag("quartier-${q.id}")
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) CircleGlyph(Glyph.CHECK, Green, 32.dp) else CircleGlyph(Glyph.PIN, Color(0xFFC5CDD6), 32.dp)
        Column(Modifier.padding(start = 12.dp)) {
            Text(q.nom, style = MaterialTheme.typography.titleMedium, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
            Text(q.commune, style = MaterialTheme.typography.bodyMedium, color = InkSoft)
        }
    }
}

@Composable
private fun FavoritesStep(catalog: QuartierCatalog, favorites: Map<FavoriteKind, String>, onChange: (FavoriteKind, String?) -> Unit) {
    var editing by remember { mutableStateOf<FavoriteKind?>(null) }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.onboarding_favorites_short), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.onboarding_favorites_body), style = MaterialTheme.typography.bodyLarge, color = InkSoft)
        FavoriteKind.entries.forEach { kind ->
            val q = catalog.byId(favorites[kind])
            Panel(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.clickable { editing = kind }.heightIn(min = 76.dp).padding(horizontal = 14.dp, vertical = 10.dp).testTag("favorite-${kind.code}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircleGlyph(kind.glyph, kind.color, 48.dp)
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(stringResource(kind.label), style = MaterialTheme.typography.titleMedium)
                        if (q != null) Text(q.nom, style = MaterialTheme.typography.bodyLarge, color = InkSoft)
                    }
                    if (q != null) {
                        TextButton(onClick = { onChange(kind, null) }) { Text(stringResource(R.string.favorite_remove), color = InkSoft) }
                    } else {
                        Text(stringResource(R.string.favorite_add), color = NetworkBlue, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
    }
    editing?.let { kind ->
        Dialog(onDismissRequest = { editing = null }) {
            Surface(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().fillMaxHeight(0.85f)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircleGlyph(kind.glyph, kind.color, 36.dp)
                        Text(stringResource(R.string.favorite_pick_title), style = MaterialTheme.typography.titleMedium)
                    }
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
private fun MeasureStep(
    editing: Boolean,
    consent: Boolean,
    onConsent: (Boolean) -> Unit,
    saving: Boolean,
    onAccept: () -> Unit,
    onLater: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(120.dp).clip(CircleShape).background(Page), contentAlignment = Alignment.Center) {
            GlyphIcon(Glyph.PHONE, Navy, 64.dp)
            GlyphIcon(Glyph.SIGNAL, NetworkBlue, 26.dp, Modifier.align(Alignment.Center).padding(start = 0.dp))
        }
        Text(stringResource(R.string.onboarding_measure_title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(stringResource(R.string.onboarding_measure_body), style = MaterialTheme.typography.bodyLarge, color = InkSoft, textAlign = TextAlign.Center)
        if (editing) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                androidx.compose.material3.Switch(
                    checked = consent,
                    onCheckedChange = onConsent,
                    colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = Green),
                    modifier = Modifier.testTag("measure-switch"),
                )
                Text(stringResource(R.string.onboarding_measure_yes), style = MaterialTheme.typography.titleMedium)
            }
        } else {
            PrimaryButton(stringResource(R.string.onboarding_measure_accept), onAccept, Modifier.testTag("measure-accept"), enabled = !saving, color = PowerGreen)
            TextButton(onClick = onLater, enabled = !saving, modifier = Modifier.heightIn(min = 52.dp).testTag("measure-later")) {
                Text(stringResource(R.string.onboarding_measure_later), style = MaterialTheme.typography.titleMedium, color = NetworkBlue)
            }
        }
    }
}

@Composable
private fun DoneStep() {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        CircleGlyph(Glyph.CHECK, PowerGreen, 120.dp)
        Text(stringResource(R.string.onboarding_done_title), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Text(stringResource(R.string.onboarding_done_body), style = MaterialTheme.typography.bodyLarge, color = InkSoft, textAlign = TextAlign.Center)
    }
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
