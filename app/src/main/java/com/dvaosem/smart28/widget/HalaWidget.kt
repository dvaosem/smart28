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
        const val ACTION_REFRESH = "com.dvaosem.smart28.HALA_REFRESH"

        fun ids(c: Context): IntArray =
            AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c, HalaWidget::class.java))
        fun hasWidgets(c: Context) = ids(c).isNotEmpty()
        fun refreshAll(c: Context) { val m = AppWidgetManager.getInstance(c); for (id in ids(c)) render(c, m, id) }

        private fun pi(c: Context, req: Int, i: Intent) =
            PendingIntent.getBroadcast(c, req, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        fun render(c: Context, mgr: AppWidgetManager, widgetId: Int) {
            val rv = RemoteViews(c.packageName, R.layout.widget_hala)
            val st = HalaStyle.load(c, widgetId)
            val online = Hala.snapshot(c)?.optBoolean("online", true) ?: true
            rv.setOnClickPendingIntent(R.id.h_root, PendingIntent.getActivity(
                c, 11, Intent(c, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            rv.setInt(R.id.h_bg, "setImageAlpha", (255 * st.bg / 100).coerceIn(0, 255))
            rv.setImageViewBitmap(R.id.h_txt, HalaStyle.bitmap(c, HalaStyle.valueText(c, st), st, if (online) 255 else 120))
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

    override fun onDeleted(context: Context, appWidgetIds: IntArray) { HalaStyle.delete(context, appWidgetIds) }

    override fun onDisabled(context: Context) {
        if (!SmartWidget.hasWidgets(context)) WorkManager.getInstance(context).cancelUniqueWork("s28-refresh")
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_REFRESH -> { val p = goAsync(); Thread { try { fetchAndRender(context) } finally { p.finish() } }.start() }
            else -> super.onReceive(context, intent)
        }
    }
}
