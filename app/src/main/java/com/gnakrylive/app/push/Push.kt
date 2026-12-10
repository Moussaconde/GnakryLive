package com.gnakrylive.app.push

import android.content.Context
import com.gnakrylive.app.BuildConfig
import com.gnakrylive.app.data.Settings
import com.gnakrylive.app.data.local.Favorite
import com.gnakrylive.app.domain.PowerAlerts
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Abonnement / désabonnement à un sujet ; remplaçable dans les tests. */
interface TopicClient {
    fun subscribe(topic: String)
    fun unsubscribe(topic: String)
}

/**
 * Notifications push (Firebase Cloud Messaging). Le téléphone ne demande rien au serveur :
 * il s'abonne aux sujets « power_<quartier> » de ses favoris et Google lui livre l'alerte
 * en quelques secondes par la connexion déjà ouverte des services Google (≈ 1 Ko par alerte).
 * Aucun identifiant n'est envoyé à notre serveur.
 */
object Push {
    val isConfigured: Boolean
        get() = listOf(BuildConfig.FIREBASE_APP_ID, BuildConfig.FIREBASE_API_KEY, BuildConfig.FIREBASE_PROJECT_ID, BuildConfig.FIREBASE_SENDER_ID)
            .all { it.isNotEmpty() }

    /** Démarre Firebase à la main (pas de plugin Google Services). Renvoie false si non configuré. */
    fun init(context: Context): Boolean {
        if (!isConfigured) return false
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                    .setApiKey(BuildConfig.FIREBASE_API_KEY)
                    .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                    .setGcmSenderId(BuildConfig.FIREBASE_SENDER_ID)
                    .build(),
            )
        }
        return true
    }

    /** Client réel. Les opérations sont gardées et rejouées par Firebase s'il n'y a pas de réseau. */
    val fcm = object : TopicClient {
        override fun subscribe(topic: String) { FirebaseMessaging.getInstance().subscribeToTopic(topic) }
        override fun unsubscribe(topic: String) { FirebaseMessaging.getInstance().unsubscribeFromTopic(topic) }
    }

    private val syncLock = Mutex()

    /**
     * Aligne les abonnements sur les favoris : abonne aux nouveaux, désabonne des anciens.
     * [reset] = tout reprendre de zéro (nouveau jeton). Un seul alignement à la fois.
     */
    suspend fun syncTopics(settings: Settings, favorites: suspend () -> List<Favorite>, client: TopicClient, reset: Boolean = false) = syncLock.withLock {
        if (reset) settings.pushTopics = emptySet()
        val wanted = PowerAlerts.topics(favorites())
        val current = settings.pushTopics
        (wanted - current).forEach(client::subscribe)
        (current - wanted).forEach(client::unsubscribe)
        settings.pushTopics = wanted
    }
}
