package com.dvaosem.smart28.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.dvaosem.smart28.R
import com.dvaosem.smart28.ui.MainActivity
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/** Small home-screen widget for the "Hala" thermostat: current / target / floor temperature, target -/+. */
class HalaWidget : AppWidgetProvider() {

    companion object {
        const val ACTION_STEP = "com.dvaosem.smart28.HALA_STEP"
        const val ACTION_REFRESH = "com.dvaosem.smart28.HALA_REFRESH"

        fun ids(c: Context): IntArray =
            AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c, HalaWidget::class.java))
        fun hasWidgets(c: Context) = ids(c).isNotEmpty()
        fun refreshAll(c: Context) { val m = AppWidgetManager.getInstance(c); for (id in ids(c)) render(c, m, id) }

        private fun pi(c: Context, req: Int, i: Intent) =
            PendingIntent.getBroadcast(c, req, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        fun render(c: Context, mgr: AppWidgetManager, widgetId: Int) {
            val rv = RemoteViews(c.packageName, R.layout.widget_hala)
            rv.setOnClickPendingIntent(R.id.h_title, PendingIntent.getActivity(
                c, 11, Intent(c, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            rv.setOnClickPendingIntent(R.id.h_refresh, pi(c, 12, Intent(c, HalaWidget::class.java).setAction(ACTION_REFRESH)))
            val s = Hala.snapshot(c)
            if (s == null) {
                rv.setTextViewText(R.id.h_title, "Hala")
                rv.setTextViewText(R.id.h_cur, "–")
                rv.setTextViewText(R.id.h_set, "Termostat Hala sa nenašiel")
                rv.setViewVisibility(R.id.h_floor, View.GONE)
                rv.setViewVisibility(R.id.h_btns, View.GONE)
            } else {
                val online = s.optBoolean("online")
                rv.setTextViewText(R.id.h_title, s.optString("name") + if (online) "" else " (offline)")
                rv.setTextViewText(R.id.h_cur, if (s.has("cur")) Hala.fmt(s.getDouble("cur")) + "°" else "–")
                rv.setTextViewText(R.id.h_set, if (s.has("set")) "cieľ " + Hala.fmt(s.getDouble("set")) + "°" else "cieľ –")
                if (s.has("floor")) { rv.setViewVisibility(R.id.h_floor, View.VISIBLE); rv.setTextViewText(R.id.h_floor, "podlaha " + Hala.fmt(s.getDouble("floor")) + "°") }
                else rv.setViewVisibility(R.id.h_floor, View.GONE)
                rv.setViewVisibility(R.id.h_btns, View.VISIBLE)
                if (online && s.has("set")) {
                    val step = Intent(c, HalaWidget::class.java).setAction(ACTION_STEP).putExtra("k", S28Prefs.cmdKey(c))
                    rv.setOnClickPendingIntent(R.id.h_minus, pi(c, 13, Intent(step).putExtra("d", -1)))
                    rv.setOnClickPendingIntent(R.id.h_plus, pi(c, 14, Intent(step).putExtra("d", 1)))
                }
            }
            mgr.updateAppWidget(widgetId, rv)
        }

        /** Re-downloads devices + props of Hala; safe on a background thread. */
        fun fetchAndRender(c: Context): Boolean {
            val arr = S28Api.call(c, "devices")?.optJSONArray("devices") ?: return false
            S28Prefs.saveDevices(c, arr.toString())
            Hala.refresh(c, arr)
            refreshAll(c); SmartWidget.refreshAll(c)
            return true
        }
    }

    override fun onUpdate(context: Context, mgr: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) render(context, mgr, id)
        val p = goAsync(); Thread { try { fetchAndRender(context) } finally { p.finish() } }.start()
    }

    override fun onEnabled(context: Context) {
        val req = PeriodicWorkRequestBuilder<RefreshWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("s28-refresh", ExistingPeriodicWorkPolicy.KEEP, req)
    }

    override fun onDisabled(context: Context) {
        if (!SmartWidget.hasWidgets(context)) WorkManager.getInstance(context).cancelUniqueWork("s28-refresh")
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_REFRESH -> { val p = goAsync(); Thread { try { fetchAndRender(context) } finally { p.finish() } }.start() }
            ACTION_STEP -> {
                if (intent.getStringExtra("k") != S28Prefs.cmdKey(context)) return
                val dir = intent.getIntExtra("d", 0); if (dir == 0) return
                val s = Hala.snapshot(context) ?: return
                if (!s.has("set")) return
                val half = s.optBoolean("half")
                val cur = s.getDouble("set")
                val raw = if (half) (cur * 2).roundToInt() + dir else cur.roundToInt() + dir
                val value = if (half) raw.coerceIn(10, 70) else raw.coerceIn(5, 30)
                s.put("set", if (half) value / 2.0 else value.toDouble())
                Hala.save(context, s); refreshAll(context)
                val id = s.optString("id")
                val p = goAsync()
                Thread {
                    try {
                        val cmd = JSONObject().put("id", id).put("commands", JSONArray().put(JSONObject().put("code", "temp_set").put("value", value)))
                        if (S28Api.call(context, "command", cmd) == null) fetchAndRender(context)
                    } finally { p.finish() }
                }.start()
            }
            else -> super.onReceive(context, intent)
        }
    }
}
