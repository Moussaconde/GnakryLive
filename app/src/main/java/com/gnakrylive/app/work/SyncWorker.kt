package com.gnakrylive.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.gnakrylive.app.App
import com.gnakrylive.app.data.ReportRepository
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * Vide la file d'attente locale : signalements, votes, puis mesures réseau.
 * Tout est envoyé par lots en une requête par type pour économiser la data.
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as App
        val api = app.api
        if (!api.isConfigured) return Result.success()
        val outbox = app.db.outbox()
        val now = System.currentTimeMillis()

        return try {
            // Un signalement de plus de 6 h n'a plus de valeur pour la carte en direct.
            outbox.purgeReportsBefore(now - 6 * HOUR)
            app.db.measurements().purgeBefore(now - 7 * 24 * HOUR)

            outbox.reports().takeIf { it.isNotEmpty() }?.let { batch ->
                val accepted = api.rpcArray(
                    "submit_reports",
                    JSONObject().put("items", ReportRepository.reportsToJson(batch)),
                )
                outbox.deleteReports((0 until accepted.length()).map { accepted.getString(it) })
            }

            outbox.votes().takeIf { it.isNotEmpty() }?.let { batch ->
                val items = JSONArray()
                batch.forEach { v ->
                    items.put(JSONObject().put("report_id", v.reportId).put("agree", v.agree).put("voted_at", v.votedAt / 1000))
                }
                api.rpc("submit_votes", JSONObject().put("items", items))
                outbox.deleteVotes(batch.map { it.clientId })
            }

            val measures = app.db.measurements()
            // Les mesures automatiques partent par paquets (≈ 6 h), sauf si on synchronise déjà.
            measures.batch().takeIf { it.isNotEmpty() }?.let { batch ->
                val items = JSONArray()
                batch.forEach { m ->
                    items.put(JSONObject().apply {
                        put("operator", m.operatorName ?: JSONObject.NULL)
                        put("mcc_mnc", m.mccMnc ?: JSONObject.NULL)
                        put("tech", m.tech)
                        put("dbm", m.dbm ?: JSONObject.NULL)
                        put("level", m.level ?: JSONObject.NULL)
                        put("quartier", m.quartier ?: JSONObject.NULL)
                        put("down_kbps", m.downKbps ?: JSONObject.NULL)
                        put("latency_ms", m.latencyMs ?: JSONObject.NULL)
                        put("measured_at", m.measuredAt / 1000)
                    })
                }
                api.rpc("submit_measurements", JSONObject().put("items", items))
                measures.delete(batch.map { it.id })
            }
            Result.success()
        } catch (e: IOException) {
            // Réseau absent / serveur injoignable : on retentera (backoff exponentiel).
            if (e is com.gnakrylive.app.data.remote.ApiClient.HttpException && e.code in 400..499 && e.code != 401 && e.code != 429) {
                Result.failure()
            } else {
                Result.retry()
            }
        }
    }

    private companion object {
        const val HOUR = 3_600_000L
    }
}
