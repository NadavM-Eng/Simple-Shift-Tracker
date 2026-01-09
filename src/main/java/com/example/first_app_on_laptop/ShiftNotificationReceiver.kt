package com.example.first_app_on_laptop

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ShiftNotificationReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val sharedPreferences = context.getSharedPreferences("ShiftApp", Context.MODE_PRIVATE)
        val isActive = sharedPreferences.getBoolean("is_active", false)

        if (isActive) {
            val date = sharedPreferences.getString("active_date", "") ?: ""
            val startTime = sharedPreferences.getString("active_start", "") ?: ""
            val endTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

            val newShift = Shift(System.currentTimeMillis(), date, startTime, endTime)

            // Load existing shifts
            val shiftsJsonString = sharedPreferences.getString("shifts_data", null)
            val jsonArray = if (shiftsJsonString != null) JSONArray(shiftsJsonString) else JSONArray()

            val shiftJsonObject = org.json.JSONObject()
            shiftJsonObject.put("id", newShift.id)
            shiftJsonObject.put("date", newShift.date)
            shiftJsonObject.put("startTime", newShift.startTime)
            shiftJsonObject.put("endTime", newShift.endTime)
            jsonArray.put(shiftJsonObject)

            // Save updated list and clear active shift
            sharedPreferences.edit()
                .putString("shifts_data", jsonArray.toString())
                .putBoolean("is_active", false)
                .remove("active_date")
                .remove("active_start")
                .apply()

            // Stop the foreground service
            val serviceIntent = Intent(context, ShiftService::class.java)
            context.stopService(serviceIntent)

            // Send a broadcast to update the UI
            val updateIntent = Intent("com.example.first_app_on_laptop.SHIFT_UPDATED")
            context.sendBroadcast(updateIntent)
        }
    }
}
