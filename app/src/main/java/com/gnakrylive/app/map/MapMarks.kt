package com.gnakrylive.app.map

import com.gnakrylive.app.domain.Layer
import com.gnakrylive.app.domain.LiveReport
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
    /** Mon signalement, encore dans la file d'attente du téléphone. */
    val mine: Boolean = false,
)

/**
 * Transforme l'état de la ville en éléments à dessiner, couche par couche.
 * Code pur (sans osmdroid ni Android) : testé unitairement.
 */
object MapMarks {
    private val TRAFFIC_TYPES = ReportType.of(Layer.TRAFFIC).map { it.code }.toSet()
    private val POWER_TYPES = ReportType.of(Layer.POWER).map { it.code }.toSet()
    private const val QUARTIER_RADIUS_M = 450.0

    /**
     * [mine] : mes signalements pas encore envoyés, affichés tout de suite (pâles, non cliquables)
     * pour que l'usager voie que son geste a été pris en compte, même sans réseau.
     */
    fun build(
        state: LiveState,
        layers: Set<Layer>,
        catalog: QuartierCatalog,
        mine: List<LiveReport> = emptyList(),
    ): List<MapMark> = buildList {
        if (Layer.POWER in layers) addAll(power(state, catalog))
        if (Layer.NETWORK in layers) addAll(network(state, catalog))
        if (Layer.POWER in layers) addAll(reports(state.reports, POWER_TYPES, Layer.POWER))
        if (Layer.TRAFFIC in layers) addAll(reports(state.reports, TRAFFIC_TYPES, Layer.TRAFFIC))
        if (Layer.POWER in layers) addAll(reports(mine, POWER_TYPES, Layer.POWER, pending = true))
        if (Layer.TRAFFIC in layers) addAll(reports(mine, TRAFFIC_TYPES, Layer.TRAFFIC, pending = true))
    }

    /** Signalements individuels (cliquables pour confirmer ou démentir, sauf les miens en attente). */
    private fun reports(list: List<LiveReport>, types: Set<String>, layer: Layer, pending: Boolean = false) =
        list.filter { it.type in types }.map { r ->
        MapMark(
            layer = layer, lat = r.lat, lon = r.lon,
            radiusM = if (r.confirmed) 120.0 else 70.0,
            color = when (r.type) {
                "road_clear", "power_on" -> MapColors.GREEN
                "police" -> MapColors.ORANGE
                else -> MapColors.RED
            },
            strong = r.confirmed,
            icon = ReportType.entries.firstOrNull { it.code == r.type }?.icon,
            reportId = r.id.takeUnless { pending },
            mine = pending,
        )
    }

    /**
     * Un disque par quartier connu : vert = courant présent, rouge = coupé.
     * Si un même quartier arrive sous deux clés (id et ancien nom libre), l'état le plus récent l'emporte.
     */
    private fun power(state: LiveState, catalog: QuartierCatalog) = state.power.entries
        .mapNotNull { (key, status) -> catalog.resolve(key)?.let { it to status } }
        .groupBy({ it.first }, { it.second })
        .map { (q, statuses) ->
        val status = statuses.maxBy { it.since }
        MapMark(
            Layer.POWER, q.lat, q.lon, QUARTIER_RADIUS_M,
            color = if (status.on) MapColors.GREEN else MapColors.RED,
            strong = true, icon = if (status.on) "💡" else "🕯️", quartierId = q.id,
        )
    }

    /** Couleur selon le meilleur opérateur du quartier : ≥ 3 vert, ≥ 2 orange, sinon rouge. */
    private fun network(state: LiveState, catalog: QuartierCatalog) = state.network.entries
        .mapNotNull { (key, ops) -> catalog.resolve(key)?.let { q -> ops.values.mapNotNull { it.level }.maxOrNull()?.let { q to it } } }
        .groupBy({ it.first }, { it.second })
        .map { (q, levels) ->
        val best = levels.max()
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
