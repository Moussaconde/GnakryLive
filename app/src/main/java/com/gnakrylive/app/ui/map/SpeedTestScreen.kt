package com.gnakrylive.app.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gnakrylive.app.R
import com.gnakrylive.app.domain.NetworkQuality
import com.gnakrylive.app.ui.components.BigRow
import com.gnakrylive.app.ui.components.Panel
import com.gnakrylive.app.ui.components.PrimaryButton
import com.gnakrylive.app.ui.components.SectionTitle
import com.gnakrylive.app.ui.components.TopBar
import com.gnakrylive.app.ui.theme.Green
import com.gnakrylive.app.ui.theme.Ink
import com.gnakrylive.app.ui.theme.InkSoft
import com.gnakrylive.app.ui.theme.Line
import com.gnakrylive.app.ui.theme.NetworkBlue
import com.gnakrylive.app.ui.theme.Orange
import com.gnakrylive.app.ui.theme.Page
import com.gnakrylive.app.ui.theme.Red

/**
 * Test de débit : grande jauge (rouge lent → vert rapide), un bouton, puis le classement
 * des opérateurs de mon quartier sur 7 jours (le meilleur en premier).
 */
@Composable
fun SpeedTestScreen(vm: MapViewModel, onBack: () -> Unit) {
    val speed by vm.speed.collectAsStateWithLifecycle()
    val scores by vm.networkHere.collectAsStateWithLifecycle()
    val done = speed.outcome as? SpeedOutcome.Done
    Column(Modifier.fillMaxSize().background(Page).testTag("speed-screen")) {
        TopBar(stringResource(R.string.speed_title), onBack = onBack, backLabel = stringResource(R.string.back))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Panel(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Gauge(done?.kbps, running = speed.running)
                    speed.outcome?.let { o ->
                        Text(
                            speedText(o),
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("speedtest-result"),
                        )
                    }
                    PrimaryButton(
                        stringResource(if (speed.running) R.string.speedtest_running else R.string.speed_start),
                        onClick = vm::runSpeedTest,
                        enabled = !speed.running,
                        color = NetworkBlue,
                        modifier = Modifier.testTag("speedtest"),
                    )
                }
            }
            SectionTitle(vm.quartierName?.let { stringResource(R.string.network_here_title, it) } ?: stringResource(R.string.network_title))
            if (scores.isEmpty()) {
                Text(stringResource(R.string.network_here_empty), color = InkSoft, modifier = Modifier.testTag("network-empty"))
            }
            scores.take(5).forEachIndexed { i, s ->
                val v = NetworkQuality.verdict(s.level)
                BigRow(
                    s.operator,
                    modifier = Modifier.testTag("operator-${s.operator}"),
                    leading = { Text("${i + 1}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.width(22.dp)) },
                    subtitle = stringResource(verdictLabel(v)) + (s.medianKbps?.let { " · " + NetworkQuality.formatKbps(it) } ?: ""),
                    trailing = {
                        Text(
                            String.format(java.util.Locale.FRANCE, "%.1f / 4", s.level),
                            style = MaterialTheme.typography.titleMedium,
                            color = verdictColor(v),
                        )
                    },
                )
            }
        }
    }
}

/** Jauge en arc : 0 à 10 Mb/s, aiguille remplie jusqu'au débit mesuré. */
@Composable
private fun Gauge(kbps: Int?, running: Boolean) {
    val fraction = ((kbps ?: 0) / 10_000f).coerceIn(0f, 1f)
    Box(Modifier.size(220.dp, 150.dp), contentAlignment = Alignment.BottomCenter) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 22.dp.toPx()
            val d = size.width - stroke
            val topLeft = Offset(stroke / 2, stroke / 2)
            drawArc(Line, 180f, 180f, false, topLeft, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
            if (fraction > 0f) {
                drawArc(
                    Brush.horizontalGradient(listOf(Red, Orange, Green)),
                    180f, 180f * fraction, false, topLeft, Size(d, d),
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = 8.dp)) {
            Text(
                when {
                    running -> "…"
                    kbps == null -> "—"
                    else -> String.format(java.util.Locale.FRANCE, "%.1f", kbps / 1000.0)
                },
                fontSize = 40.sp,
                fontWeight = FontWeight.Black,
                color = Ink,
            )
            Text("Mb/s · " + stringResource(R.string.speed_down), style = MaterialTheme.typography.bodyMedium, color = InkSoft)
        }
    }
}

@Composable
fun speedText(o: SpeedOutcome): String = when (o) {
    SpeedOutcome.Unavailable -> stringResource(R.string.speedtest_unavailable)
    is SpeedOutcome.TooSoon -> stringResource(R.string.speedtest_too_soon, o.waitMinutes)
    is SpeedOutcome.Done -> {
        val speed = NetworkQuality.formatKbps(o.kbps) + " — " + stringResource(speedLabel(NetworkQuality.speedVerdict(o.kbps)))
        if (o.wifi) stringResource(R.string.speedtest_wifi, speed)
        else stringResource(R.string.speedtest_result, o.operator ?: "?", o.tech ?: "?", speed)
    }
}

