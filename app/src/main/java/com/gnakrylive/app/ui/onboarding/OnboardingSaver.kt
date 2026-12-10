package com.gnakrylive.app.ui.onboarding

import com.gnakrylive.app.App
import com.gnakrylive.app.data.local.Favorite
import com.gnakrylive.app.domain.FavoriteKind
import com.gnakrylive.app.work.Schedules

/** Enregistre les choix de la première ouverture (préférences, favoris en base, mesure réseau). */
class OnboardingSaver(private val app: App) {

    suspend fun save(state: OnboardingState) {
        val catalog = app.quartiers
        val favorites = app.db.favorites()
        // Un id inconnu (référentiel modifié entre-temps) est ignoré ; au pire, la maison = le quartier choisi.
        val chosen = state.favorites.filterValues { catalog.byId(it) != null }
            .ifEmpty { state.quartierId?.takeIf { catalog.byId(it) != null }?.let { mapOf(FavoriteKind.HOME to it) }.orEmpty() }
        // Un lieu inchangé (même type, même quartier) garde ses réglages (alertes, nom, position).
        val existing = favorites.list().associateBy { it.kind to it.quartier }
        favorites.replaceAll(
            chosen.map { (kind, id) ->
                existing[kind.code to id]?.copy(id = 0) ?: catalog.byId(id)!!.let { q ->
                    Favorite(kind = kind.code, label = q.nom, lat = q.lat, lon = q.lon, quartier = q.id)
                }
            }
        )
        app.settings.quartier = state.quartierId
        app.settings.networkMeasureConsent = state.measureConsent
        if (state.measureConsent) Schedules.enableNetworkMeasure(app) else Schedules.disableNetworkMeasure(app)
        app.syncPushTopics()
        // En dernier : si l'appli est tuée avant, la première ouverture sera simplement reproposée.
        app.settings.onboarded = true
    }
}
