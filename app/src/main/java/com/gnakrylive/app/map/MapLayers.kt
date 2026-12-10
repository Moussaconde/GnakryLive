package com.gnakrylive.app.map

import com.gnakrylive.app.domain.Layer

/**
 * Couches affichées sur la carte. Chaque couche s'active ou se masque indépendamment ;
 * la couche au premier plan ([focus], la dernière touchée) commande le panneau d'actions en bas.
 * Si on la masque, la première couche encore visible (trafic, courant, réseau) passe au premier plan.
 */
data class MapLayers(
    val visible: Set<Layer> = Layer.entries.toSet(),
    val focus: Layer? = Layer.TRAFFIC,
) {
    fun toggle(layer: Layer): MapLayers =
        if (layer in visible) {
            val rest = visible - layer
            copy(visible = rest, focus = if (focus == layer) Layer.entries.firstOrNull { it in rest } else focus)
        } else {
            copy(visible = visible + layer, focus = layer)
        }

    /** Appui sur une couche déjà visible mais pas au premier plan : elle passe au premier plan. */
    fun select(layer: Layer): MapLayers =
        if (layer in visible && focus != layer) copy(focus = layer) else toggle(layer)

    fun encode(): String = visible.joinToString(",") { it.name } + "|" + (focus?.name ?: "")

    companion object {
        fun decode(raw: String?): MapLayers {
            if (raw.isNullOrBlank()) return MapLayers()
            val (v, f) = (raw.split("|") + "").take(2)
            val visible = v.split(",").mapNotNull { n -> Layer.entries.firstOrNull { it.name == n } }.toSet()
            val focus = Layer.entries.firstOrNull { it.name == f }?.takeIf { it in visible }
            return MapLayers(visible, focus ?: Layer.entries.firstOrNull { it in visible })
        }
    }
}
