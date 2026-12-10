package com.gnakrylive.app.domain

import java.text.Normalizer
import kotlin.math.cos
import kotlin.math.sqrt

/** Quartier du référentiel (tools/quartiers). [id] est la clé échangée avec le serveur. */
data class Quartier(
    val id: String,
    val nom: String,
    val commune: String,
    val lat: Double,
    val lon: Double,
)

/**
 * Liste des quartiers embarquée dans l'appli : recherche tolérante (sans accents,
 * majuscules ni tirets) et quartier le plus proche d'une position. Code pur, sans Android.
 */
class QuartierCatalog(val all: List<Quartier>) {

    private val byId = all.associateBy { it.id }

    fun byId(id: String?): Quartier? = id?.let { byId[it] }

    /** Retrouve un quartier à partir d'un id ou d'un nom saisi librement (anciennes versions). */
    fun resolve(value: String?): Quartier? {
        if (value.isNullOrBlank()) return null
        byId[value]?.let { return it }
        val key = normalize(value)
        return all.firstOrNull { normalize(it.nom) == key }
    }

    /** Résultats triés : d'abord les noms qui commencent par la saisie, puis ceux qui la contiennent, puis la commune. */
    fun search(query: String): List<Quartier> {
        val q = normalize(query)
        if (q.isEmpty()) return all.sortedWith(compareBy({ normalize(it.commune) }, { normalize(it.nom) }))
        return all.mapNotNull { quartier ->
            val nom = normalize(quartier.nom)
            val rank = when {
                nom.startsWith(q) -> 0
                nom.contains(q) -> 1
                normalize(quartier.commune).startsWith(q) -> 2
                else -> return@mapNotNull null
            }
            rank to quartier
        }.sortedWith(compareBy({ it.first }, { normalize(it.second.nom) })).map { it.second }
    }

    /**
     * Quartier dont le centre est le plus proche, ou null si la position est loin de tout centre
     * (> [maxKm] : hors de Conakry). 6 km couvre les quartiers périphériques, dont les centres sont espacés.
     */
    fun nearest(lat: Double, lon: Double, maxKm: Double = 6.0): Quartier? =
        all.map { it to distanceKm(lat, lon, it.lat, it.lon) }
            .filter { it.second <= maxKm }
            .minByOrNull { it.second }
            ?.first

    companion object {
        fun normalize(s: String): String =
            Normalizer.normalize(s, Normalizer.Form.NFD)
                .replace(Regex("\\p{M}+"), "")
                .lowercase()
                .replace(Regex("[^a-z0-9]+"), " ")
                .trim()

        /** Distance approchée (projection équirectangulaire), largement suffisante à l'échelle d'une ville. */
        fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val x = Math.toRadians(lon2 - lon1) * cos(Math.toRadians((lat1 + lat2) / 2))
            val y = Math.toRadians(lat2 - lat1)
            return sqrt(x * x + y * y) * 6371.0
        }
    }
}
