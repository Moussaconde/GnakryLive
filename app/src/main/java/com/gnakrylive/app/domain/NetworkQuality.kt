package com.gnakrylive.app.domain

/** Note d'un opérateur dans un quartier, sur les 7 derniers jours. */
data class OperatorScore(val operator: String, val level: Double, val samples: Int, val medianKbps: Int?)

enum class Verdict { GOOD, OK, POOR }

/** Lecture simple du réseau mobile : qui capte le mieux ici, et mon débit est-il correct ? */
object NetworkQuality {
    /** Opérateurs du quartier, le meilleur en premier (à niveau égal : le plus rapide). */
    fun forQuartier(state: LiveState, keys: List<String?>): List<OperatorScore> {
        // Le serveur peut avoir des mesures sous l'id et sous l'ancien nom libre : on fusionne,
        // en gardant pour chaque opérateur l'entrée la plus fournie.
        val ops = keys.filterNotNull().distinct().mapNotNull { state.network[it] }
            .flatMap { it.entries }
            .groupBy({ it.key }, { it.value })
            .mapValues { (_, scores) -> scores.maxBy { it.samples } }
        return ops.mapNotNull { (op, s) -> s.level?.let { OperatorScore(op, it, s.samples, s.medianKbps) } }
            .sortedWith(compareByDescending<OperatorScore> { it.level }.thenByDescending { it.medianKbps ?: -1 })
    }

    /** Mêmes seuils que la couleur de la carte : ≥ 3 bon, ≥ 2 moyen, sinon faible. */
    fun verdict(level: Double): Verdict = when {
        level >= 3.0 -> Verdict.GOOD
        level >= 2.0 -> Verdict.OK
        else -> Verdict.POOR
    }

    /** Barres de signal lisibles sans savoir lire : « ●●●○ » pour 3 sur 4 (arrondi). */
    fun bars(level: Double): String {
        val n = Math.round(level.coerceIn(0.0, 4.0)).toInt()
        return "●".repeat(n) + "○".repeat(4 - n)
    }

    /** Débit : < 0,5 Mb/s lent (WhatsApp texte), < 2 Mb/s correct (photos, appels), sinon rapide (vidéo). */
    fun speedVerdict(kbps: Int): Verdict = when {
        kbps >= 2_000 -> Verdict.GOOD
        kbps >= 500 -> Verdict.OK
        else -> Verdict.POOR
    }

    /** « 850 kb/s » ou « 2,3 Mb/s ». */
    fun formatKbps(kbps: Int): String =
        if (kbps < 1_000) "$kbps kb/s" else String.format(java.util.Locale.FRANCE, "%.1f Mb/s", kbps / 1000.0)
}
