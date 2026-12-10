package com.gnakrylive.app.data

import android.content.Context
import com.gnakrylive.app.domain.Quartier
import com.gnakrylive.app.domain.QuartierCatalog
import org.json.JSONArray

/** Charge le référentiel embarqué (assets/quartiers.json, généré par tools/quartiers). */
object QuartierRepository {
    private const val ASSET = "quartiers.json"

    fun load(context: Context): QuartierCatalog =
        context.assets.open(ASSET).bufferedReader(Charsets.UTF_8).use { parse(it.readText()) }

    fun parse(json: String): QuartierCatalog {
        val arr = JSONArray(json)
        return QuartierCatalog(
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Quartier(o.getString("id"), o.getString("nom"), o.getString("commune"), o.getDouble("lat"), o.getDouble("lon"))
            }
        )
    }
}
