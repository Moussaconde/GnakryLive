package com.gnakrylive.app.domain

import com.gnakrylive.app.data.local.Favorite

/**
 * Alerte « 💡 Le courant est revenu » par notification push : le serveur publie sur le sujet
 * « power_<quartier> » quand le courant y revient ; le téléphone s'abonne aux sujets de ses favoris.
 */
object PowerAlerts {
    /** Au-delà, l'alerte serait trompeuse (téléphone éteint pendant des heures, par exemple). */
    const val MAX_AGE_MS = 2 * 3_600_000L

    /** Quartiers à surveiller : favoris avec alerte courant activée, 10 au plus. */
    fun watched(favorites: List<Favorite>): List<String> =
        favorites.filter { it.alertPower }.mapNotNull { it.quartier?.takeIf(String::isNotBlank) }.distinct().take(10)

    /** Nom de sujet FCM autorisé ([a-zA-Z0-9-_.~%]) ; même règle côté serveur (notify-power). */
    fun topic(quartierId: String): String = "power_" + quartierId.replace(Regex("[^A-Za-z0-9_.~%-]"), "_")

    fun topics(favorites: List<Favorite>): Set<String> = watched(favorites).map(::topic).toSet()

    /**
     * Push reçu pour [quartierId] : favoris à citer dans la notification,
     * ou liste vide si ce n'est pas (ou plus) pour moi, ou si l'information est trop ancienne.
     */
    fun recipients(quartierId: String?, sinceSec: Long?, nowMs: Long, favorites: List<Favorite>): List<Favorite> {
        if (quartierId.isNullOrBlank() || sinceSec == null) return emptyList()
        if (nowMs - sinceSec * 1000 > MAX_AGE_MS) return emptyList()
        return favorites.filter { it.alertPower && it.quartier == quartierId }
    }
}
