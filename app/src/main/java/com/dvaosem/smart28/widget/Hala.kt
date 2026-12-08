package com.dvaosem.smart28.widget

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * Snapshot of the "Hala" thermostat (found by name) incl. floor temperature.
 * Half-degree thermostats expose TempCurrent/TempSet (raw = degrees x 2) through the "props" action, like the web app.
 * Stored JSON: {id, name, online, half, cur, set, floor}
 */
object Hala {
    private val NAME = Regex("hala|hall", RegexOption.IGNORE_CASE)

    fun fmt(x: Double): String = ((x * 10).roundToInt() / 10.0).toString().replace('.', ',')

    fun snapshot(c: Context): JSONObject? =
        try { JSONObject(c.getSharedPreferences("s28", Context.MODE_PRIVATE).getString("hala", "") ?: "").takeIf { it.has("id") } } catch (e: Exception) { null }

    fun save(c: Context, j: JSONObject?) {
        val e = c.getSharedPreferences("s28", Context.MODE_PRIVATE).edit()
        if (j == null) e.remove("hala") else e.putString("hala", j.toString())
        e.apply()
    }

    private fun num(o: Any?): Double? = (o as? Number)?.toDouble()

    private fun statusOf(d: JSONObject, code: String): Any? {
        val st = d.optJSONArray("status") ?: return null
        for (i in 0 until st.length()) { val s = st.optJSONObject(i) ?: continue; if (s.optString("code") == code) return s.opt("value") }
        return null
    }

    private val HOME = Regex("dom|obýv|obyv|living", RegexOption.IGNORE_CASE)

    /** Referenčný teplomer domu: ten, ktorý web označil "ref" (Nastavenia → Kúrenie), inak teplomer s "dom" v názve. */
    private fun homeSensor(c: Context, devices: JSONArray): JSONObject? {
        var refId = c.getSharedPreferences("s28", Context.MODE_PRIVATE).getString("homeRef", null)
        try {
            val saved = JSONArray(S28Prefs.devices(c))
            for (i in 0 until saved.length()) saved.optJSONObject(i)?.let { if (it.optBoolean("ref")) refId = it.optString("id") }
        } catch (e: Exception) { }
        if (refId != null) c.getSharedPreferences("s28", Context.MODE_PRIVATE).edit().putString("homeRef", refId).apply()
        var byName: JSONObject? = null
        for (i in 0 until devices.length()) {
            val d = devices.optJSONObject(i) ?: continue
            if (statusOf(d, "va_temperature") !is Number) continue
            if (d.optString("id") == refId) return d
            if (byName == null && d.optBoolean("online") && HOME.containsMatchIn(d.optString("name"))) byName = d
        }
        return byName
    }

    /** Called from a background thread after the devices list was downloaded. */
    fun refresh(c: Context, devices: JSONArray) {
        val hs = homeSensor(c, devices)
        val home = hs?.let { num(statusOf(it, "va_temperature"))?.div(10) }
        val homeHum = hs?.let { num(statusOf(it, "va_humidity")) }
        var dev: JSONObject? = null
        for (i in 0 until devices.length()) {
            val d = devices.optJSONObject(i) ?: continue
            if (d.optString("category") == "wk" && NAME.containsMatchIn(d.optString("name"))) { dev = d; break }
        }
        if (dev == null) {
            if (home == null) { save(c, null); return }
            val j = JSONObject().put("id", "home").put("name", "Doma").put("online", true).put("home", home)
            if (homeHum != null) j.put("homeHum", homeHum)
            save(c, j); return
        }
        val id = dev.optString("id")
        val props = HashMap<String, Any?>()
        val res = S28Api.call(c, "props", JSONObject().put("id", id))
        val shadow = res?.optJSONObject("shadow") ?: res?.optJSONObject("data")?.optJSONObject("shadow") ?: res?.optJSONObject("result")?.optJSONObject("shadow")
        val arr = shadow?.optJSONArray("properties")
        if (arr != null) for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { props[it.optString("code")] = it.opt("value") }

        val half = props["TempSet"] != null
        val cur: Double?; val set: Double?
        if (half) { cur = num(props["TempCurrent"])?.div(2); set = num(props["TempSet"])?.div(2) }
        else { cur = num(props["TempCurrent"]) ?: num(statusOf(dev, "temp_current")); set = num(statusOf(dev, "temp_set")) }
        val floor = num(props["floorTemp"]) ?: num(props["temp_current2"])
        val j = JSONObject().put("id", id).put("name", dev.optString("name").trim()).put("online", dev.optBoolean("online"))
            .put("half", half)
        if (cur != null) j.put("cur", cur)
        if (set != null) j.put("set", set)
        if (floor != null) j.put("floor", floor)
        if (home != null) j.put("home", home)
        if (homeHum != null) j.put("homeHum", homeHum)
        save(c, j)
    }
}
