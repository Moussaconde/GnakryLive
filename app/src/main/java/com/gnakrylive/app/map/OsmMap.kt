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
    /** Change de valeur à chaque appui sur « ma position » : la carte revient sur [center]. */
    recenter: Int = 0,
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

    androidx.compose.runtime.LaunchedEffect(recenter) {
        if (recenter > 0) mapView.controller.animateTo(center ?: MapConfig.CONAKRY_CENTER, 14.5, 400L)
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
                    this.icon = PinIcons.get(mapView.context, icon, m.color)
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
 * Repères ronds (pastille de couleur, bord blanc, pictogramme blanc) dessinés une seule fois
 * puis réutilisés : quelques Ko en mémoire, important sur les téléphones à 2 Go.
 * Même pictogramme qu'à l'écran ; un code inconnu est dessiné tel quel (emoji).
 */
private object PinIcons {
    private val cache = HashMap<Triple<String, Int, Float>, android.graphics.drawable.BitmapDrawable>()

    /** Une copie par marqueur (les limites d'un Drawable sont modifiées à chaque dessin). */
    fun get(context: Context, code: String, color: Int): android.graphics.drawable.Drawable =
        cached(context, code, color).constantState?.newDrawable(context.resources) ?: cached(context, code, color)

    private fun cached(context: Context, code: String, color: Int) = cache.getOrPut(Triple(code, color, context.resources.displayMetrics.density)) {
        val d = context.resources.displayMetrics.density
        val size = (34 * d).toInt().coerceAtLeast(1)
        val bmp = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        val r = size / 2f
        paint.color = Color.WHITE
        canvas.drawCircle(r, r, r, paint)
        paint.color = color or 0xFF000000.toInt()
        canvas.drawCircle(r, r, r - 2.5f * d, paint)
        val glyph = com.gnakrylive.app.ui.theme.Glyph.forEmoji(code)
        if (glyph != null) {
            val path = androidx.core.graphics.PathParser.createPathFromPathData(glyph.path)
            val scale = size * 0.58f / 24f
            canvas.translate(r - 12f * scale, r - 12f * scale)
            canvas.scale(scale, scale)
            paint.color = Color.WHITE
            canvas.drawPath(path, paint)
        } else {
            paint.textSize = 18f * d
            paint.textAlign = android.graphics.Paint.Align.CENTER
            canvas.drawText(code, r, r - (paint.descent() + paint.ascent()) / 2, paint)
        }
        android.graphics.drawable.BitmapDrawable(context.resources, bmp)
    }
}
