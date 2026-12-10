package com.gnakrylive.app.domain

import com.gnakrylive.app.data.local.Favorite

/** « Le courant est revenu à Madina (🏠 Maison) ». */
data class PowerBack(val quartierId: String, val favorites: List<Favorite>)

/**
 * Décide quelles alertes « courant revenu » envoyer : seulement quand un quartier favori
 * passe de coupé à allumé depuis la dernière vérification (jamais à la première, pour ne
 * pas alerter sur un courant déjà là).
 */
object PowerAlerts {
    /** Quartiers à surveiller : favoris avec alerte courant activée, 10 au plus. */
    fun watched(favorites: List<Favorite>): List<String> =
        favorites.filter { it.alertPower }.mapNotNull { it.quartier?.takeIf(String::isNotBlank) }.distinct().take(10)

    fun changes(
        seen: Map<String, Boolean>,
        current: Map<String, PowerStatus>,
        favorites: List<Favorite>,
    ): List<PowerBack> = watched(favorites)
        .filter { q -> seen[q] == false && current[q]?.on == true }
        .map { q -> PowerBack(q, favorites.filter { it.alertPower && it.quartier == q }) }

    /**
     * Nouvel état mémorisé : on garde la dernière valeur connue d'un quartier sans info récente
     * (le serveur oublie après 24 h) et on oublie les quartiers qui ne sont plus surveillés.
     */
    fun remember(seen: Map<String, Boolean>, current: Map<String, PowerStatus>, favorites: List<Favorite>): Map<String, Boolean> =
        watched(favorites).mapNotNull { q -> (current[q]?.on ?: seen[q])?.let { q to it } }.toMap()
}
