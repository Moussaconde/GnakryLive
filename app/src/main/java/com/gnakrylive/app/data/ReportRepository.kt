package com.gnakrylive.app.data

import android.content.Context
import com.gnakrylive.app.data.local.AppDatabase
import com.gnakrylive.app.data.local.PendingReport
import com.gnakrylive.app.data.local.PendingVote
import com.gnakrylive.app.data.remote.ApiClient
import com.gnakrylive.app.domain.LiveReport
import com.gnakrylive.app.domain.LiveState
import com.gnakrylive.app.domain.ReportType
import com.gnakrylive.app.work.Schedules
import org.json.JSONArray
import org.json.JSONObject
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

    suspend fun report(type: ReportType, lat: Double?, lon: Double?) {
        db.outbox().addReport(
            PendingReport(
                clientId = UUID.randomUUID().toString(),
                type = type.code,
                lat = lat,
                lon = lon,
                quartier = settings.quartier,
                reportedAt = System.currentTimeMillis(),
            )
        )
        Schedules.syncNow(context)
    }

    suspend fun vote(reportId: Long, agree: Boolean) {
        db.outbox().addVote(PendingVote(UUID.randomUUID().toString(), reportId, agree, System.currentTimeMillis()))
        Schedules.syncNow(context)
    }

    /** Dernier état connu (cache), disponible sans réseau. */
    fun cachedState(): LiveState = settings.lastLiveStateJson?.let { runCatching { parse(it) }.getOrNull() } ?: LiveState.EMPTY

    /** Une requête de quelques Ko (gzip) ; appelée seulement quand l'appli est à l'écran. */
    suspend fun refreshState(): LiveState {
        if (!api.isConfigured) return cachedState()
        val raw = api.rpc("get_live_state")
        settings.lastLiveStateJson = raw
        return parse(raw)
    }

    private fun parse(raw: String): LiveState {
        val o = JSONObject(raw)
        val axes = o.optJSONObject("axes")?.let { a -> a.keys().asSequence().associateWith { a.getString(it) } }.orEmpty()
        val power = o.optJSONObject("power")?.let { p ->
            p.keys().asSequence().associateWith { p.getJSONObject(it).optString("s") == "on" }
        }.orEmpty()
        val reports = o.optJSONArray("reports")?.let { arr ->
            (0 until arr.length()).map { i ->
                val r = arr.getJSONObject(i)
                LiveReport(r.getLong("id"), r.getString("type"), r.getDouble("lat"), r.getDouble("lon"), r.optBoolean("ok"))
            }
        }.orEmpty()
        return LiveState(System.currentTimeMillis(), axes, power, reports)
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
