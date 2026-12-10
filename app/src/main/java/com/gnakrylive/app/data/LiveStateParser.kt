package com.gnakrylive.app.data

import com.gnakrylive.app.domain.LiveReport
import com.gnakrylive.app.domain.LiveState
import com.gnakrylive.app.domain.NetworkScore
import com.gnakrylive.app.domain.PowerStatus
import org.json.JSONObject

/**
 * Lecture tolérante de la réponse `get_live_state` : un champ absent ou mal formé
 * est ignoré plutôt que de faire échouer tout l'affichage.
 */
object LiveStateParser {

    /** { "Madina": { "s": "on", "since": 1796915300 } } -> états valides uniquement. */
    fun parsePower(p: JSONObject?): Map<String, PowerStatus> = p?.let {
        p.keys().asSequence().mapNotNull { k ->
            val e = p.optJSONObject(k) ?: return@mapNotNull null
            val s = e.optString("s")
            if (s != "on" && s != "off") return@mapNotNull null
            k to PowerStatus(on = s == "on", since = e.optLong("since"))
        }.toMap()
    }.orEmpty()

    fun parse(raw: String, fetchedAt: Long): LiveState {
        val o = JSONObject(raw)
        val axes = o.optJSONObject("axes")?.let { a ->
            a.keys().asSequence().mapNotNull { k -> a.optString(k).takeIf { it in AXIS_COLORS }?.let { k to it } }.toMap()
        }.orEmpty()
        val power = parsePower(o.optJSONObject("power"))
        val reports = o.optJSONArray("reports")?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                val r = arr.optJSONObject(i) ?: return@mapNotNull null
                runCatching {
                    LiveReport(r.getLong("id"), r.getString("type"), r.getDouble("lat"), r.getDouble("lon"), r.optBoolean("ok"), r.optBoolean("me"))
                }.getOrNull()
            }
        }.orEmpty()
        val network = o.optJSONObject("network")?.let { n ->
            n.keys().asSequence().mapNotNull { q ->
                val ops = n.optJSONObject(q) ?: return@mapNotNull null
                q to ops.keys().asSequence().mapNotNull { op ->
                    val e = ops.optJSONObject(op) ?: return@mapNotNull null
                    op to NetworkScore(
                        level = e.optDouble("lvl").takeIf { !it.isNaN() }?.coerceIn(0.0, 4.0),
                        samples = e.optInt("n"),
                        medianKbps = if (e.isNull("kbps")) null else e.optInt("kbps"),
                    )
                }.toMap()
            }.toMap()
        }.orEmpty()
        return LiveState(fetchedAt, axes, power, reports, network)
    }

    private val AXIS_COLORS = setOf("green", "orange", "red")
}
