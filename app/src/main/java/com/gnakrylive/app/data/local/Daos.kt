package com.gnakrylive.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface OutboxDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addReport(r: PendingReport)

    @Query("SELECT * FROM pending_reports ORDER BY reportedAt LIMIT :limit")
    suspend fun reports(limit: Int = 50): List<PendingReport>

    @Query("DELETE FROM pending_reports WHERE clientId IN (:ids)")
    suspend fun deleteReports(ids: List<String>)

    @Query("SELECT COUNT(*) FROM pending_reports")
    fun pendingCount(): Flow<Int>

    /** Mes signalements pas encore envoyés : affichés tout de suite sur la carte. */
    @Query("SELECT * FROM pending_reports ORDER BY reportedAt")
    fun pendingReports(): Flow<List<PendingReport>>

    /** Heure du dernier signalement de ce type encore en file (anti double appui). */
    @Query("SELECT MAX(reportedAt) FROM pending_reports WHERE type = :type")
    suspend fun lastReportedAt(type: String): Long?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addVote(v: PendingVote)

    @Query("SELECT * FROM pending_votes ORDER BY votedAt LIMIT :limit")
    suspend fun votes(limit: Int = 50): List<PendingVote>

    @Query("DELETE FROM pending_votes WHERE clientId IN (:ids)")
    suspend fun deleteVotes(ids: List<String>)

    /** Purge des éléments trop vieux pour avoir encore un sens (ex. bouchon d'hier). */
    @Query("DELETE FROM pending_reports WHERE reportedAt < :before")
    suspend fun purgeReportsBefore(before: Long)
}

@Dao
interface MeasurementDao {
    @Insert
    suspend fun add(m: NetworkMeasurement)

    @Query("SELECT * FROM network_measurements ORDER BY measuredAt LIMIT :limit")
    suspend fun batch(limit: Int = 200): List<NetworkMeasurement>

    @Query("SELECT COUNT(*) FROM network_measurements")
    suspend fun count(): Int

    @Query("DELETE FROM network_measurements WHERE id IN (:ids)")
    suspend fun delete(ids: List<Long>)

    @Query("DELETE FROM network_measurements WHERE measuredAt < :before")
    suspend fun purgeBefore(before: Long)
}

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites")
    fun all(): Flow<List<Favorite>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(f: Favorite)

    @Delete
    suspend fun delete(f: Favorite)

    @Query("SELECT * FROM favorites")
    suspend fun list(): List<Favorite>

    @Query("DELETE FROM favorites")
    suspend fun clear()

    @Insert
    suspend fun insertAll(items: List<Favorite>)

    /** Remplace tous les favoris d'un coup (au plus un par type). */
    @Transaction
    suspend fun replaceAll(items: List<Favorite>) {
        clear()
        insertAll(items)
    }
}
