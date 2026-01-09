package com.example.first_app_on_laptop

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat

class WidgetUpdateService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var timerRunnable: Runnable

    companion object {
        const val WIDGET_UPDATE_CHANNEL_ID = "WidgetUpdateChannel"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        timerRunnable = Runnable {
            val intent = Intent(this, ShiftWidgetProvider::class.java).apply {
                action = ShiftWidgetProvider.SHIFT_UPDATED
            }
            sendBroadcast(intent)

            handler.postDelayed(timerRunnable, 1000)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = NotificationCompat.Builder(this, WIDGET_UPDATE_CHANNEL_ID)
            .setContentTitle("Shift Timer Active")
            .setContentText("Widget timer is running.")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(2, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(2, notification)
        }

        handler.post(timerRunnable)

        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(timerRunnable)
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                WIDGET_UPDATE_CHANNEL_ID,
                "Widget Update Service Channel",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(serviceChannel)
        }
    }
}
