package com.gnakrylive.app.push

import com.gnakrylive.app.App
import com.gnakrylive.app.R
import com.gnakrylive.app.domain.FavoriteKind
import com.gnakrylive.app.domain.PowerAlerts
import com.gnakrylive.app.notify.Notifications
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.runBlocking

/** Reçoit les messages push (déjà sur un fil d'arrière-plan : les appels bloquants sont permis). */
class PowerPushService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        runBlocking { PowerPush.handle(application as App, message.data) }
    }

    /** Nouveau jeton : on se réabonne à tout, par sécurité. */
    override fun onNewToken(token: String) {
        val app = application as App
        app.settings.pushTopics = emptySet()
        runBlocking { Push.syncTopics(app.settings, app.db.favorites().list(), Push.fcm) }
    }
}

/** Traitement d'un message { type: "power_on", q: <quartier>, since: <secondes> }. */
object PowerPush {
    /** Renvoie true si une notification a été montrée. */
    suspend fun handle(app: App, data: Map<String, String>, now: Long = System.currentTimeMillis()): Boolean {
        if (data["type"] != "power_on") return false
        val q = data["q"]
        val favorites = PowerAlerts.recipients(q, data["since"]?.toLongOrNull(), now, app.db.favorites().list())
        if (favorites.isEmpty() || !Notifications.canNotify(app)) return false
        val name = app.quartiers.byId(q)?.nom ?: q!!
        val places = favorites.mapNotNull { f -> FavoriteKind.of(f.kind) }.distinct().map { k -> "${k.icon} " + app.getString(k.label) }
        Notifications.powerBack(app, q!!, app.getString(R.string.notif_power_back_title), (listOf(name) + places).joinToString(" · "))
        return true
    }
}
