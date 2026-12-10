package com.gnakrylive.app.ui.places

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gnakrylive.app.App
import com.gnakrylive.app.R
import com.gnakrylive.app.domain.Alert
import com.gnakrylive.app.domain.FavoriteKind
import com.gnakrylive.app.domain.QuartierCatalog
import com.gnakrylive.app.ui.components.BigRow
import com.gnakrylive.app.ui.components.CircleGlyph
import com.gnakrylive.app.ui.components.GlyphIcon
import com.gnakrylive.app.ui.components.TopBar
import com.gnakrylive.app.ui.map.MapViewModel
import com.gnakrylive.app.ui.map.color
import com.gnakrylive.app.ui.map.formatSince
import com.gnakrylive.app.ui.map.glyph
import com.gnakrylive.app.ui.theme.Glyph
import com.gnakrylive.app.ui.theme.Green
import com.gnakrylive.app.ui.theme.InkSoft
import com.gnakrylive.app.ui.theme.Navy
import com.gnakrylive.app.ui.theme.NetworkBlue
import com.gnakrylive.app.ui.theme.Orange
import com.gnakrylive.app.ui.theme.Page
import com.gnakrylive.app.ui.theme.PowerGreen
import com.gnakrylive.app.ui.theme.Red
import com.gnakrylive.app.ui.theme.TrafficRed

val FavoriteKind.glyph: Glyph
    get() = when (this) {
        FavoriteKind.HOME -> Glyph.HOME
        FavoriteKind.WORK -> Glyph.WORK
        FavoriteKind.SHOP -> Glyph.SHOP
    }

val FavoriteKind.color
    get() = when (this) {
        FavoriteKind.HOME -> PowerGreen
        FavoriteKind.WORK -> Orange
        FavoriteKind.SHOP -> NetworkBlue
    }

/** Une alerte en une ligne : pastille, phrase courte, précision en gris. Un signalement s'ouvre au toucher. */
@Composable
fun AlertRow(alert: Alert, onOpenReport: (Long) -> Unit) {
    when (alert) {
        is Alert.Power -> BigRow(
            stringResource(if (alert.on) R.string.alert_power_on else R.string.alert_power_off, alert.quartier.nom),
            leading = { CircleGlyph(if (alert.on) Glyph.BOLT else Glyph.BOLT_OFF, if (alert.on) PowerGreen else Red, 44.dp) },
            subtitle = alert.since.takeIf { it > 0 }?.let { stringResource(R.string.alert_since, formatSince(it)) },
        )
        is Alert.Report -> BigRow(
            alert.quartier?.let { stringResource(R.string.alert_report_at, stringResource(alert.type.label), it.nom) }
                ?: stringResource(alert.type.label),
            leading = { CircleGlyph(alert.type.glyph, alert.type.color, 44.dp) },
            subtitle = stringResource(if (alert.report.confirmed) R.string.report_confirmed else R.string.report_unconfirmed),
            onClick = { onOpenReport(alert.report.id) },
            trailing = { GlyphIcon(Glyph.CHEVRON_RIGHT, InkSoft) },
        )
    }
}

/** Toutes les alertes : courant de mes quartiers, puis signalements du plus proche au plus lointain. */
@Composable
fun AlertsScreen(vm: MapViewModel, onBack: () -> Unit) {
    val alerts by vm.alerts.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(Page)) {
        TopBar(stringResource(R.string.alerts_title), onBack = onBack, backLabel = stringResource(R.string.back))
        if (alerts.isEmpty()) {
            Text(stringResource(R.string.alerts_empty), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(16.dp))
        }
        LazyColumn(Modifier.testTag("alerts-list"), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(alerts) { AlertRow(it, vm::selectReport) }
        }
    }
}

