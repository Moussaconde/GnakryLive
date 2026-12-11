package com.gnakrylive.app.ui.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gnakrylive.app.R
import com.gnakrylive.app.domain.Layer
import com.gnakrylive.app.domain.NetworkQuality
import com.gnakrylive.app.domain.Verdict
import com.gnakrylive.app.map.OsmMap
import com.gnakrylive.app.ui.components.CircleGlyph
import com.gnakrylive.app.ui.components.LegendItem
import com.gnakrylive.app.ui.components.Panel
import com.gnakrylive.app.ui.components.PrimaryButton
import com.gnakrylive.app.ui.components.TopBar
import com.gnakrylive.app.ui.theme.Glyph
import com.gnakrylive.app.ui.theme.Green
import com.gnakrylive.app.ui.theme.Grey
import com.gnakrylive.app.ui.theme.InkSoft
import com.gnakrylive.app.ui.theme.NetworkBlue
import com.gnakrylive.app.ui.theme.Orange
import com.gnakrylive.app.ui.theme.PowerGreen
import com.gnakrylive.app.ui.theme.Red
import com.gnakrylive.app.ui.theme.TrafficRed

/**
 * Onglet Trafic, Courant ou Réseau : la carte de cette seule couche, et en bas une carte
 * blanche avec la légende, l'état de mon quartier et un gros bouton d'action (zone du pouce).
 */
@Composable
fun LayerScreen(layer: Layer, vm: MapViewModel, onReport: () -> Unit, onSpeedTest: () -> Unit) {
    val marks by vm.marks.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        TopBar(
            stringResource(
                when (layer) {
                    Layer.TRAFFIC -> R.string.traffic_title
                    Layer.POWER -> R.string.power_title
                    Layer.NETWORK -> R.string.network_title
                }
            )
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            MapWithLocate(vm, marks.filter { it.layer == layer }, Modifier.fillMaxSize())
            if (pending > 0) {
                Panel(Modifier.align(Alignment.TopStart).padding(12.dp)) {
                    Text(
                        stringResource(R.string.pending_count, pending),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
        Panel(Modifier.fillMaxWidth().padding(12.dp).testTag("panel-${layer.name.lowercase()}")) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (layer) {
                    Layer.TRAFFIC -> {
                        Text(stringResource(R.string.legend_traffic), style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            LegendItem(Green, stringResource(R.string.legend_fluid))
                            LegendItem(Orange, stringResource(R.string.legend_slow))
                            LegendItem(Red, stringResource(R.string.legend_jam))
                        }
                        PrimaryButton(stringResource(R.string.report_cta_traffic), onReport, Modifier.testTag("report-open"), color = TrafficRed, glyph = Glyph.ADD)
                    }
                    Layer.POWER -> {
                        val power by vm.powerHere.collectAsStateWithLifecycle()
                        power?.let { PowerHereLine(it) }
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            LegendItem(Green, stringResource(R.string.legend_power_on))
                            LegendItem(Red, stringResource(R.string.legend_power_off))
                        }
                        PrimaryButton(stringResource(R.string.report_cta_power), onReport, Modifier.testTag("report-open"), color = PowerGreen, glyph = Glyph.ADD)
                    }
                    Layer.NETWORK -> {
                        NetworkSummary(vm)
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            LegendItem(Green, stringResource(R.string.verdict_good))
                            LegendItem(Orange, stringResource(R.string.verdict_ok))
                            LegendItem(Red, stringResource(R.string.verdict_poor))
                        }
                        PrimaryButton(stringResource(R.string.network_cta), onSpeedTest, Modifier.testTag("speedtest-open"), color = NetworkBlue, glyph = Glyph.SIGNAL)
                    }
                }
            }
        }
    }
}

