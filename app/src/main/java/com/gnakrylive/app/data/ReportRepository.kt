package com.gnakrylive.app.data

import android.content.Context
import com.gnakrylive.app.data.local.AppDatabase
import com.gnakrylive.app.data.local.PendingReport
import com.gnakrylive.app.data.local.PendingVote
import com.gnakrylive.app.data.remote.ApiClient
import com.gnakrylive.app.domain.LiveState
import com.gnakrylive.app.domain.ReportType
import com.gnakrylive.app.work.Schedules
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/**
 * Hors ligne d'abord : tout signalement est d'abord écrit en base locale,
 * puis [com.gnakrylive.app.work.SyncWorker] l'envoie dès qu'il y a du réseau.
 * L'interface ne dépend donc jamais de la connexion.
 */
class ReportRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val api: ApiClient,
) {
    private val settings = Settings(context)

    val pendingCount = db.outbox().pendingCount()
    val pendingReports = db.outbox().pendingReports()

    /** Heure du dernier signalement de ce type (en file, ou déjà envoyé depuis ce démarrage). */
    suspend fun lastReportedAt(type: ReportType): Long? =
        listOfNotNull(db.outbox().lastReportedAt(type.code), lastSent[type]).maxOrNull()

    private val lastSent = java.util.concurrent.ConcurrentHashMap<ReportType, Long>()

    suspend fun report(type: ReportType, lat: Double?, lon: Double?, now: Long = System.currentTimeMillis()) {
        db.outbox().addReport(
            PendingReport(
                clientId = UUID.randomUUID().toString(),
                type = type.code,
                lat = lat,
                lon = lon,
                quartier = settings.quartier,
                reportedAt = now,
            )
        )
        lastSent[type] = now
        Schedules.syncNow(context)
    }

    fun hasVoted(reportId: Long): Boolean = reportId in settings.votedReports

    /**
     * « Toujours bouché ? oui / non ». Une seule réponse par signalement depuis ce téléphone
     * (le serveur l'impose aussi). Renvoie false si j'avais déjà répondu.
     */
    suspend fun vote(reportId: Long, agree: Boolean, now: Long = System.currentTimeMillis()): Boolean = voteLock.withLock {
        if (hasVoted(reportId)) return false
        db.outbox().addVote(PendingVote(UUID.randomUUID().toString(), reportId, agree, now))
        settings.votedReports = settings.votedReports + reportId
        Schedules.syncNow(context)
        true
    }

    private val voteLock = Mutex()

    /** Dernier état connu (cache), disponible sans réseau. */
    fun cachedState(): LiveState = settings.lastLiveStateJson
        ?.let { runCatching { LiveStateParser.parse(it, settings.lastLiveStateAt) }.getOrNull() } ?: LiveState.EMPTY

    /** Une requête de quelques Ko (gzip) ; appelée seulement quand l'appli est à l'écran. */
    suspend fun refreshState(): LiveState {
        if (!api.isConfigured) return cachedState()
        val raw = api.rpc("get_live_state")
        val now = System.currentTimeMillis()
        val state = LiveStateParser.parse(raw, now)
        settings.lastLiveStateJson = raw
        settings.lastLiveStateAt = now
        return state
    }

    companion object {
        fun reportsToJson(items: List<PendingReport>) = JSONArray().apply {
            items.forEach { r ->
                put(JSONObject().apply {
                    put("client_id", r.clientId)
                    put("type", r.type)
                    r.lat?.let { put("lat", it) }
                    r.lon?.let { put("lon", it) }
                    r.quartier?.let { put("quartier", it) }
                    put("reported_at", r.reportedAt / 1000)
                })
            }
        }
    }
}
