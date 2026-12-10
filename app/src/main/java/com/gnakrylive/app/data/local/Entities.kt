package com.gnakrylive.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Signalement en attente d'envoi (« outbox »). [clientId] est un UUID généré
 * sur le téléphone : le serveur l'utilise pour ignorer les doublons si un envoi
 * est rejoué après une coupure.
 */
@Entity(tableName = "pending_reports")
data class PendingReport(
    @PrimaryKey val clientId: String,
    val type: String,
    val lat: Double?,
    val lon: Double?,
    val quartier: String?,
    val reportedAt: Long,
)

/** Confirmation (« toujours bouché ? oui/non ») en attente d'envoi. */
@Entity(tableName = "pending_votes")
data class PendingVote(
    @PrimaryKey val clientId: String,
    val reportId: Long,
    val agree: Boolean,
    val votedAt: Long,
)

/** Mesure réseau (automatique ou test de débit), envoyée par lots. */
@Entity(tableName = "network_measurements")
data class NetworkMeasurement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val operatorName: String?,
    val mccMnc: String?,
    /** "2G" | "3G" | "4G" | "5G" | "none" | "unknown" */
    val tech: String,
    val dbm: Int?,
    /** Niveau Android 0..4 */
    val level: Int?,
    val quartier: String?,
    val downKbps: Int? = null,
    val latencyMs: Int? = null,
    val measuredAt: Long,
)

/** Lieux favoris (maison, travail, boutique) et alertes associées. */
@Entity(tableName = "favorites")
data class Favorite(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** "home" | "work" | "shop" */
    val kind: String,
    val label: String,
    val lat: Double?,
    val lon: Double?,
    val quartier: String?,
    val alertPower: Boolean = true,
    val alertTraffic: Boolean = false,
)
