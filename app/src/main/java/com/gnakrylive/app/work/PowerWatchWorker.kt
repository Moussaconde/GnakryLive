package com.gnakrylive.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.gnakrylive.app.App
import com.gnakrylive.app.R
import com.gnakrylive.app.data.LiveStateParser
import com.gnakrylive.app.domain.FavoriteKind
import com.gnakrylive.app.domain.PowerAlerts
import com.gnakrylive.app.domain.PowerStatus
import com.gnakrylive.app.notify.Notifications
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/** Environ une fois par heure, avec réseau : voir [PowerWatch]. */
class PowerWatchWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as App
        if (!app.api.isConfigured) return Result.success()
        return try {
            PowerWatch(app).check()
            Result.success()
        } catch (e: com.gnakrylive.app.data.remote.ApiClient.HttpException) {
            // 4xx (fonction pas encore déployée, requête refusée) : inutile d'insister, on attend l'heure suivante.
            if (e.code in 400..499 && e.code != 401 && e.code != 429) Result.success() else Result.retry()
        } catch (e: IOException) {
            Result.retry()
        } catch (e: org.json.JSONException) {
            Result.success() // réponse inattendue : on réessaiera à la prochaine heure
        }
    }
}

/**
 * Demande au serveur l'état du courant dans mes quartiers favoris (quelques centaines d'octets)
 * et prévient « 💡 Le courant est revenu » quand il revient. Aucun appel s'il n'y a rien à surveiller.
 */
class PowerWatch(
    private val app: App,
    private val fetch: suspend (List<String>) -> Map<String, PowerStatus> = { keys ->
        LiveStateParser.parsePower(app.api.rpcObject("get_power_status", JSONObject().put("keys", JSONArray(keys))))
    },
) {
    /**
     * Renvoie le nombre d'alertes décidées. Si les notifications sont désactivées à ce moment-là,
     * l'alerte est volontairement perdue : la prévenir des heures plus tard serait trompeur.
     */
    suspend fun check(): Int {
        val favorites = app.db.favorites().list()
        val keys = PowerAlerts.watched(favorites)
        if (keys.isEmpty()) {
            app.settings.powerSeen = emptyMap()
            return 0
        }
        val current = fetch(keys)
        val seen = app.settings.powerSeen
        val alerts = PowerAlerts.changes(seen, current, favorites)
        alerts.forEach { back ->
            val name = app.quartiers.byId(back.quartierId)?.nom ?: back.quartierId
            val places = back.favorites.mapNotNull { f -> FavoriteKind.of(f.kind)?.let { k -> "${k.icon} " + app.getString(k.label) } }
            Notifications.powerBack(
                app,
                back.quartierId,
                app.getString(R.string.notif_power_back_title),
                (listOf(name) + places).joinToString(" · "),
            )
        }
        app.settings.powerSeen = PowerAlerts.remember(seen, current, favorites)
        return alerts.size
    }
}
