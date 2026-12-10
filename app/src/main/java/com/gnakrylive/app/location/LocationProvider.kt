package com.gnakrylive.app.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Position ponctuelle via le LocationManager d'Android, sans Google Play Services
 * (≈ 1 Mo de moins et fonctionne aussi sur les téléphones sans services Google).
 * Utilisée uniquement au moment d'un signalement, appli ouverte.
 */
object LocationProvider {

    fun hasPermission(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Pourquoi la position manque : sert à dire à l'usager quoi faire. */
    enum class Missing { NO_PERMISSION, DISABLED, NOT_FOUND }

    fun whyMissing(context: Context): Missing {
        if (!hasPermission(context)) return Missing.NO_PERMISSION
        val lm = context.getSystemService(LocationManager::class.java) ?: return Missing.DISABLED
        val enabled = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .any { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
        return if (enabled) Missing.NOT_FOUND else Missing.DISABLED
    }

    @SuppressLint("MissingPermission")
    suspend fun current(context: Context, timeoutMs: Long = 8_000): Location? {
        if (!hasPermission(context)) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
        if (providers.isEmpty()) return null

        val now = System.currentTimeMillis()
        val recent = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .filter { now - it.time < 2 * 60_000 }
            .minByOrNull { it.accuracy }
        if (recent != null) return recent

        // Le réseau (antennes/Wi-Fi) répond en 1–3 s ; le GPS peut prendre 30 s à froid.
        val provider = providers.first()
        return withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        lm.removeUpdates(this)
                        if (cont.isActive) cont.resume(location)
                    }
                    // Implémentées explicitement : abstraites avant Android 11.
                    @Deprecated("Deprecated in API 29")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                    override fun onProviderEnabled(provider: String) = Unit
                    override fun onProviderDisabled(provider: String) = Unit
                }
                lm.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
                cont.invokeOnCancellation { lm.removeUpdates(listener) }
            }
        }
    }
}
