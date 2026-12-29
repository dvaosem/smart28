package com.dvaosem.smart28.widget

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Gate = relay that needs an impulse (on, ~1 s, off), not an on/off switch – same as the web app (gate.js).
 * Open/closed comes from the door sensor named like the gate ("Brána senzor", doorcontact_state).
 */
object Gate {
    private val NAME = Regex("gate|brán|bran", RegexOption.IGNORE_CASE)

    private fun statusOf(d: JSONObject, code: String): Any? {
        val st = d.optJSONArray("status") ?: return null
        for (i in 0 until st.length()) { val s = st.optJSONObject(i) ?: continue; if (s.optString("code") == code) return s.opt("value") }
        return null
    }

    private fun isSensor(d: JSONObject) = d.optString("category") == "mcs" || statusOf(d, "doorcontact_state") is Boolean

    fun isGate(d: JSONObject): Boolean =
        NAME.containsMatchIn(d.optString("name")) && !isSensor(d) && statusOf(d, "switch_1") is Boolean

    /** true = open, false = closed, null = unknown (no sensor or sensor offline). */
    fun isOpen(devices: JSONArray): Boolean? {
        for (i in 0 until devices.length()) {
            val d = devices.optJSONObject(i) ?: continue
            if (!isSensor(d) || !NAME.containsMatchIn(d.optString("name"))) continue
            if (!d.optBoolean("online")) return null
            return statusOf(d, "doorcontact_state") as? Boolean
        }
        return null
    }

    fun stateText(devices: JSONArray): String = when (isOpen(devices)) {
        true -> "otvorená"; false -> "zatvorená"; null -> "stav neznámy"
    }

    /** Sends the impulse. Blocking – call from a background thread. */
    fun pulse(c: Context, id: String): Boolean {
        fun cmd(v: Boolean) = S28Api.call(c, "command", JSONObject().put("id", id)
            .put("commands", JSONArray().put(JSONObject().put("code", "switch_1").put("value", v)))) != null
        if (!cmd(true)) return false
        // relay has Tuya inching (turns itself off); an early "false" through the cloud arrived almost
        // together with "true" and the pulse was too short – send it only after 5 s as a safety net
        Thread { try { Thread.sleep(5000L); cmd(false) } catch (e: Exception) { } }.start()
        return true
    }
}
