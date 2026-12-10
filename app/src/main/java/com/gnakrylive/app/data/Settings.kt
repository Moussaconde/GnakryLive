package com.gnakrylive.app.data

import android.content.Context
import androidx.core.content.edit

/** Préférences simples (pas de DataStore : une dépendance de moins). */
class Settings(context: Context) {
    private val p = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var onboarded: Boolean
        get() = p.getBoolean("onboarded", false)
        set(v) = p.edit { putBoolean("onboarded", v) }

    /** Quartier déclaré à la 1re ouverture (texte libre au départ, id du référentiel ensuite). */
    var quartier: String?
        get() = p.getString("quartier", null)
        set(v) = p.edit { putString("quartier", v) }

    var networkMeasureConsent: Boolean
        get() = p.getBoolean("measure_consent", false)
        set(v) = p.edit { putBoolean("measure_consent", v) }

    // Session anonyme Supabase (aucune donnée personnelle).
    var accessToken: String?
        get() = p.getString("access_token", null)
        set(v) = p.edit { putString("access_token", v) }
    var refreshToken: String?
        get() = p.getString("refresh_token", null)
        set(v) = p.edit { putString("refresh_token", v) }
    var tokenExpiresAt: Long
        get() = p.getLong("token_expires_at", 0)
        set(v) = p.edit { putLong("token_expires_at", v) }

    /** Signalements auxquels j'ai déjà répondu « oui / non » (les plus récents, au plus 300). */
    var votedReports: List<Long>
        get() = p.getString("voted_reports", null)?.split(",")?.mapNotNull { it.toLongOrNull() }.orEmpty()
        set(v) = p.edit { putString("voted_reports", v.takeLast(300).joinToString(",")) }

    /** Heure du dernier test de débit (≈ 0,25 Mo chacun : on les espace). */
    var lastSpeedTestAt: Long
        get() = p.getLong("last_speed_test_at", 0)
        set(v) = p.edit { putLong("last_speed_test_at", v) }

    /** Sujets de notification push auxquels ce téléphone est abonné (« power_<quartier> »). */
    var pushTopics: Set<String>
        get() = p.getStringSet("push_topics", null).orEmpty().toSet()
        set(v) = p.edit { putStringSet("push_topics", v) }

    /** Couches de la carte choisies par l'usager (voir MapLayers.encode). */
    var mapLayers: String?
        get() = p.getString("map_layers", null)
        set(v) = p.edit { putString("map_layers", v) }

    /** Dernier état reçu, affiché tout de suite au démarrage même sans réseau. */
    var lastLiveStateJson: String?
        get() = p.getString("live_state", null)
        set(v) = p.edit { putString("live_state", v) }

    /** Heure (ms) de réception de [lastLiveStateJson]. */
    var lastLiveStateAt: Long
        get() = p.getLong("live_state_at", 0)
        set(v) = p.edit { putLong("live_state_at", v) }
}
