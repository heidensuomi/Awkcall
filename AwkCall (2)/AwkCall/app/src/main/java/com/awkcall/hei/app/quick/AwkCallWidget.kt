package com.awkcall.hei.app.quick

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.awkcall.hei.app.AwkCallApplication
import com.awkcall.hei.app.R
import com.awkcall.hei.app.call.CallScheduler
import com.awkcall.hei.app.util.runAsync
import com.awkcall.hei.app.util.secondsLabel

class AwkCallWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        runAsync { render(context, appWidgetManager, appWidgetIds) }
    }

    companion object {
        suspend fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, AwkCallWidget::class.java))
            if (ids.isNotEmpty()) render(context, manager, ids)
        }

        private suspend fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val app = context.applicationContext as AwkCallApplication
            val settings = app.settings.snapshot()
            val pendingAt = app.settings.pendingAtNow()
            val scheduled = pendingAt != 0L && pendingAt > System.currentTimeMillis() - CallScheduler.STALE_MS

            val tap = PendingIntent.getBroadcast(
                context, 0,
                Intent(context, QuickCallReceiver::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val views = RemoteViews(context.packageName, R.layout.widget_awkcall).apply {
                setTextViewText(
                    R.id.widget_status,
                    if (scheduled) "Call scheduled" else "In ${secondsLabel(settings.shortcutDelay)}"
                )
                setOnClickPendingIntent(R.id.widget_root, tap)
                setOnClickPendingIntent(R.id.widget_button, tap)
            }
            ids.forEach { manager.updateAppWidget(it, views) }
        }
    }
}
