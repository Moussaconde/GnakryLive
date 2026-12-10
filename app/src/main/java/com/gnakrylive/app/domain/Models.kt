package com.gnakrylive.app.domain

import androidx.annotation.StringRes
import com.gnakrylive.app.R

enum class Layer { TRAFFIC, POWER, NETWORK }

/**
 * Types de signalement. [code] est la valeur échangée avec le serveur
 * (enum `report_type` dans backend/supabase/migrations).
 * [icon] : emoji = icône lisible sans savoir lire, et 0 octet d'image dans l'APK.
 */
enum class ReportType(val code: String, val layer: Layer, val icon: String, @StringRes val label: Int) {
    TRAFFIC_JAM("traffic_jam", Layer.TRAFFIC, "🚗", R.string.report_traffic_jam),
    ACCIDENT("accident", Layer.TRAFFIC, "💥", R.string.report_accident),
    FLOODED("flooded", Layer.TRAFFIC, "🌊", R.string.report_flooded),
    POLICE("police", Layer.TRAFFIC, "👮", R.string.report_police),
    ROAD_CLEAR("road_clear", Layer.TRAFFIC, "✅", R.string.report_road_clear),
    POWER_OFF("power_off", Layer.POWER, "🕯️", R.string.report_power_off),
    POWER_ON("power_on", Layer.POWER, "💡", R.string.report_power_on);

    companion object {
        fun of(layer: Layer) = entries.filter { it.layer == layer }
    }
}

/** État de la ville renvoyé par `get_live_state` (voir docs/API.md). */
data class LiveState(
    val fetchedAt: Long,
    /** id d'axe -> "green" | "orange" | "red" */
    val axes: Map<String, String>,
    /** clé de quartier (id du référentiel, ou nom libre des anciennes versions) -> état du courant */
    val power: Map<String, PowerStatus>,
    val reports: List<LiveReport>,
    /** clé de quartier -> opérateur -> note sur 7 jours */
    val network: Map<String, Map<String, NetworkScore>> = emptyMap(),
) {
    companion object {
        val EMPTY = LiveState(0, emptyMap(), emptyMap(), emptyList())
    }
}

/** [since] : secondes Unix depuis lesquelles l'état est confirmé. */
data class PowerStatus(val on: Boolean, val since: Long)

/** [level] : niveau moyen 0..4 ; [samples] : nombre de mesures ; [medianKbps] : débit médian des tests. */
data class NetworkScore(val level: Double?, val samples: Int, val medianKbps: Int?)

data class LiveReport(
    val id: Long,
    val type: String,
    val lat: Double,
    val lon: Double,
    val confirmed: Boolean,
    /** Mon propre signalement (on ne me demande pas de le confirmer). */
    val mine: Boolean = false,
)
