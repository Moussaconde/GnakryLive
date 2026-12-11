package com.gnakrylive.app.ui

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.DisposableEffect
import com.gnakrylive.app.R
import com.gnakrylive.app.domain.Layer
import com.gnakrylive.app.domain.ReportType
import com.gnakrylive.app.location.LocationProvider
import com.gnakrylive.app.ui.home.HomeScreen
import com.gnakrylive.app.ui.map.LayerScreen
import com.gnakrylive.app.ui.map.MapViewModel
import com.gnakrylive.app.ui.map.ReportDetailScreen
import com.gnakrylive.app.ui.map.ReportScreen
import com.gnakrylive.app.ui.map.SpeedTestScreen
import com.gnakrylive.app.ui.map.UiEvent
import com.gnakrylive.app.ui.places.AlertsScreen
import com.gnakrylive.app.ui.places.FavoriteAlertsScreen
import com.gnakrylive.app.ui.places.FavoritesScreen
import com.gnakrylive.app.ui.places.SettingsScreen
import com.gnakrylive.app.ui.theme.Glyph
import com.gnakrylive.app.ui.theme.Navy
import com.gnakrylive.app.ui.theme.Grey

/** Onglets du bas, toujours visibles : 5 gros boutons avec pictogramme et mot. */
enum class Tab(val glyph: Glyph, val label: Int, val layer: Layer?) {
    HOME(Glyph.HOME, R.string.tab_home, Layer.TRAFFIC),
    TRAFFIC(Glyph.CAR, R.string.tab_traffic, Layer.TRAFFIC),
    POWER(Glyph.BOLT, R.string.tab_power, Layer.POWER),
    NETWORK(Glyph.SIGNAL, R.string.tab_network, Layer.NETWORK),
    FAVORITES(Glyph.STAR, R.string.tab_favorites, null),
}

/**
 * Écrans ouverts par-dessus un onglet (pile simple, enregistrée en texte pour survivre
 * à une rotation) : « report:TRAFFIC », « speed », « alerts », « settings », « place:<id> ».
 */
private typealias Route = String

/**
 * Coque de l'appli après la première ouverture : onglets, écrans empilés, messages en bas.
 * Un seul [MapViewModel] partagé : un signalement fait depuis un onglet apparaît partout.
 */
@Composable
fun AppShell(onEditPlaces: () -> Unit, vm: MapViewModel = viewModel(), initialTab: Tab = Tab.HOME) {
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    var stack by rememberSaveable { mutableStateOf(listOf<Route>()) }
    val selected by vm.selected.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val push: (Route) -> Unit = { stack = stack + it }
    val pop: () -> Unit = { stack = stack.dropLast(1) }

    DisposableEffect(Unit) {
        vm.startRefreshing()
        onDispose { vm.stopRefreshing() }
    }
    LaunchedEffect(tab) { tab.layer?.let(vm::showLayer) }
    EventMessages(vm, snackbar)

    BackHandler(enabled = selected != null || stack.isNotEmpty() || tab != Tab.HOME) {
        when {
            selected != null -> vm.dismissReport()
            stack.isNotEmpty() -> pop()
            else -> tab = Tab.HOME
        }
    }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val top = stack.lastOrNull()
            when {
                selected != null -> ReportDetailScreen(selected!!, onVote = vm::vote, onClose = vm::dismissReport)
                top != null && top.startsWith("report:") ->
                    ReportScreen(Layer.valueOf(top.removePrefix("report:")), vm, onClose = pop)
                top == "speed" -> SpeedTestScreen(vm, onBack = pop)
                top == "alerts" -> AlertsScreen(vm, onBack = pop)
                top == "settings" -> SettingsScreen(vm, onBack = pop, onEditPlaces = onEditPlaces)
                top != null && top.startsWith("place:") ->
                    FavoriteAlertsScreen(vm, top.removePrefix("place:").toLong(), onBack = pop)
                else -> when (tab) {
                    Tab.HOME -> HomeScreen(
                        vm,
                        onOpenTab = { tab = it },
                        onEditPlaces = onEditPlaces,
                        onOpenAlerts = { push("alerts") },
                        onOpenSettings = { push("settings") },
                    )
                    Tab.TRAFFIC, Tab.POWER, Tab.NETWORK -> LayerScreen(
                        tab.layer!!,
                        vm,
                        onReport = { push("report:${tab.layer!!.name}") },
                        onSpeedTest = { push("speed") },
                    )
                    Tab.FAVORITES -> FavoritesScreen(vm, onEditPlaces = onEditPlaces, onOpenPlace = { push("place:$it") })
                }
            }
            // En haut, sous la barre de titre : le message ne cache jamais le gros bouton d'action du bas.
            SnackbarHost(snackbar, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(start = 12.dp, end = 12.dp, top = 64.dp))
        }
        NavigationBar(containerColor = Navy, modifier = Modifier.testTag("tabs")) {
            Tab.entries.forEach { t ->
                NavigationBarItem(
                    selected = t == tab && stack.isEmpty() && selected == null,
                    onClick = {
                        vm.dismissReport()
                        stack = emptyList()
                        tab = t
                    },
                    icon = { Icon(t.glyph.vector, contentDescription = null, modifier = Modifier.padding(bottom = 2.dp)) },
                    label = {
                        Text(
                            stringResource(t.label),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (t == tab) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.White,
                        selectedTextColor = Color.White,
                        indicatorColor = t.color(),
                        unselectedIconColor = Color(0xFFB8C2CF),
                        unselectedTextColor = Color(0xFFB8C2CF),
                    ),
                    modifier = Modifier.testTag("tab-${t.name.lowercase()}"),
                )
            }
        }
    }
}

