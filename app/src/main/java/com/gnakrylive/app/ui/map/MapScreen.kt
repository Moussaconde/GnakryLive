package com.gnakrylive.app.ui.map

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gnakrylive.app.R
import com.gnakrylive.app.domain.Layer
import com.gnakrylive.app.domain.ReportType
import com.gnakrylive.app.map.OsmMap
import com.gnakrylive.app.ui.theme.Green
import com.gnakrylive.app.ui.theme.Red

@Composable
fun MapScreen(vm: MapViewModel = viewModel()) {
    val layer by vm.layer.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    val event by vm.events.collectAsStateWithLifecycle()
    val speed by vm.speed.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    DisposableEffect(Unit) {
        vm.startRefreshing()
        onDispose { vm.stopRefreshing() }
    }

    val sent = stringResource(R.string.report_sent)
    val queued = stringResource(R.string.report_queued)
    LaunchedEffect(event) {
        when (event) {
            UiEvent.Sent -> snackbar.showSnackbar(sent)
            UiEvent.Queued -> snackbar.showSnackbar(queued)
            null -> return@LaunchedEffect
        }
        vm.consumeEvent()
    }

    Box(Modifier.fillMaxSize()) {
        OsmMap(state = state, layer = layer, modifier = Modifier.fillMaxSize())

        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp)) {
            LayerChips(layer, vm::selectLayer)
            if (pending > 0) {
                Text(
                    stringResource(R.string.pending_count, pending),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Box(Modifier.weight(1f))
            SnackbarHost(snackbar)
            Surface(shape = RoundedCornerShape(20.dp), tonalElevation = 4.dp, shadowElevation = 6.dp) {
                Box(Modifier.padding(12.dp)) {
                    when (layer) {
                        Layer.TRAFFIC, Layer.POWER -> ReportButtons(ReportType.of(layer), vm::report)
                        Layer.NETWORK -> NetworkPanel(speed, vm)
                    }
                }
            }
        }
    }
}

@Composable
private fun LayerChips(selected: Layer, onSelect: (Layer) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            Layer.TRAFFIC to ("🚦 " + stringResource(R.string.layer_traffic)),
            Layer.POWER to ("💡 " + stringResource(R.string.layer_power)),
            Layer.NETWORK to ("📶 " + stringResource(R.string.layer_network)),
        ).forEach { (l, label) ->
            FilterChip(selected = selected == l, onClick = { onSelect(l) }, label = { Text(label) })
        }
    }
}

/** Gros boutons (≥ 72 dp), utilisables d'une main, avec icône lisible sans savoir lire. */
@Composable
private fun ReportButtons(types: List<ReportType>, onReport: (ReportType) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        types.chunked(if (types.size > 2) 3 else 2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { t ->
                    val bad = t == ReportType.POWER_OFF || (t.layer == Layer.TRAFFIC && t != ReportType.ROAD_CLEAR)
                    Button(
                        onClick = { onReport(t) },
                        modifier = Modifier.weight(1f).height(84.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = if (bad) Red else Green),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(t.icon, fontSize = 28.sp)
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
    val unavailable = stringResource(R.string.speedtest_unavailable)
    val format = stringResource(R.string.speedtest_result)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Button(
            onClick = { vm.runSpeedTest({ op, tech, kbps -> String.format(format, op, tech, kbps) }, unavailable) },
            enabled = !speed.running,
            modifier = Modifier.fillMaxWidth().height(72.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Text(if (speed.running) stringResource(R.string.speedtest_running) else "📶 " + stringResource(R.string.speedtest_button))
        }
        speed.text?.let { Text(it, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
        // TODO(MVP) : note de chaque opérateur dans le quartier sur 7 jours (state.network).
    }
}
