package com.gnakrylive.app.ui.onboarding

import com.gnakrylive.app.App
import com.gnakrylive.app.data.local.Favorite
import com.gnakrylive.app.work.Schedules

/** Enregistre les choix de la première ouverture (préférences, favoris en base, mesure réseau). */
class OnboardingSaver(private val app: App) {

    suspend fun save(state: OnboardingState) {
        val catalog = app.quartiers
        val favorites = app.db.favorites()
        favorites.replaceAll(
            state.favorites.mapNotNull { (kind, id) ->
                val q = catalog.byId(id) ?: return@mapNotNull null
                Favorite(kind = kind.code, label = q.nom, lat = q.lat, lon = q.lon, quartier = q.id)
            }
        )
        app.settings.quartier = state.quartierId
        app.settings.networkMeasureConsent = state.measureConsent
        if (state.measureConsent) Schedules.enableNetworkMeasure(app) else Schedules.disableNetworkMeasure(app)
        // En dernier : si l'appli est tuée avant, la première ouverture sera simplement reproposée.
        app.settings.onboarded = true
    }
}
