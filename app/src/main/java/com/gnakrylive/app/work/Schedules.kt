package com.gnakrylive.app.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * Toutes les tâches de fond passent par WorkManager : il respecte le mode Doze
 * et les économiseurs de batterie des constructeurs, et survit aux redémarrages.
 */
object Schedules {
    private const val SYNC = "sync"
    private const val MEASURE = "network-measure"
    private const val POWER = "power-watch"

    /** Envoie la file d'attente dès qu'une connexion est disponible. */
    fun syncNow(context: Context) {
        val req = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        // APPEND_OR_REPLACE : un nouveau signalement ne relance pas un envoi déjà en cours.
        WorkManager.getInstance(context).enqueueUniqueWork(SYNC, ExistingWorkPolicy.APPEND_OR_REPLACE, req)
    }

    /** Mesure réseau toutes les 30 min (minimum Android : 15 min), batterie non critique. */
    fun enableNetworkMeasure(context: Context) {
        val req = PeriodicWorkRequestBuilder<NetworkMeasureWorker>(30, TimeUnit.MINUTES, 10, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(MEASURE, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun disableNetworkMeasure(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(MEASURE)
    }

    /**
     * Alerte « courant revenu » : une vérification par heure environ, seulement avec réseau
     * (≈ 0,5 Ko par appel, soit moins de 0,5 Mo par mois). Rien n'est appelé sans quartier favori.
     */
    fun enablePowerWatch(context: Context) {
        val req = PeriodicWorkRequestBuilder<PowerWatchWorker>(1, TimeUnit.HOURS, 20, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(POWER, ExistingPeriodicWorkPolicy.KEEP, req)
    }
}
