package com.gnakrylive.app.domain

/**
 * Une ligne de la liste « Alertes » : ce qui se passe près de chez moi, sans lire la carte.
 * Code pur (sans Android) : testé unitairement.
 */
sealed interface Alert {
    /** Courant d'un de mes quartiers ([since] en secondes Unix, 0 si inconnu). */
    data class Power(val quartier: Quartier, val on: Boolean, val since: Long) : Alert

    /** Signalement d'un habitant, placé dans le quartier le plus proche (null : hors référentiel). */
    data class Report(val report: LiveReport, val type: ReportType, val quartier: Quartier?, val distanceKm: Double?) : Alert
}

object Alerts {
    /**
     * [places] : mon quartier puis mes lieux favoris (ids du référentiel, doublons ignorés).
     * D'abord le courant de mes quartiers, puis les signalements du plus proche au plus lointain
     * de mon quartier (les confirmés d'abord à distance égale), [limit] lignes au plus.
     */
    fun build(state: LiveState, catalog: QuartierCatalog, places: List<String?>, limit: Int = 30): List<Alert> {
        val mine = places.mapNotNull { catalog.resolve(it) }.distinctBy { it.id }
        val power = mine.mapNotNull { q ->
            (state.power[q.id] ?: state.power[q.nom])?.let { Alert.Power(q, it.on, it.since) }
        }
        val home = mine.firstOrNull()
        val reports = state.reports.mapNotNull { r ->
            val type = ReportType.entries.firstOrNull { it.code == r.type } ?: return@mapNotNull null
            val dist = home?.let { QuartierCatalog.distanceKm(it.lat, it.lon, r.lat, r.lon) }
            Alert.Report(r, type, catalog.nearest(r.lat, r.lon), dist)
        }.sortedWith(compareBy<Alert.Report> { it.distanceKm ?: Double.MAX_VALUE }.thenByDescending { it.report.confirmed })
        return (power + reports).take(limit)
    }
}
