package com.example.first_app_on_laptop

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class WidgetUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val updateIntent = Intent(context, ShiftWidgetProvider::class.java).apply {
            action = ShiftWidgetProvider.SHIFT_UPDATED
        }
        context.sendBroadcast(updateIntent)
    }
}
