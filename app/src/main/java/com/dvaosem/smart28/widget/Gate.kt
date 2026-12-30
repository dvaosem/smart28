package com.dvaosem.smart28.widget

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Gate = relay that needs an impulse (off, on, 2 s, off – Tuya inching is not relied on), not an on/off switch – same as the web app (gate.js).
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

    private val busy = AtomicBoolean(false)

    internal fun relay(c: Context, id: String, on: Boolean): Boolean =
        S28Api.call(c, "command", JSONObject().put("id", id)
            .put("commands", JSONArray().put(JSONObject().put("code", "switch_1").put("value", on)))) != null

    /**
     * Sends the impulse: off (the relay may have stayed on), on, 2 s, off.
     * GateOffWorker switches the relay off later if this process is killed or the last call fails.
     * Blocking – call from a background thread.
     */
    fun pulse(c: Context, id: String): Boolean {
        if (!busy.compareAndSet(false, true)) return true   // impulse already running
        try {
            if (!relay(c, id, false)) return false
            GateOffWorker.schedule(c, id)
            Thread.sleep(1000L)
            val ok = relay(c, id, true)
            if (ok) Thread.sleep(2000L)
            if (relay(c, id, false)) GateOffWorker.cancel(c, id)
            return ok
        } finally { busy.set(false) }
    }
}

/** Safety net: makes sure the gate relay does not stay switched on. */
class GateOffWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        val id = inputData.getString("id") ?: return Result.failure()
        return if (Gate.relay(applicationContext, id, false)) Result.success()
        else if (runAttemptCount < 5) Result.retry() else Result.failure()
    }

    companion object {
        fun schedule(c: Context, id: String) {
            val req = OneTimeWorkRequestBuilder<GateOffWorker>()
                .setInitialDelay(20L, TimeUnit.SECONDS)
                .setInputData(workDataOf("id" to id))
                .build()
            WorkManager.getInstance(c).enqueueUniqueWork("gate-off-$id", ExistingWorkPolicy.REPLACE, req)
        }
        fun cancel(c: Context, id: String) { WorkManager.getInstance(c).cancelUniqueWork("gate-off-$id") }
    }
}
