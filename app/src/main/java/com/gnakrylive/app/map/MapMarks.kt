package com.gnakrylive.app.map

import com.gnakrylive.app.domain.Layer
import com.gnakrylive.app.domain.LiveState
import com.gnakrylive.app.domain.QuartierCatalog
import com.gnakrylive.app.domain.ReportType

/** Couleurs de la carte (ARGB), lisibles en plein soleil. */
object MapColors {
    const val GREEN = 0xFF2E7D32.toInt()
    const val ORANGE = 0xFFF57C00.toInt()
    const val RED = 0xFFD32F2F.toInt()
    const val GREY = 0xFF9E9E9E.toInt()
}

/** Un élément dessiné sur la carte : un disque coloré, éventuellement avec une icône. */
data class MapMark(
    val layer: Layer,
    val lat: Double,
    val lon: Double,
    val radiusM: Double,
    val color: Int,
    val strong: Boolean,
    val icon: String? = null,
    /** Signalement cliquable (pour « toujours bouché ? ») ; null pour les quartiers. */
    val reportId: Long? = null,
    val quartierId: String? = null,
)

/**
 * Transforme l'état de la ville en éléments à dessiner, couche par couche.
 * Code pur (sans osmdroid ni Android) : testé unitairement.
 */
object MapMarks {
    private val TRAFFIC_TYPES = ReportType.of(Layer.TRAFFIC).map { it.code }.toSet()
    private const val QUARTIER_RADIUS_M = 450.0

    fun build(state: LiveState, layers: Set<Layer>, catalog: QuartierCatalog): List<MapMark> = buildList {
        if (Layer.POWER in layers) addAll(power(state, catalog))
        if (Layer.NETWORK in layers) addAll(network(state, catalog))
        if (Layer.TRAFFIC in layers) addAll(traffic(state))
    }

    private fun traffic(state: LiveState) = state.reports.filter { it.type in TRAFFIC_TYPES }.map { r ->
        MapMark(
            layer = Layer.TRAFFIC, lat = r.lat, lon = r.lon,
            radiusM = if (r.confirmed) 120.0 else 70.0,
            color = when (r.type) {
                "road_clear" -> MapColors.GREEN
                "police" -> MapColors.ORANGE
                else -> MapColors.RED
            },
            strong = r.confirmed,
            icon = ReportType.entries.firstOrNull { it.code == r.type }?.icon,
            reportId = r.id,
        )
    }

    /** Un disque par quartier connu : vert = courant présent, rouge = coupé. */
    private fun power(state: LiveState, catalog: QuartierCatalog) = state.power.mapNotNull { (key, status) ->
        val q = catalog.resolve(key) ?: return@mapNotNull null
        MapMark(
            Layer.POWER, q.lat, q.lon, QUARTIER_RADIUS_M,
            color = if (status.on) MapColors.GREEN else MapColors.RED,
            strong = true, icon = if (status.on) "💡" else "🕯️", quartierId = q.id,
        )
    }

    /** Couleur selon le meilleur opérateur du quartier : ≥ 3 vert, ≥ 2 orange, sinon rouge. */
    private fun network(state: LiveState, catalog: QuartierCatalog) = state.network.mapNotNull { (key, ops) ->
        val q = catalog.resolve(key) ?: return@mapNotNull null
        val best = ops.values.mapNotNull { it.level }.maxOrNull() ?: return@mapNotNull null
        MapMark(
            Layer.NETWORK, q.lat, q.lon, QUARTIER_RADIUS_M,
            color = networkColor(best), strong = false, icon = "📶", quartierId = q.id,
        )
    }

    fun networkColor(level: Double) = when {
        level >= 3.0 -> MapColors.GREEN
        level >= 2.0 -> MapColors.ORANGE
        else -> MapColors.RED
    }
}
