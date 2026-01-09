package com.example.first_app_on_laptop

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ShiftToggleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val sharedPreferences = context.getSharedPreferences("ShiftApp", Context.MODE_PRIVATE)
        val isActive = sharedPreferences.getBoolean("is_active", false)

        if (isActive) {
            endShift(context, sharedPreferences)
        } else {
            startShift(context, sharedPreferences)
        }

        // Send a general update broadcast to all components
        context.sendBroadcast(Intent("com.example.first_app_on_laptop.SHIFT_UPDATED"))
    }

    private fun startShift(context: Context, prefs: SharedPreferences) {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val startTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

        prefs.edit()
            .putBoolean("is_active", true)
            .putString("active_date", date)
            .putString("active_start", startTime)
            .putLong("start_time_millis", System.currentTimeMillis())
            .apply()

        // Start the main notification service
        val serviceIntent = Intent(context, ShiftService::class.java).apply {
            putExtra("EXTRA_START_TIME", startTime)
        }
        context.startService(serviceIntent)

        // Start the widget update service
        val widgetUpdateIntent = Intent(context, WidgetUpdateService::class.java)
        context.startService(widgetUpdateIntent)
    }

    private fun endShift(context: Context, prefs: SharedPreferences) {
        val date = prefs.getString("active_date", "") ?: ""
        val startTime = prefs.getString("active_start", "") ?: ""
        val endTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

        val newShift = Shift(System.currentTimeMillis(), date, startTime, endTime)

        val shiftsJsonString = prefs.getString("shifts_data", null)
        val jsonArray = if (shiftsJsonString != null) JSONArray(shiftsJsonString) else JSONArray()

        val shiftJsonObject = org.json.JSONObject()
        shiftJsonObject.put("id", newShift.id)
        shiftJsonObject.put("date", newShift.date)
        shiftJsonObject.put("startTime", newShift.startTime)
        shiftJsonObject.put("endTime", newShift.endTime)
        jsonArray.put(shiftJsonObject)

        prefs.edit()
            .putString("shifts_data", jsonArray.toString())
            .putBoolean("is_active", false)
            .remove("active_date")
            .remove("active_start")
            .remove("start_time_millis")
            .apply()

        // Stop the main notification service
        val serviceIntent = Intent(context, ShiftService::class.java)
        context.stopService(serviceIntent)

        // Stop the widget update service
        val widgetUpdateIntent = Intent(context, WidgetUpdateService::class.java)
        context.stopService(widgetUpdateIntent)
    }
}
