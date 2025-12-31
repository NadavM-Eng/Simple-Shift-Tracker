package com.example.first_app_on_laptop

data class Shift(
    val id: Long,
    val date: String,      // Format: YYYY-MM-DD
    val startTime: String, // Format: HH:mm
    val endTime: String    // Format: HH:mm
)