/** Couleur de l'onglet : rouge trafic, vert courant, bleu réseau. */
fun Tab.color(): Color = when (this) {
    Tab.TRAFFIC -> com.gnakrylive.app.ui.theme.TrafficRed
    Tab.POWER -> com.gnakrylive.app.ui.theme.PowerGreen
    Tab.NETWORK -> com.gnakrylive.app.ui.theme.NetworkBlue
    else -> Color(0xFF2B4A6E)
}

/** Retours immédiats (vibration + message court) des signalements et des réponses « toujours là ? ». */
@Composable
private fun EventMessages(vm: MapViewModel, snackbar: SnackbarHostState) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    // Type à re-signaler si l'usager accorde la position depuis le message.
    var retryType by remember { mutableStateOf<ReportType?>(null) }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        val type = retryType
        retryType = null
        if (type != null && granted.values.any { it }) vm.report(type)
    }
    suspend fun show(e: UiEvent) {
        val res = context.resources
        // Un nouveau message remplace l'ancien : le retour reste immédiat.
        snackbar.currentSnackbarData?.dismiss()
        when (e) {
            is UiEvent.Reported -> {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                snackbar.showSnackbar(res.getString(if (e.queued) R.string.report_queued else R.string.report_sent), duration = SnackbarDuration.Short)
            }
            is UiEvent.NeedsLocation -> {
                val (text, action) = when (e.why) {
                    LocationProvider.Missing.NO_PERMISSION -> R.string.report_needs_location to R.string.report_allow_location
                    LocationProvider.Missing.DISABLED -> R.string.report_location_disabled to R.string.report_open_settings
                    LocationProvider.Missing.NOT_FOUND -> R.string.report_location_not_found to null
                }
                val r = snackbar.showSnackbar(res.getString(text), actionLabel = action?.let(res::getString), duration = SnackbarDuration.Long)
                if (r == SnackbarResult.ActionPerformed) {
                    if (e.why == LocationProvider.Missing.NO_PERMISSION) {
                        retryType = e.type
                        locationPermission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                    } else {
                        runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
                    }
                }
            }
            UiEvent.Failed -> snackbar.showSnackbar(res.getString(R.string.report_failed))
            is UiEvent.Voted -> {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                snackbar.showSnackbar(res.getString(R.string.vote_thanks))
            }
            UiEvent.AlreadyVoted -> snackbar.showSnackbar(res.getString(R.string.vote_already))
            UiEvent.OwnReport -> snackbar.showSnackbar(res.getString(R.string.vote_own_report))
            UiEvent.OutsideCity -> snackbar.showSnackbar(res.getString(R.string.report_outside_city))
            is UiEvent.TooSoon -> snackbar.showSnackbar(res.getString(R.string.report_too_soon, e.waitSeconds))
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(vm, lifecycleOwner) {
        // Seulement quand l'écran est visible : un message n'est jamais « consommé » en arrière-plan.
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            vm.events.collect { show(it) }
        }
    }
}