/** Carte + bouton rond « revenir sur mon quartier ». */
@Composable
fun MapWithLocate(vm: MapViewModel, marks: List<com.gnakrylive.app.map.MapMark>, modifier: Modifier) {
    var recenter by remember { mutableIntStateOf(0) }
    Box(modifier) {
        OsmMap(marks = marks, center = vm.center, modifier = Modifier.fillMaxSize().clipToBounds().testTag("map"), onReportClick = vm::selectReport, recenter = recenter)
        SmallFloatingActionButton(
            onClick = { recenter++ },
            shape = CircleShape,
            containerColor = Color.White,
            contentColor = NetworkBlue,
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).size(52.dp).testTag("locate"),
        ) {
            Icon(Glyph.MY_LOCATION.vector, contentDescription = stringResource(R.string.my_location))
        }
    }
}

/** « Madina · Orange GN · Bon » : le meilleur opérateur de mon quartier d'un coup d'œil. */
@Composable
private fun NetworkSummary(vm: MapViewModel) {
    val scores by vm.networkHere.collectAsStateWithLifecycle()
    vm.quartierName?.let { Text(stringResource(R.string.network_here_title, it), style = MaterialTheme.typography.titleSmall) }
    val best = scores.firstOrNull()
    if (best == null) {
        Text(stringResource(R.string.network_here_empty), color = InkSoft, modifier = Modifier.testTag("network-empty"))
    } else {
        val v = NetworkQuality.verdict(best.level)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircleGlyph(Glyph.SIGNAL, verdictColor(v), 40.dp)
            Text(best.operator, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(stringResource(verdictLabel(v)), style = MaterialTheme.typography.titleMedium, color = verdictColor(v))
        }
    }
}

/** « Courant présent à Madina depuis 14:05 » : l'état de mon quartier d'un coup d'œil. */
@Composable
fun PowerHereLine(p: PowerHere) {
    val s = p.status
    val (glyph, color, text) = when {
        s == null -> Triple(Glyph.HELP, Grey, stringResource(R.string.power_here_unknown, p.quartier))
        // Heure inconnue (since absent) : on n'affiche pas une date de 1970.
        s.on && s.since <= 0 -> Triple(Glyph.BOLT, PowerGreen, stringResource(R.string.power_here_on_now, p.quartier))
        s.on -> Triple(Glyph.BOLT, PowerGreen, stringResource(R.string.power_here_on, p.quartier, formatSince(s.since)))
        s.since <= 0 -> Triple(Glyph.BOLT_OFF, Red, stringResource(R.string.power_here_off_now, p.quartier))
        else -> Triple(Glyph.BOLT_OFF, Red, stringResource(R.string.power_here_off, p.quartier, formatSince(s.since)))
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().testTag("power-here")) {
        CircleGlyph(glyph, color, 40.dp)
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 12.dp))
    }
}

fun verdictLabel(v: Verdict) = when (v) {
    Verdict.GOOD -> R.string.verdict_good
    Verdict.OK -> R.string.verdict_ok
    Verdict.POOR -> R.string.verdict_poor
}

fun speedLabel(v: Verdict) = when (v) {
    Verdict.GOOD -> R.string.speed_good
    Verdict.OK -> R.string.speed_ok
    Verdict.POOR -> R.string.speed_poor
}

fun verdictColor(v: Verdict) = when (v) {
    Verdict.GOOD -> Green
    Verdict.OK -> Orange
    Verdict.POOR -> Red
}

/** Heure seule si c'est aujourd'hui (« 14:05 »), sinon jour et heure (« 09/12 22:40 »). */
fun formatSince(epochSec: Long, now: Long = System.currentTimeMillis(), zone: java.util.TimeZone = java.util.TimeZone.getDefault()): String {
    val day = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.FRANCE).apply { timeZone = zone }
    val ms = epochSec * 1000
    val pattern = if (day.format(java.util.Date(ms)) == day.format(java.util.Date(now))) "HH:mm" else "dd/MM HH:mm"
    return java.text.SimpleDateFormat(pattern, java.util.Locale.FRANCE).apply { timeZone = zone }.format(java.util.Date(ms))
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
