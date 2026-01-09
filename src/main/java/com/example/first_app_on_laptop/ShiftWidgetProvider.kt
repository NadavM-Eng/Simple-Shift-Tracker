package com.example.first_app_on_laptop

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.util.Locale
import java.util.concurrent.TimeUnit

class ShiftWidgetProvider : AppWidgetProvider() {

    companion object {
        const val SHIFT_UPDATED = "com.example.first_app_on_laptop.SHIFT_UPDATED"
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == SHIFT_UPDATED) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(ComponentName(context, ShiftWidgetProvider::class.java))
            onUpdate(context, appWidgetManager, appWidgetIds)
        }
    }

    private fun updateAppWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
        val views = RemoteViews(context.packageName, R.layout.shift_widget_layout)
        val sharedPreferences = context.getSharedPreferences("ShiftApp", Context.MODE_PRIVATE)
        val isActive = sharedPreferences.getBoolean("is_active", false)

        if (isActive) {
            val startTimeMillis = sharedPreferences.getLong("start_time_millis", System.currentTimeMillis())
            val elapsedMillis = System.currentTimeMillis() - startTimeMillis

            val hours = TimeUnit.MILLISECONDS.toHours(elapsedMillis)
            val minutes = TimeUnit.MILLISECONDS.toMinutes(elapsedMillis) % 60
            val seconds = TimeUnit.MILLISECONDS.toSeconds(elapsedMillis) % 60

            val timeString = String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds)
            views.setTextViewText(R.id.tv_timer, timeString)
            views.setImageViewResource(R.id.btn_toggle_shift, android.R.drawable.ic_media_pause)
        } else {
            views.setTextViewText(R.id.tv_timer, "00:00:00")
            views.setImageViewResource(R.id.btn_toggle_shift, android.R.drawable.ic_media_play)
        }

        val intent = Intent(context, ShiftToggleReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        views.setOnClickPendingIntent(R.id.btn_toggle_shift, pendingIntent)

        appWidgetManager.updateAppWidget(appWidgetId, views)
    }
}
