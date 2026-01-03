package com.example.first_app_on_laptop

import android.icu.util.HebrewCalendar
import android.icu.util.ULocale
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.min

object SalaryCalculator {

    data class SalaryBreakdown(
        val totalSalary: Double,
        val hours100: Double,
        val hours125: Double,
        val hours150: Double,
        val hours175: Double, // Shabbat/Holiday Overtime 1
        val hours200: Double  // Shabbat/Holiday Overtime 2
    )

    // Standard Israeli Overtime Thresholds (Daily)
    private const val REGULAR_HOURS_THRESHOLD = 8.0
    private const val OVERTIME_125_THRESHOLD = 10.0 // Up to 10 hours (8-10)

    // Shabbat/Holiday Window (Approximate defaults, typically Friday sunset to Saturday night)
    // For simplicity/robustness without user settings, we'll define fixed windows relative to the day.
    // Friday 17:00 to Saturday 20:00 is a common approximation if not using geolocation.
    private const val FRIDAY_SHABBAT_START_HOUR = 17f
    private const val SATURDAY_SHABBAT_END_HOUR = 20

    fun calculate(shift: Shift, hourlyWage: Double): SalaryBreakdown {
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dateSdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        
        try {
            val datePart = shift.date // yyyy-MM-dd
            val startPart = shift.startTime // HH:mm
            val endPart = shift.endTime // HH:mm

            val fullStartFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            
            // Construct start time
            var startDateTime = fullStartFormat.parse("$datePart $startPart") ?: return emptyBreakdown()
            
            // Construct end time
            var endDateTime = fullStartFormat.parse("$datePart $endPart") ?: return emptyBreakdown()
            
            // Handle overnight
            if (endDateTime.before(startDateTime)) {
                val cal = Calendar.getInstance()
                cal.time = endDateTime
                cal.add(Calendar.DAY_OF_MONTH, 1)
                endDateTime = cal.time
            }

            return calculateBreakdown(startDateTime, endDateTime, hourlyWage)

        } catch (e: Exception) {
            e.printStackTrace()
            return emptyBreakdown()
        }
    }

    private fun calculateBreakdown(start: Date, end: Date, wage: Double): SalaryBreakdown {
        var current = start.time
        val endTime = end.time
        
        var hours100 = 0.0
        var hours125 = 0.0
        var hours150 = 0.0
        var hours175 = 0.0
        var hours200 = 0.0

        // Iterate in 15-minute intervals (0.25 hours) for precision
        val intervalMillis = TimeUnit.MINUTES.toMillis(15)
        val intervalHours = 0.25
        
        var accumulatedHours = 0.0

        while (current < endTime) {
            val nextStep = min(current + intervalMillis, endTime)
            val durationHours = (nextStep - current) / (1000.0 * 60.0 * 60.0) // Precise fraction
            
            // Determine rate for this specific moment
            val isBonusTime = isShabbatOrHoliday(current)
            
            // Accumulated daily hours logic
            // Note: In Israel, overtime is calculated DAILY. 
            // If a shift spans two days, it usually counts as one work block.
            
            if (isBonusTime) {
                // Shabbat/Holiday Rates
                // Base: 150%
                // Overtime 1 (8-10h): 175%
                // Overtime 2 (10h+): 200%
                
                if (accumulatedHours < REGULAR_HOURS_THRESHOLD) {
                    hours150 += durationHours // Base Shabbat is 150%
                } else if (accumulatedHours < OVERTIME_125_THRESHOLD) {
                    hours175 += durationHours
                } else {
                    hours200 += durationHours
                }
            } else {
                // Regular Rates
                // Base: 100%
                // Overtime 1 (8-10h): 125%
                // Overtime 2 (10h+): 150%
                
                if (accumulatedHours < REGULAR_HOURS_THRESHOLD) {
                    hours100 += durationHours
                } else if (accumulatedHours < OVERTIME_125_THRESHOLD) {
                    hours125 += durationHours
                } else {
                    hours150 += durationHours
                }
            }

            accumulatedHours += durationHours
            current = nextStep
        }

        val totalSalary = (hours100 * wage * 1.0) +
                          (hours125 * wage * 1.25) +
                          (hours150 * wage * 1.5) +
                          (hours175 * wage * 1.75) +
                          (hours200 * wage * 2.0)

        return SalaryBreakdown(totalSalary, hours100, hours125, hours150, hours175, hours200)
    }

    private fun isShabbatOrHoliday(timeInMillis: Long): Boolean {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timeInMillis
        
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val hourOfDay = cal.get(Calendar.HOUR_OF_DAY)

        // Shabbat Detection
        if (dayOfWeek == Calendar.FRIDAY && hourOfDay >= FRIDAY_SHABBAT_START_HOUR) return true
        if (dayOfWeek == Calendar.SATURDAY && hourOfDay < SATURDAY_SHABBAT_END_HOUR) return true
        
        // Holiday Detection (Jewish)
        if (isJewishHoliday(timeInMillis)) return true

        return false
    }

    private fun isJewishHoliday(timeInMillis: Long): Boolean {
        val hebrewCalendar = HebrewCalendar(ULocale("he_IL"))
        hebrewCalendar.timeInMillis = timeInMillis
        
        val month = hebrewCalendar.get(HebrewCalendar.MONTH)
        val day = hebrewCalendar.get(HebrewCalendar.DAY_OF_MONTH)

        // Major Holidays (Yamim Tovim) usually paid at 150%
        // Note: Months in HebrewCalendar: TISHRI=0, ..., NISAN=6 or 7 depending on leap
        // Need to check constants carefully. 
        // HebrewCalendar.TISHRI is 0.
        // HebrewCalendar.NISAN is often 6 or 7.
        
        // Rosh Hashanah: Tishri 1, 2
        if (month == HebrewCalendar.TISHRI && (day == 1 || day == 2)) return true
        
        // Yom Kippur: Tishri 10
        if (month == HebrewCalendar.TISHRI && day == 10) return true
        
        // Sukkot (First Day): Tishri 15
        if (month == HebrewCalendar.TISHRI && day == 15) return true
        
        // Simchat Torah / Shemini Atzeret: Tishri 22
        if (month == HebrewCalendar.TISHRI && day == 22) return true
        
        // Passover (First Day): Nisan 15
        if (month == HebrewCalendar.NISAN && day == 15) return true
        
        // Passover (Seventh Day): Nisan 21
        if (month == HebrewCalendar.NISAN && day == 21) return true
        
        // Shavuot: Sivan 6
        if (month == HebrewCalendar.SIVAN && day == 6) return true
        
        // Independence Day (Yom HaAtzmaut): Iyar 5 (simplification, real law shifts it if on Shabbat)
        if (month == HebrewCalendar.IYAR && day == 5) return true

        // Holiday Eves (Erev Chag) often have shorter days but not necessarily 150% pay unless agreed.
        // We will stick to the major "Shabbaton" days.

        return false
    }

    private fun emptyBreakdown() = SalaryBreakdown(0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
}
