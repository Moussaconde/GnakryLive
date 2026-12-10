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
import org.osmdroid.tileprovider.modules.OfflineTileProvider
import org.osmdroid.tileprovider.util.SimpleRegisterReceiver
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.FolderOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon

/**
 * Carte osmdroid intégrée à Compose. Elle dessine les [marks] préparés par [MapMarks]
 * et s'ouvre centrée sur [center] (le quartier de l'usager) s'il est connu.
 */
@Composable
fun OsmMap(
    marks: List<MapMark>,
    center: GeoPoint?,
    modifier: Modifier = Modifier,
    onReportClick: (Long) -> Unit = {},
) {
    val context = LocalContext.current
    val mapView = remember { createMapView(context, center) }
    val folder = remember { FolderOverlay().also { mapView.overlays.add(it) } }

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
        render(it, folder, marks, onReportClick)
        it.invalidate()
    })
}

private fun createMapView(context: Context, center: GeoPoint?): MapView = MapView(context).apply {
    val pack = MapConfig.packFile(context)
    if (pack.exists()) {
        // Hors ligne : uniquement le pack, aucune requête réseau pour la carte.
        setTileProvider(OfflineTileProvider(SimpleRegisterReceiver(context), arrayOf(pack)))
        setUseDataConnection(false)
    } else {
        setTileSource(MapConfig.onlineSource)
    }
    setMultiTouchControls(true)
    zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
    isTilesScaledToDpi = true
    minZoomLevel = MapConfig.MIN_ZOOM
    maxZoomLevel = MapConfig.MAX_ZOOM
    setScrollableAreaLimitDouble(MapConfig.CONAKRY_BOUNDS)
    controller.setZoom(if (center != null) 14.5 else 13.0)
    controller.setCenter(center ?: MapConfig.CONAKRY_CENTER)
}

/** Quartiers d'abord (grands disques pâles), signalements par-dessus. */
private fun render(mapView: MapView, folder: FolderOverlay, marks: List<MapMark>, onReportClick: (Long) -> Unit) {
    folder.items.clear()
    marks.sortedBy { it.reportId != null || it.mine }.forEach { m ->
        val circle = Polygon().apply {
            setPoints(Polygon.pointsAsCircle(GeoPoint(m.lat, m.lon), m.radiusM))
            fillPaint.color = withAlpha(m.color, if (m.strong) 140 else 80)
            outlinePaint.color = m.color
            outlinePaint.strokeWidth = if (m.mine) 4f else 2f
            // Mon signalement en attente d'envoi : contour pointillé.
            if (m.mine) outlinePaint.pathEffect = android.graphics.DashPathEffect(floatArrayOf(12f, 8f), 0f)
            val id = m.reportId
            setOnClickListener { _, _, _ ->
                if (id != null) onReportClick(id)
                id != null
            }
        }
        folder.add(circle)
        // Icône lisible sans savoir lire (emoji dessiné en texte : 0 octet d'image dans l'APK).
        m.icon?.let { icon ->
            folder.add(
                Marker(mapView).apply {
                    position = GeoPoint(m.lat, m.lon)
                    this.icon = EmojiIcons.get(mapView.context, icon)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    setInfoWindow(null)
                    setOnMarkerClickListener { _, _ ->
                        m.reportId?.let(onReportClick)
                        m.reportId != null
                    }
                }
            )
        }
    }
}

private fun withAlpha(color: Int, alpha: Int) = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))

/**
 * Icônes emoji converties en images une seule fois puis réutilisées
 * (quelques Ko en mémoire, important sur les téléphones à 2 Go).
 */
private object EmojiIcons {
    private val cache = HashMap<Pair<String, Float>, android.graphics.drawable.BitmapDrawable>()

    /** Une copie par marqueur (les limites d'un Drawable sont modifiées à chaque dessin). */
    fun get(context: Context, emoji: String): android.graphics.drawable.Drawable =
        cached(context, emoji).constantState?.newDrawable(context.resources) ?: cached(context, emoji)

    private fun cached(context: Context, emoji: String) = cache.getOrPut(emoji to context.resources.displayMetrics.density) {
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 22f * context.resources.displayMetrics.density
            textAlign = android.graphics.Paint.Align.CENTER
        }
        // Au moins 1 px : certains téléphones (ou les tests) mesurent 0 pour un emoji inconnu.
        val w = paint.measureText(emoji).toInt().coerceAtLeast(1)
        val h = (paint.descent() - paint.ascent()).toInt().coerceAtLeast(1)
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(bmp).drawText(emoji, w / 2f, -paint.ascent(), paint)
        android.graphics.drawable.BitmapDrawable(context.resources, bmp)
    }
}
