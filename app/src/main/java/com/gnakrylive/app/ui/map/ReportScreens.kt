package com.gnakrylive.app.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gnakrylive.app.App
import com.gnakrylive.app.R
import com.gnakrylive.app.domain.Layer
import com.gnakrylive.app.domain.LiveReport
import com.gnakrylive.app.domain.ReportType
import com.gnakrylive.app.ui.components.BigRow
import com.gnakrylive.app.ui.components.CircleGlyph
import com.gnakrylive.app.ui.components.GlyphIcon
import com.gnakrylive.app.ui.components.Panel
import com.gnakrylive.app.ui.components.TopBar
import com.gnakrylive.app.ui.theme.Glyph
import com.gnakrylive.app.ui.theme.Green
import com.gnakrylive.app.ui.theme.InkSoft
import com.gnakrylive.app.ui.theme.NetworkBlue
import com.gnakrylive.app.ui.theme.Orange
import com.gnakrylive.app.ui.theme.Page
import com.gnakrylive.app.ui.theme.PowerGreen
import com.gnakrylive.app.ui.theme.Red
import com.gnakrylive.app.ui.theme.TrafficRed

/** Pictogramme d'un type de signalement (même dessin à l'écran et sur la carte). */
val ReportType.glyph: Glyph get() = Glyph.forEmoji(icon) ?: Glyph.HELP

/** Couleur d'un type : rouge = gênant, orange = prudence, bleu = eau/contrôle, vert = tout va bien. */
val ReportType.color: Color
    get() = when (this) {
        ReportType.TRAFFIC_JAM -> TrafficRed
        ReportType.ACCIDENT -> Orange
        ReportType.FLOODED -> NetworkBlue
        ReportType.POLICE -> Color(0xFF3949AB)
        ReportType.ROAD_CLEAR -> Green
        ReportType.POWER_OFF -> Red
        ReportType.POWER_ON -> PowerGreen
    }

/**
 * « Quel est le problème ? » : une grande ligne par type, un seul appui suffit.
 * La position est ajoutée toute seule ; l'écran se ferme et le message s'affiche sur la carte.
 */
@Composable
fun ReportScreen(layer: Layer, vm: MapViewModel, onClose: () -> Unit) {
    val reporting by vm.reporting.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val power = layer == Layer.POWER
    Column(Modifier.fillMaxSize().background(Page)) {
        TopBar(
            stringResource(if (power) R.string.report_title_power else R.string.report_title_traffic),
            onBack = onClose,
            backLabel = stringResource(R.string.back),
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                stringResource(if (power) R.string.report_q_power else R.string.report_q_traffic),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
            ReportType.of(layer).forEach { t ->
                BigRow(
                    stringResource(t.label),
                    modifier = Modifier.testTag("report-${t.code}"),
                    leading = { CircleGlyph(t.glyph, t.color, 48.dp) },
                    enabled = reporting == null,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        vm.report(t)
                        onClose()
                    },
                    trailing = { if (reporting == t) CircularProgressIndicator(Modifier.padding(4.dp)) },
                )
            }
            Text(
                if (power) stringResource(R.string.report_hint_power, vm.quartierName ?: "—") else stringResource(R.string.report_hint_traffic),
                style = MaterialTheme.typography.bodyMedium,
                color = InkSoft,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )
        }
        OutlinedButton(
            onClick = onClose,
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(56.dp),
            shape = RoundedCornerShape(14.dp),
        ) { Text(stringResource(R.string.cancel), style = MaterialTheme.typography.titleMedium) }
    }
}

/**
 * Détail d'un signalement touché sur la carte, et la question « Toujours bouché ? »
 * avec deux très gros boutons pouce levé / pouce baissé.
 */
@Composable
fun ReportDetailScreen(report: LiveReport, onVote: (Boolean) -> Unit, onClose: () -> Unit) {
    val type = ReportType.entries.firstOrNull { it.code == report.type }
    val app = LocalContext.current.applicationContext as App
    val near = app.quartiers.nearest(report.lat, report.lon)
    Column(Modifier.fillMaxSize().background(Page).testTag("vote-card")) {
        TopBar(stringResource(R.string.detail_title), onBack = onClose, backLabel = stringResource(R.string.back), backTag = "vote-close")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Panel(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        CircleGlyph(type?.glyph ?: Glyph.HELP, type?.color ?: InkSoft, 52.dp)
                        Column {
                            Text(type?.let { stringResource(it.label) } ?: "?", style = MaterialTheme.typography.titleLarge)
                            Text(
                                stringResource(if (report.confirmed) R.string.report_confirmed else R.string.report_unconfirmed),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (report.confirmed) Green else Orange,
                                fontWeight = FontWeight.SemiBold,
                            )
                            near?.let {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    GlyphIcon(Glyph.PIN, InkSoft, 18.dp)
                                    Text(stringResource(R.string.detail_near, it.nom), style = MaterialTheme.typography.bodyMedium, color = InkSoft)
                                }
                            }
                        }
                    }
                }
            }
            Panel(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(stringResource(voteQuestion(report.type)), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        VoteButton(Glyph.THUMB_UP, stringResource(R.string.vote_yes), Green, Modifier.weight(1f).testTag("vote-yes")) { onVote(true) }
                        VoteButton(Glyph.THUMB_DOWN, stringResource(R.string.vote_no), Red, Modifier.weight(1f).testTag("vote-no")) { onVote(false) }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoteButton(glyph: Glyph, label: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.height(88.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            GlyphIcon(glyph, Color.White, 36.dp)
            Text(label, style = MaterialTheme.typography.titleLarge, color = Color.White)
        }
    }
}
