package com.gnakrylive.app.map

import android.content.Context
import android.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.gnakrylive.app.domain.Layer
import com.gnakrylive.app.domain.LiveState
import org.osmdroid.tileprovider.modules.OfflineTileProvider
import org.osmdroid.tileprovider.util.SimpleRegisterReceiver
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.FolderOverlay
import org.osmdroid.views.overlay.Polygon

/** Carte osmdroid intégrée à Compose, avec une couche de signalements simple. */
@Composable
fun OsmMap(state: LiveState, layer: Layer, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val mapView = remember { createMapView(context) }
    val reportsOverlay = remember { FolderOverlay().also { mapView.overlays.add(it) } }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycle.addObserver(obs)
        onDispose {
            lifecycle.removeObserver(obs)
            mapView.onDetach()
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier, update = {
        renderReports(reportsOverlay, state, layer)
        it.invalidate()
    })
}

private fun createMapView(context: Context): MapView = MapView(context).apply {
    val pack = MapConfig.packFile(context)
    if (pack.exists()) {
        // Hors ligne : uniquement le pack, aucune requête réseau pour la carte.
        setTileProvider(OfflineTileProvider(SimpleRegisterReceiver(context), arrayOf(pack)))
        setUseDataConnection(false)
        maxZoomLevel = MapConfig.MAX_ZOOM
    } else {
        setTileSource(MapConfig.onlineSource)
    }
    setMultiTouchControls(true)
    zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
    isTilesScaledToDpi = true
    minZoomLevel = MapConfig.MIN_ZOOM
    if (!pack.exists()) maxZoomLevel = MapConfig.MAX_ZOOM
    setScrollableAreaLimitDouble(MapConfig.CONAKRY_BOUNDS)
    controller.setZoom(13.0)
    controller.setCenter(MapConfig.CONAKRY_CENTER)
}

/**
 * Rendu provisoire : un cercle coloré par signalement récent.
 * TODO(MVP) : colorer les grands axes (state.axes) et les quartiers (state.power)
 * à partir des géométries embarquées dans assets/ (voir docs/ROADMAP.md).
 */
private fun renderReports(folder: FolderOverlay, state: LiveState, layer: Layer) {
    folder.items.clear()
    val powerTypes = setOf("power_off", "power_on")
    state.reports
        .filter { (layer == Layer.POWER) == (it.type in powerTypes) && layer != Layer.NETWORK }
        .forEach { r ->
            val color = when (r.type) {
                "traffic_jam", "accident", "flooded", "power_off" -> Color.rgb(211, 47, 47)
                "police" -> Color.rgb(245, 124, 0)
                else -> Color.rgb(46, 125, 50)
            }
            val circle = Polygon().apply {
                setPoints(Polygon.pointsAsCircle(GeoPoint(r.lat, r.lon), if (r.confirmed) 120.0 else 70.0))
                fillPaint.color = Color.argb(if (r.confirmed) 150 else 80, Color.red(color), Color.green(color), Color.blue(color))
                outlinePaint.color = color
                outlinePaint.strokeWidth = 2f
                setOnClickListener { _, _, _ -> true } // TODO : bulle « toujours bouché ? oui / non »
            }
            folder.add(circle)
        }
}
