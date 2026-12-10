package com.gnakrylive.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gnakrylive.app.R
import com.gnakrylive.app.domain.Layer
import com.gnakrylive.app.domain.NetworkQuality
import com.gnakrylive.app.ui.Tab
import com.gnakrylive.app.ui.components.GlyphIcon
import com.gnakrylive.app.ui.components.SectionTitle
import com.gnakrylive.app.ui.map.MapViewModel
import com.gnakrylive.app.ui.map.MapWithLocate
import com.gnakrylive.app.ui.map.verdictLabel
import com.gnakrylive.app.ui.places.AlertRow
import com.gnakrylive.app.ui.theme.Glyph
import com.gnakrylive.app.ui.theme.Navy
import com.gnakrylive.app.ui.theme.NetworkBlue
import com.gnakrylive.app.ui.theme.Page
import com.gnakrylive.app.ui.theme.PowerGreen
import com.gnakrylive.app.ui.theme.TrafficRed

/**
 * Accueil : mon quartier en grand, trois tuiles de couleur (trafic, courant, réseau) qui disent
 * l'essentiel sans lire, la carte du trafic, puis les 2 alertes les plus proches.
 */
@Composable
fun HomeScreen(
    vm: MapViewModel,
    onOpenTab: (Tab) -> Unit,
    onEditPlaces: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val marks by vm.marks.collectAsStateWithLifecycle()
    val power by vm.powerHere.collectAsStateWithLifecycle()
    val network by vm.networkHere.collectAsStateWithLifecycle()
    val alerts by vm.alerts.collectAsStateWithLifecycle()
    vm.quartierFlow.collectAsStateWithLifecycle().value // relit le nom si le quartier change

    Column(Modifier.fillMaxSize().background(Page)) {
        Column(
            Modifier.fillMaxWidth().background(Navy).statusBarsPadding().padding(start = 8.dp, end = 8.dp, bottom = 14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onOpenSettings, modifier = Modifier.size(52.dp).testTag("open-settings")) {
                    Icon(Glyph.MENU.vector, contentDescription = stringResource(R.string.open_settings), tint = Color.White)
                }
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(onClick = onEditPlaces)
                        .padding(horizontal = 6.dp, vertical = 4.dp).testTag("edit-places"),
                ) {
                    Text(stringResource(R.string.home_my_quartier), style = MaterialTheme.typography.bodyMedium, color = Color(0xFFB8C2CF))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            vm.quartierName ?: stringResource(R.string.home_choose_quartier),
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        GlyphIcon(Glyph.CHEVRON_DOWN, Color.White, 28.dp)
                    }
                }
                IconButton(onClick = onOpenAlerts, modifier = Modifier.size(52.dp).testTag("open-alerts")) {
                    Icon(Glyph.BELL.vector, contentDescription = stringResource(R.string.open_alerts), tint = Color.White)
                }
            }
            Row(Modifier.padding(start = 6.dp, end = 6.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val jams = state.reports.count { it.type != "road_clear" && it.type != "power_on" && it.type != "power_off" }
                Tile(
                    Glyph.CAR, stringResource(R.string.tab_traffic),
                    if (jams == 0) stringResource(R.string.tile_calm) else pluralStringResource(R.plurals.tile_reports, jams, jams),
                    TrafficRed, Modifier.weight(1f).testTag("tile-traffic"),
                ) { onOpenTab(Tab.TRAFFIC) }
                val s = power?.status
                Tile(
                    if (s?.on == false) Glyph.BOLT_OFF else Glyph.BOLT, stringResource(R.string.tab_power),
                    stringResource(
                        when (s?.on) {
                            true -> R.string.tile_power_on
                            false -> R.string.tile_power_off
                            null -> R.string.tile_unknown
                        }
                    ),
                    PowerGreen, Modifier.weight(1f).testTag("tile-power"),
                ) { onOpenTab(Tab.POWER) }
                Tile(
                    Glyph.SIGNAL, stringResource(R.string.tab_network),
                    network.firstOrNull()?.let { stringResource(verdictLabel(NetworkQuality.verdict(it.level))) }
                        ?: stringResource(R.string.tile_unknown),
                    NetworkBlue, Modifier.weight(1f).testTag("tile-network"),
                ) { onOpenTab(Tab.NETWORK) }
            }
        }
        MapWithLocate(
            vm,
            marks.filter { it.layer == Layer.TRAFFIC },
            Modifier.weight(1f).fillMaxWidth(),
        )
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle(stringResource(R.string.home_recent)) {
                TextButton(onClick = onOpenAlerts) { Text(stringResource(R.string.see_all), color = NetworkBlue, fontWeight = FontWeight.Bold) }
            }
            if (alerts.isEmpty()) {
                Text(stringResource(R.string.alerts_empty), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 8.dp))
            }
            alerts.take(2).forEach { AlertRow(it, vm::selectReport) }
        }
    }
}

/** Tuile de couleur : gros pictogramme, nom du thème, état en un mot. */
@Composable
private fun Tile(glyph: Glyph, title: String, status: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(color).clickable(onClick = onClick)
            .heightIn(min = 104.dp).padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { GlyphIcon(glyph, Color.White, 36.dp) }
        Text(title, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(status, style = MaterialTheme.typography.bodyMedium, color = Color.White, textAlign = TextAlign.Center, maxLines = 2)
    }
}
