package com.gnakrylive.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [PendingReport::class, PendingVote::class, NetworkMeasurement::class, Favorite::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun outbox(): OutboxDao
    abstract fun measurements(): MeasurementDao
    abstract fun favorites(): FavoriteDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "ced.db")
                // Avant la 1re version publique seulement ; ensuite, écrire des migrations.
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
