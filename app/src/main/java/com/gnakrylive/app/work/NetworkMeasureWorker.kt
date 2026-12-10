package com.gnakrylive.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.gnakrylive.app.App
import com.gnakrylive.app.network.CellReader

/**
 * Mesure passive (aucune donnée mobile consommée) : opérateur, 2G/3G/4G, signal.
 * Ne tourne que si l'usager a donné son accord.
 */
class NetworkMeasureWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as App
        if (!app.settings.networkMeasureConsent) return Result.success()

        val snapshot = CellReader(applicationContext).read() ?: return Result.success()
        app.db.measurements().add(snapshot.toMeasurement(app.settings.quartier))

        // ~12 mesures = 6 h : on envoie le paquet (≈ 1 Ko compressé).
        if (app.db.measurements().count() >= BATCH_SIZE) Schedules.syncNow(applicationContext)
        return Result.success()
    }

    private companion object {
        const val BATCH_SIZE = 12
    }
}