/** Mes lieux (maison, travail, boutique) avec l'état du courant et le trafic autour de chacun. */
@Composable
fun FavoritesScreen(vm: MapViewModel, onEditPlaces: () -> Unit, onOpenPlace: (Long) -> Unit) {
    val places by vm.places.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    val catalog = (LocalContext.current.applicationContext as App).quartiers
    Column(Modifier.fillMaxSize().background(Page)) {
        TopBar(stringResource(R.string.favorites_title), action = {
            TextButton(onClick = onEditPlaces, modifier = Modifier.testTag("favorites-edit")) {
                Text(stringResource(R.string.favorites_edit), color = NetworkBlue, fontWeight = FontWeight.Bold)
            }
        })
        Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            places.sortedBy { FavoriteKind.of(it.kind)?.ordinal ?: 9 }.forEach { f ->
                val kind = FavoriteKind.of(f.kind) ?: return@forEach
                val q = catalog.resolve(f.quartier)
                val p = q?.let { state.power[it.id] ?: state.power[it.nom] }
                val near = q?.let { qq ->
                    state.reports.count { r ->
                        r.type != "power_on" && r.type != "power_off" &&
                            QuartierCatalog.distanceKm(qq.lat, qq.lon, r.lat, r.lon) <= 1.5
                    }
                } ?: 0
                val status = buildList {
                    when (p?.on) {
                        true -> add(stringResource(R.string.tile_power_on))
                        false -> add(stringResource(R.string.tile_power_off) + (p.since.takeIf { it > 0 }?.let { " · " + formatSince(it) } ?: ""))
                        null -> {}
                    }
                    if (near > 0) add(pluralStringResource(R.plurals.favorite_reports_near, near, near))
                }.joinToString(" · ")
                BigRow(
                    stringResource(kind.label) + " · " + (q?.nom ?: f.label),
                    modifier = Modifier.testTag("place-${kind.code}"),
                    leading = { CircleGlyph(kind.glyph, kind.color, 48.dp) },
                    subtitle = status.ifEmpty { stringResource(R.string.tile_unknown) },
                    titleColor = com.gnakrylive.app.ui.theme.Ink,
                    onClick = { onOpenPlace(f.id) },
                    trailing = {
                        if (f.alertPower) GlyphIcon(Glyph.BELL, Navy, 22.dp)
                        GlyphIcon(Glyph.CHEVRON_RIGHT, InkSoft)
                    },
                )
            }
            if (places.size < 3) {
                BigRow(
                    stringResource(R.string.favorite_add),
                    leading = { CircleGlyph(Glyph.ADD, InkSoft, 48.dp) },
                    onClick = onEditPlaces,
                )
            }
        }
    }
}

/** Alertes d'un lieu : pour l'instant, la coupure et le retour du courant. */
@Composable
fun FavoriteAlertsScreen(vm: MapViewModel, placeId: Long, onBack: () -> Unit) {
    val places by vm.places.collectAsStateWithLifecycle()
    val place = places.firstOrNull { it.id == placeId }
    val kind = place?.let { FavoriteKind.of(it.kind) }
    val catalog = (LocalContext.current.applicationContext as App).quartiers
    val name = place?.let { catalog.resolve(it.quartier)?.nom ?: it.label } ?: ""
    Column(Modifier.fillMaxSize().background(Page)) {
        TopBar(
            stringResource(R.string.favorite_alerts_title, kind?.let { stringResource(it.label) } ?: ""),
            onBack = onBack,
            backLabel = stringResource(R.string.back),
        )
        if (place != null) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BigRow(
                    stringResource(R.string.favorite_alert_power),
                    modifier = Modifier.testTag("alert-power"),
                    leading = { CircleGlyph(Glyph.BOLT, PowerGreen, 44.dp) },
                    subtitle = stringResource(R.string.favorite_alert_power_hint, name),
                    onClick = { vm.setPowerAlert(place, !place.alertPower) },
                    trailing = {
                        Switch(
                            checked = place.alertPower,
                            onCheckedChange = { vm.setPowerAlert(place, it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = Green),
                        )
                    },
                )
            }
        }
    }
}

/** Réglages : mon quartier et mes lieux, mesure réseau, langue, version. */
@Composable
fun SettingsScreen(vm: MapViewModel, onBack: () -> Unit, onEditPlaces: () -> Unit) {
    val measure by vm.measure.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
    Column(Modifier.fillMaxSize().background(Page)) {
        TopBar(stringResource(R.string.settings_title), onBack = onBack, backLabel = stringResource(R.string.back))
        Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BigRow(
                stringResource(R.string.edit_places),
                modifier = Modifier.testTag("settings-places"),
                leading = { CircleGlyph(Glyph.PIN, TrafficRed, 44.dp) },
                subtitle = vm.quartierName,
                onClick = onEditPlaces,
                trailing = { GlyphIcon(Glyph.CHEVRON_RIGHT, InkSoft) },
            )
            BigRow(
                stringResource(R.string.settings_measure),
                modifier = Modifier.testTag("settings-measure"),
                leading = { CircleGlyph(Glyph.SIGNAL, NetworkBlue, 44.dp) },
                subtitle = stringResource(R.string.settings_measure_hint),
                onClick = { vm.setMeasure(!measure) },
                trailing = { Switch(checked = measure, onCheckedChange = vm::setMeasure, colors = SwitchDefaults.colors(checkedTrackColor = Green)) },
            )
            BigRow(
                stringResource(R.string.settings_language),
                leading = { CircleGlyph(Glyph.LANGUAGE, Navy, 44.dp) },
                subtitle = stringResource(R.string.onboarding_language_fr),
            )
            BigRow(
                stringResource(R.string.settings_about),
                leading = { CircleGlyph(Glyph.INFO, InkSoft, 44.dp) },
                subtitle = stringResource(R.string.app_name) + " · " + stringResource(R.string.settings_version, version),
            )
        }
    }
}
