package com.gnakrylive.app.domain

/**
 * Règles d'un signalement côté téléphone, avant mise en file d'attente.
 * Le serveur revérifie tout ; ici on évite surtout d'envoyer ce qu'il refuserait
 * et on explique tout de suite à l'usager pourquoi.
 */
object ReportPolicy {
    /** Un même type ne peut pas être re-signalé avant ce délai (double appui, impatience). */
    const val COOLDOWN_MS = 60_000L

    /** Rectangle de Conakry (même zone que la carte). */
    private const val NORTH = 9.85
    private const val SOUTH = 9.40
    private const val EAST = -13.40
    private const val WEST = -13.85

    sealed interface Decision {
        data object Accept : Decision
        /** Le trafic a besoin d'une position (le serveur refuse sinon). */
        data object NeedsLocation : Decision
        data object OutsideCity : Decision
        data class TooSoon(val waitSeconds: Int) : Decision
    }

    /** Secondes à attendre avant de re-signaler le même type, ou null si c'est possible. */
    fun waitSeconds(now: Long, lastSameTypeAt: Long?): Int? {
        if (lastSameTypeAt == null) return null
        val elapsed = now - lastSameTypeAt
        // Horloge du téléphone reculée (heure réseau corrigée) : on ne bloque pas l'usager.
        if (elapsed < 0 || elapsed >= COOLDOWN_MS) return null
        return ((COOLDOWN_MS - elapsed + 999) / 1000).toInt()
    }

    fun decide(type: ReportType, lat: Double?, lon: Double?, now: Long, lastSameTypeAt: Long?): Decision {
        waitSeconds(now, lastSameTypeAt)?.let { return Decision.TooSoon(it) }
        if (lat == null || lon == null) {
            return if (type.layer == Layer.TRAFFIC) Decision.NeedsLocation else Decision.Accept
        }
        if (lat !in SOUTH..NORTH || lon !in WEST..EAST) {
            // Pour le courant, la position est facultative : on garderait le quartier déclaré,
            // mais une position hors de Conakry indique une erreur : on refuse dans tous les cas.
            return Decision.OutsideCity
        }
        return Decision.Accept
    }
}
