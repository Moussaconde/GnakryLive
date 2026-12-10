package com.gnakrylive.app.network

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.telephony.CellInfo
import android.telephony.CellSignalStrength
import android.telephony.CellSignalStrengthCdma
import android.telephony.CellSignalStrengthGsm
import android.telephony.CellSignalStrengthLte
import android.telephony.CellSignalStrengthNr
import android.telephony.CellSignalStrengthTdscdma
import android.telephony.CellSignalStrengthWcdma
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import com.gnakrylive.app.data.local.NetworkMeasurement

data class CellSnapshot(
    val operatorName: String?,
    val mccMnc: String?,
    val tech: String,
    val dbm: Int?,
    val level: Int?,
) {
    fun toMeasurement(quartier: String?) = NetworkMeasurement(
        operatorName = operatorName, mccMnc = mccMnc, tech = tech, dbm = dbm, level = level,
        quartier = quartier, measuredAt = System.currentTimeMillis(),
    )
}

/**
 * Lecture de l'état radio SANS permission sensible :
 * - Android 10+ : getSignalStrength().cellSignalStrengths donne la techno et le dBm.
 * - Android 8–9 : getNetworkType() (autorisé sans permission sur ces versions)
 *   + niveau global sur Android 9.
 * On lit la SIM utilisée pour les données (cas fréquent des téléphones double SIM).
 */
class CellReader(private val context: Context) {

    fun read(): CellSnapshot? {
        val base = context.getSystemService(TelephonyManager::class.java) ?: return null
        val subId = SubscriptionManager.getDefaultDataSubscriptionId()
        val tm = if (subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) base.createForSubscriptionId(subId) else base
        if (tm.simState != TelephonyManager.SIM_STATE_READY) return null

        val operator = tm.networkOperatorName?.takeIf { it.isNotBlank() }
        val mccMnc = tm.networkOperator?.takeIf { it.isNotBlank() }

        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> readQ(tm, operator, mccMnc)
            else -> readLegacy(tm, operator, mccMnc)
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun readQ(tm: TelephonyManager, operator: String?, mccMnc: String?): CellSnapshot {
        val strengths = tm.signalStrength?.cellSignalStrengths.orEmpty()
        val best = strengths.maxByOrNull { it.level }
            ?: return CellSnapshot(operator, mccMnc, if (operator == null) "none" else "unknown", null, null)
        return CellSnapshot(operator, mccMnc, techOf(best), best.dbm.takeIf { it != CellInfo.UNAVAILABLE }, best.level)
    }

    // Android 8–9 uniquement : getNetworkType() n'y exige aucune permission
    // (READ_PHONE_STATE n'est requis qu'à partir d'Android 11). Ceinture et bretelles : runCatching.
    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun readLegacy(tm: TelephonyManager, operator: String?, mccMnc: String?): CellSnapshot {
        val tech = runCatching { techOfNetworkType(tm.networkType) }.getOrDefault("unknown")
        val level = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) tm.signalStrength?.level else null
        return CellSnapshot(operator, mccMnc, tech, null, level)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun techOf(s: CellSignalStrength): String = when (s) {
        is CellSignalStrengthNr -> "5G"
        is CellSignalStrengthLte -> "4G"
        is CellSignalStrengthWcdma, is CellSignalStrengthTdscdma -> "3G"
        is CellSignalStrengthGsm, is CellSignalStrengthCdma -> "2G"
        else -> "unknown"
    }

    @Suppress("DEPRECATION")
    private fun techOfNetworkType(t: Int): String = when (t) {
        TelephonyManager.NETWORK_TYPE_GPRS, TelephonyManager.NETWORK_TYPE_EDGE,
        TelephonyManager.NETWORK_TYPE_CDMA, TelephonyManager.NETWORK_TYPE_1xRTT,
        TelephonyManager.NETWORK_TYPE_IDEN, TelephonyManager.NETWORK_TYPE_GSM -> "2G"
        TelephonyManager.NETWORK_TYPE_UMTS, TelephonyManager.NETWORK_TYPE_EVDO_0,
        TelephonyManager.NETWORK_TYPE_EVDO_A, TelephonyManager.NETWORK_TYPE_HSDPA,
        TelephonyManager.NETWORK_TYPE_HSUPA, TelephonyManager.NETWORK_TYPE_HSPA,
        TelephonyManager.NETWORK_TYPE_EVDO_B, TelephonyManager.NETWORK_TYPE_EHRPD,
        TelephonyManager.NETWORK_TYPE_HSPAP, TelephonyManager.NETWORK_TYPE_TD_SCDMA -> "3G"
        TelephonyManager.NETWORK_TYPE_LTE, TelephonyManager.NETWORK_TYPE_IWLAN -> "4G"
        TelephonyManager.NETWORK_TYPE_NR -> "5G"
        else -> "unknown"
    }
}
