package com.gnakrylive.app.ui.map

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.gnakrylive.app.location.LocationProvider
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gnakrylive.app.R
import com.gnakrylive.app.domain.Layer
import com.gnakrylive.app.domain.LiveReport
import com.gnakrylive.app.domain.NetworkQuality
import com.gnakrylive.app.domain.Verdict
import com.gnakrylive.app.domain.ReportType
import com.gnakrylive.app.map.MapLayers
import com.gnakrylive.app.map.OsmMap
import com.gnakrylive.app.ui.theme.Green
import com.gnakrylive.app.ui.theme.Orange
import com.gnakrylive.app.ui.theme.Red

@Composable
fun MapScreen(vm: MapViewModel = viewModel(), onEditPlaces: () -> Unit = {}) {
    val layers by vm.layers.collectAsStateWithLifecycle()
    val marks by vm.marks.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    val speed by vm.speed.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    DisposableEffect(Unit) {
        vm.startRefreshing()
        onDispose { vm.stopRefreshing() }
    }

    val reporting by vm.reporting.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val powerHere by vm.powerHere.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    // Type à re-signaler si l'usager accorde la position depuis le message.
    var retryType by remember { mutableStateOf<ReportType?>(null) }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        val type = retryType
        retryType = null
        if (type != null && granted.values.any { it }) vm.report(type)
    }
    suspend fun showEvent(e: UiEvent) {
        val res = context.resources
        // Un nouveau message remplace l'ancien : le retour reste immédiat.
        snackbar.currentSnackbarData?.dismiss()
        when (e) {
            is UiEvent.Reported -> {
                // Retour immédiat : vibration + message avec l'icône du signalement.
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                val msg = e.type.icon + " " + res.getString(if (e.queued) R.string.report_queued else R.string.report_sent)
                snackbar.showSnackbar(msg, duration = SnackbarDuration.Short)
            }
            is UiEvent.NeedsLocation -> {
                val (text, action) = when (e.why) {
                    LocationProvider.Missing.NO_PERMISSION -> R.string.report_needs_location to R.string.report_allow_location
                    LocationProvider.Missing.DISABLED -> R.string.report_location_disabled to R.string.report_open_settings
                    LocationProvider.Missing.NOT_FOUND -> R.string.report_location_not_found to null
                }
                val r = snackbar.showSnackbar(
                    "📍 " + res.getString(text),
                    actionLabel = action?.let(res::getString),
                    duration = SnackbarDuration.Long,
                )
                if (r == SnackbarResult.ActionPerformed) {
                    if (e.why == LocationProvider.Missing.NO_PERMISSION) {
                        retryType = e.type
                        locationPermission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                    } else {
                        runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
                    }
                }
            }
            UiEvent.Failed -> snackbar.showSnackbar("⚠️ " + res.getString(R.string.report_failed))
            is UiEvent.Voted -> {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                snackbar.showSnackbar((if (e.agree) "👍 " else "👎 ") + res.getString(R.string.vote_thanks))
            }
            UiEvent.AlreadyVoted -> snackbar.showSnackbar("✔️ " + res.getString(R.string.vote_already))
            UiEvent.OwnReport -> snackbar.showSnackbar("🙋 " + res.getString(R.string.vote_own_report))
            UiEvent.OutsideCity -> snackbar.showSnackbar("🗺️ " + res.getString(R.string.report_outside_city))
            is UiEvent.TooSoon -> snackbar.showSnackbar("⏳ " + res.getString(R.string.report_too_soon, e.waitSeconds))
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(vm, lifecycleOwner) {
        // Seulement quand l'écran est visible : un message n'est jamais « consommé » en arrière-plan.
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            vm.events.collect { e -> showEvent(e) }
        }
    }

    Box(Modifier.fillMaxSize()) {
        OsmMap(marks = marks, center = vm.center, modifier = Modifier.fillMaxSize().testTag("map"), onReportClick = vm::selectReport)

        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { LayerChips(layers, vm::selectLayer) }
                // Modifier mon quartier, mes lieux et la mesure réseau.
                val editLabel = stringResource(R.string.edit_places)
                androidx.compose.material3.FilledTonalIconButton(
                    onClick = onEditPlaces,
                    modifier = Modifier.testTag("edit-places")
                        .semantics { contentDescription = editLabel },
                ) { Text("⚙️", fontSize = 20.sp) }
            }
            if (pending > 0) {
                Text(
                    stringResource(R.string.pending_count, pending),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Box(Modifier.weight(1f))
            SnackbarHost(snackbar)
            selected?.let { r -> VoteCard(r, onVote = vm::vote, onClose = vm::dismissReport) }
            // La bulle de vote remplace le panneau du bas tant qu'elle est ouverte (petits écrans).
            layers.focus?.takeIf { selected == null }?.let { focus ->
                Surface(shape = RoundedCornerShape(20.dp), tonalElevation = 4.dp, shadowElevation = 6.dp) {
                    Box(Modifier.padding(12.dp).testTag("panel-${focus.name.lowercase()}")) {
                        when (focus) {
                            Layer.TRAFFIC -> ReportButtons(ReportType.of(focus), reporting) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                vm.report(it)
                            }
                            Layer.POWER -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                powerHere?.let { PowerHereLine(it) }
                                ReportButtons(ReportType.of(focus), reporting) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    vm.report(it)
                                }
                            }
                            Layer.NETWORK -> NetworkPanel(speed, vm)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Une puce par couche : appui = afficher la couche et ses boutons ;
 * nouvel appui sur la couche déjà au premier plan = la masquer.
 */
@Composable
private fun LayerChips(layers: MapLayers, onSelect: (Layer) -> Unit) {
    // Défile sur les petits écrans (320 dp, grandes polices) plutôt que de couper « Réseau ».
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            Layer.TRAFFIC to ("🚦 " + stringResource(R.string.layer_traffic)),
            Layer.POWER to ("💡 " + stringResource(R.string.layer_power)),
            Layer.NETWORK to ("📶 " + stringResource(R.string.layer_network)),
        ).forEach { (l, label) ->
            val visible = l in layers.visible
            FilterChip(
                selected = visible,
                onClick = { onSelect(l) },
                label = { Text(label, fontWeight = if (layers.focus == l) FontWeight.Bold else null) },
                modifier = Modifier.testTag("layer-${l.name.lowercase()}"),
            )
        }
    }
}

/** Gros boutons (≥ 72 dp), utilisables d'une main, avec icône lisible sans savoir lire. */
@Composable
private fun ReportButtons(types: List<ReportType>, reporting: ReportType?, onReport: (ReportType) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        types.chunked(if (types.size > 2) 3 else 2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { t ->
                    val bad = t == ReportType.POWER_OFF || (t.layer == Layer.TRAFFIC && t != ReportType.ROAD_CLEAR)
                    Button(
                        onClick = { onReport(t) },
                        enabled = reporting == null,
                        modifier = Modifier.weight(1f).height(84.dp).testTag("report-${t.code}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = if (bad) Red else Green),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (reporting == t) "⏳" else t.icon, fontSize = 28.sp)
                            Text(stringResource(t.label), fontSize = 13.sp, textAlign = TextAlign.Center, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NetworkPanel(speed: SpeedUi, vm: MapViewModel) {
    val scores by vm.networkHere.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        vm.quartierName?.let {
            Text(stringResource(R.string.network_here_title, it), style = MaterialTheme.typography.titleSmall)
        }
        if (scores.isEmpty()) {
            Text("❔ " + stringResource(R.string.network_here_empty), modifier = Modifier.testTag("network-empty"))
        }
        // Les 3 premiers suffisent (Orange, MTN, Cellcom…) ; le meilleur en premier.
        scores.take(3).forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().testTag("operator-${s.operator}")) {
                Text(s.operator, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(NetworkQuality.bars(s.level), color = verdictColor(NetworkQuality.verdict(s.level)), fontSize = 18.sp)
                Text(
                    " " + stringResource(verdictLabel(NetworkQuality.verdict(s.level))) +
                        (s.medianKbps?.let { " · " + NetworkQuality.formatKbps(it) } ?: ""),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        Button(
            onClick = vm::runSpeedTest,
            enabled = !speed.running,
            modifier = Modifier.fillMaxWidth().height(72.dp).testTag("speedtest"),
            shape = RoundedCornerShape(16.dp),
        ) {
            Text(if (speed.running) stringResource(R.string.speedtest_running) else "📶 " + stringResource(R.string.speedtest_button))
        }
        speed.outcome?.let { o ->
            Text(speedText(o), style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("speedtest-result"))
        }
    }
}

/** « 💡 Courant revenu à Madina depuis 14:05 » : l'état de mon quartier d'un coup d'œil. */
@Composable
private fun PowerHereLine(p: PowerHere) {
    val s = p.status
    val (icon, text) = when {
        s == null -> "❔" to stringResource(R.string.power_here_unknown, p.quartier)
        // Heure inconnue (since absent) : on n'affiche pas une date de 1970.
        s.on && s.since <= 0 -> "💡" to stringResource(R.string.power_here_on_now, p.quartier)
        s.on -> "💡" to stringResource(R.string.power_here_on, p.quartier, formatSince(s.since))
        s.since <= 0 -> "🕯️" to stringResource(R.string.power_here_off_now, p.quartier)
        else -> "🕯️" to stringResource(R.string.power_here_off, p.quartier, formatSince(s.since))
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().testTag("power-here")) {
        Text(icon, fontSize = 28.sp)
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 10.dp))
    }
}

/** Heure seule si c'est aujourd'hui (« 14:05 »), sinon jour et heure (« 09/12 22:40 »). */
fun formatSince(epochSec: Long, now: Long = System.currentTimeMillis(), zone: java.util.TimeZone = java.util.TimeZone.getDefault()): String {
    val day = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.FRANCE).apply { timeZone = zone }
    val ms = epochSec * 1000
    val pattern = if (day.format(java.util.Date(ms)) == day.format(java.util.Date(now))) "HH:mm" else "dd/MM HH:mm"
    return java.text.SimpleDateFormat(pattern, java.util.Locale.FRANCE).apply { timeZone = zone }.format(java.util.Date(ms))
}

@Composable
private fun speedText(o: SpeedOutcome): String = when (o) {
    SpeedOutcome.Unavailable -> stringResource(R.string.speedtest_unavailable)
    is SpeedOutcome.TooSoon -> "⏳ " + stringResource(R.string.speedtest_too_soon, o.waitMinutes)
    is SpeedOutcome.Done -> {
        val speed = NetworkQuality.formatKbps(o.kbps) + " — " + stringResource(speedLabel(NetworkQuality.speedVerdict(o.kbps)))
        if (o.wifi) stringResource(R.string.speedtest_wifi, speed)
        else stringResource(R.string.speedtest_result, o.operator ?: "?", o.tech ?: "?", speed)
    }
}

private fun verdictLabel(v: Verdict) = when (v) {
    Verdict.GOOD -> R.string.verdict_good
    Verdict.OK -> R.string.verdict_ok
    Verdict.POOR -> R.string.verdict_poor
}

private fun speedLabel(v: Verdict) = when (v) {
    Verdict.GOOD -> R.string.speed_good
    Verdict.OK -> R.string.speed_ok
    Verdict.POOR -> R.string.speed_poor
}

private fun verdictColor(v: Verdict) = when (v) {
    Verdict.GOOD -> Green
    Verdict.OK -> Orange
    Verdict.POOR -> Red
}

/** Question posée selon le type : « Toujours bouché ? », « Toujours coupé ? »… */
fun voteQuestion(type: String): Int = when (type) {
    "traffic_jam" -> R.string.vote_q_traffic_jam
    "accident" -> R.string.vote_q_accident
    "flooded" -> R.string.vote_q_flooded
    "police" -> R.string.vote_q_police
    "road_clear" -> R.string.vote_q_road_clear
    "power_off" -> R.string.vote_q_power_off
    "power_on" -> R.string.vote_q_power_on
    else -> R.string.vote_q_generic
}

/** Bulle de confirmation : deux très gros boutons, utilisables sans lire. */
@Composable
private fun VoteCard(report: LiveReport, onVote: (Boolean) -> Unit, onClose: () -> Unit) {
    val icon = ReportType.entries.firstOrNull { it.code == report.type }?.icon ?: "❓"
    Surface(
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("vote-card"),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(icon, fontSize = 32.sp)
                Text(
                    stringResource(voteQuestion(report.type)),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).padding(start = 12.dp),
                )
                TextButton(onClick = onClose, modifier = Modifier.testTag("vote-close")) { Text("✕", fontSize = 22.sp) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = { onVote(true) },
                    modifier = Modifier.weight(1f).height(72.dp).testTag("vote-yes"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Green),
                ) { Text("👍 " + stringResource(R.string.vote_yes), fontSize = 20.sp) }
                Button(
                    onClick = { onVote(false) },
                    modifier = Modifier.weight(1f).height(72.dp).testTag("vote-no"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Red),
                ) { Text("👎 " + stringResource(R.string.vote_no), fontSize = 20.sp) }
            }
        }
    }
}
