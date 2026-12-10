package com.gnakrylive.app.data.remote

import com.gnakrylive.app.BuildConfig
import com.gnakrylive.app.data.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Client HTTP minimal vers Supabase (Auth + PostgREST/RPC).
 *
 * Choix : HttpURLConnection + org.json, tous deux fournis par Android.
 * Zéro bibliothèque réseau = APK plus petit. Sur Android, HttpURLConnection
 * demande et décompresse le gzip automatiquement, ce qui divise les réponses JSON par ~5.
 */
class ApiClient(private val settings: Settings) {

    class HttpException(val code: Int, body: String) : IOException("HTTP $code: $body")

    private val base = BuildConfig.API_URL.trimEnd('/')
    private val authMutex = Mutex()

    val isConfigured: Boolean get() = BuildConfig.ANON_KEY.isNotEmpty()

    /** Appelle une fonction SQL exposée (`/rest/v1/rpc/<name>`). */
    suspend fun rpc(name: String, args: JSONObject = JSONObject()): String {
        val token = ensureSession()
        return try {
            post("/rest/v1/rpc/$name", args.toString(), token)
        } catch (e: HttpException) {
            if (e.code != 401) throw e
            settings.tokenExpiresAt = 0 // jeton refusé : on force un rafraîchissement
            post("/rest/v1/rpc/$name", args.toString(), ensureSession())
        }
    }

    suspend fun rpcArray(name: String, args: JSONObject = JSONObject()) = JSONArray(rpc(name, args))
    suspend fun rpcObject(name: String, args: JSONObject = JSONObject()) = JSONObject(rpc(name, args))

    /**
     * Session anonyme : un identifiant aléatoire, sans nom ni numéro de téléphone.
     * Il sert au score de confiance et à la limitation des abus.
     */
    private suspend fun ensureSession(): String = authMutex.withLock {
        val now = System.currentTimeMillis()
        settings.accessToken?.let { if (settings.tokenExpiresAt - 60_000 > now) return it }

        val refresh = settings.refreshToken
        val json = if (refresh != null) {
            runCatching {
                post("/auth/v1/token?grant_type=refresh_token", JSONObject().put("refresh_token", refresh).toString(), null)
            }.getOrElse { e ->
                if (e is HttpException && e.code in 400..499) signUpAnonymously() else throw e
            }
        } else {
            signUpAnonymously()
        }
        val o = JSONObject(json)
        val access = o.getString("access_token")
        settings.accessToken = access
        settings.refreshToken = o.getString("refresh_token")
        settings.tokenExpiresAt = now + o.optLong("expires_in", 3600) * 1000
        access
    }

    private suspend fun signUpAnonymously() =
        post("/auth/v1/signup", JSONObject().put("data", JSONObject()).toString(), null)

    private suspend fun post(path: String, body: String, bearer: String?): String = withContext(Dispatchers.IO) {
        val conn = URL(base + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15_000
            conn.readTimeout = 20_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("apikey", BuildConfig.ANON_KEY)
            conn.setRequestProperty("Authorization", "Bearer ${bearer ?: BuildConfig.ANON_KEY}")
            conn.outputStream.use { it.write(body.toByteArray()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw HttpException(code, text.take(300))
            text
        } finally {
            conn.disconnect()
        }
    }
}
