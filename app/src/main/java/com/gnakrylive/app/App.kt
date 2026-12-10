package com.gnakrylive.app

import android.app.Application
import com.gnakrylive.app.data.QuartierRepository
import com.gnakrylive.app.data.Settings
import com.gnakrylive.app.data.local.AppDatabase
import com.gnakrylive.app.data.remote.ApiClient
import com.gnakrylive.app.data.ReportRepository
import com.gnakrylive.app.map.MapConfig
import com.gnakrylive.app.notify.Notifications
import com.gnakrylive.app.push.Push
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.gnakrylive.app.work.Schedules

/**
 * Point d'entrée. Pas de framework d'injection (Hilt/Koin) : un simple conteneur
 * suffit pour une appli de cette taille et évite du code généré et du temps de démarrage.
 */
class App : Application() {

    val settings by lazy { Settings(this) }
    val db by lazy { AppDatabase.build(this) }
    val api by lazy { ApiClient(settings) }
    val reports by lazy { ReportRepository(this, db, api) }
    val quartiers by lazy { QuartierRepository.load(this) }

    /** Travaux courts hors écran (abonnements push…), qui vivent autant que l'appli. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Réaligne les abonnements push sur les favoris (après l'accueil, après une modification). */
    fun syncPushTopics(reset: Boolean = false) {
        if (!Push.init(this)) return
        appScope.launch {
            try {
                Push.syncTopics(settings, { db.favorites().list() }, Push.fcm, reset)
            } catch (e: Exception) {
                // Base ou Firebase indisponible : on réessaiera au prochain démarrage.
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        MapConfig.init(this)
        Notifications.createChannels(this)
        if (settings.onboarded) syncPushTopics()
        if (settings.networkMeasureConsent) Schedules.enableNetworkMeasure(this)
    }
}
