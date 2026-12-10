package com.gnakrylive.app.network

import com.gnakrylive.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

data class SpeedResult(val downKbps: Int, val latencyMs: Int)

/**
 * Test de débit volontairement léger : télécharge au plus [MAX_BYTES] (≈ 250 Ko)
 * d'un petit fichier statique et mesure le temps. Coût pour l'usager : < 0,3 Mo.
 */
object SpeedTest {
    private const val MAX_BYTES = 256 * 1024

    suspend fun run(): SpeedResult? = withContext(Dispatchers.IO) {
        val url = BuildConfig.SPEEDTEST_URL.takeIf { it.isNotEmpty() } ?: return@withContext null
        runCatching {
            val conn = URL("$url?t=${System.nanoTime()}").openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.useCaches = false
            // Pas de gzip : on veut mesurer les octets réellement transférés.
            conn.setRequestProperty("Accept-Encoding", "identity")
            try {
                val start = System.nanoTime()
                val input = conn.inputStream // établit la connexion et attend le 1er octet d'en-tête
                val latencyMs = ((System.nanoTime() - start) / 1_000_000).toInt()
                val buf = ByteArray(16 * 1024)
                var total = 0
                val dlStart = System.nanoTime()
                input.use {
                    while (total < MAX_BYTES) {
                        val n = it.read(buf)
                        if (n < 0) break
                        total += n
                    }
                }
                val seconds = ((System.nanoTime() - dlStart) / 1e9).coerceAtLeast(0.001)
                SpeedResult(downKbps = (total * 8 / 1000.0 / seconds).toInt(), latencyMs = latencyMs)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }
}
