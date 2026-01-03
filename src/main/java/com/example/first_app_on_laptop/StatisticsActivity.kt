package com.example.first_app_on_laptop

import android.content.Context
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class StatisticsActivity : AppCompatActivity() {

    private lateinit var etHourlyWage: EditText
    private lateinit var actCurrencySymbol: AutoCompleteTextView
    
    // Breakdown Views
    private lateinit var tvHours100: TextView
    private lateinit var tvHours125: TextView
    private lateinit var tvHours150: TextView
    private lateinit var tvHours175: TextView
    private lateinit var tvHours200: TextView
    private lateinit var tvTotalEstimatedSalary: TextView
    
    // Month Navigation
    private lateinit var tvCurrentMonthStats: TextView
    private val currentMonthCalendar = Calendar.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_statistics)

        etHourlyWage = findViewById(R.id.etHourlyWage)
        actCurrencySymbol = findViewById(R.id.actCurrencySymbol)
        
        tvHours100 = findViewById(R.id.tvHours100)
        tvHours125 = findViewById(R.id.tvHours125)
        tvHours150 = findViewById(R.id.tvHours150)
        tvHours175 = findViewById(R.id.tvHours175)
        tvHours200 = findViewById(R.id.tvHours200)
        tvTotalEstimatedSalary = findViewById(R.id.tvTotalEstimatedSalary)
        
        tvCurrentMonthStats = findViewById(R.id.tvCurrentMonthStats)
        val btnPrevMonth = findViewById<MaterialButton>(R.id.btnPrevMonthStats)
        val btnNextMonth = findViewById<MaterialButton>(R.id.btnNextMonthStats)

        val btnSave = findViewById<Button>(R.id.btnSaveWage)

        val currencies = listOf("₪", "$", "€", "£", "¥")
        val adapter = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, currencies)
        actCurrencySymbol.setAdapter(adapter)

        btnPrevMonth.setOnClickListener { changeMonth(-1) }
        btnNextMonth.setOnClickListener { changeMonth(1) }
        tvCurrentMonthStats.setOnClickListener { showMonthPicker() }

        loadAndDisplayCurrentMonthStats()

        btnSave.setOnClickListener {
            saveWage()
        }
    }

    private fun changeMonth(amount: Int) {
        currentMonthCalendar.add(Calendar.MONTH, amount)
        loadAndDisplayCurrentMonthStats()
    }

    private fun loadAndDisplayCurrentMonthStats() {
        val monthFormat = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        tvCurrentMonthStats.text = monthFormat.format(currentMonthCalendar.time)
        
        val sharedPreferences = getSharedPreferences("ShiftApp", Context.MODE_PRIVATE)
        val wage = sharedPreferences.getFloat("hourly_wage", 0.0f)
        val currency = sharedPreferences.getString("currency_symbol", "₪") ?: "₪"

        if (wage > 0) {
            etHourlyWage.setText(wage.toString())
        }
        actCurrencySymbol.setText(currency, false)
        
        calculateStatsForMonth(wage.toDouble(), currency, currentMonthCalendar.get(Calendar.YEAR), currentMonthCalendar.get(Calendar.MONTH))
    }

    private fun calculateStatsForMonth(wage: Double, currencySymbol: String, year: Int, month: Int) {
        val sharedPreferences = getSharedPreferences("ShiftApp", Context.MODE_PRIVATE)
        val jsonString = sharedPreferences.getString("shifts_data", null)
        
        var totalSalary = 0.0
        var total100 = 0.0
        var total125 = 0.0
        var total150 = 0.0
        var total175 = 0.0
        var total200 = 0.0

        if (jsonString != null) {
            try {
                val allShifts = mutableListOf<Shift>()
                val jsonArray = JSONArray(jsonString)
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    allShifts.add(Shift(
                        obj.getLong("id"),
                        obj.getString("date"),
                        obj.getString("startTime"),
                        obj.getString("endTime")
                    ))
                }
                
                val filteredShifts = allShifts.filter { shift ->
                     try {
                        val parts = shift.date.split("-")
                        if (parts.size == 3) {
                            val shiftYear = parts[0].toInt()
                            val shiftMonth = parts[1].toInt() - 1 // 0-indexed
                            shiftYear == year && shiftMonth == month
                        } else false
                    } catch (e: Exception) { false }
                }

                for (shift in filteredShifts) {
                    val breakdown = SalaryCalculator.calculate(shift, wage)
                    totalSalary += breakdown.totalSalary
                    total100 += breakdown.hours100
                    total125 += breakdown.hours125
                    total150 += breakdown.hours150
                    total175 += breakdown.hours175
                    total200 += breakdown.hours200
                }

            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        tvHours100.text = String.format(Locale.getDefault(), "%.2f h", total100)
        tvHours125.text = String.format(Locale.getDefault(), "%.2f h", total125)
        tvHours150.text = String.format(Locale.getDefault(), "%.2f h", total150)
        tvHours175.text = String.format(Locale.getDefault(), "%.2f h", total175)
        tvHours200.text = String.format(Locale.getDefault(), "%.2f h", total200)
        
        tvTotalEstimatedSalary.text = String.format(Locale.getDefault(), "%s%.2f", currencySymbol, totalSalary)
    }

    private fun saveWage() {
        val wageText = etHourlyWage.text.toString()
        val currencySymbol = actCurrencySymbol.text.toString()
        
        val sharedPreferences = getSharedPreferences("ShiftApp", Context.MODE_PRIVATE)
        val editor = sharedPreferences.edit()

        if (currencySymbol.isNotEmpty()) {
            editor.putString("currency_symbol", currencySymbol)
        }

        if (wageText.isNotEmpty()) {
            try {
                val wage = wageText.toFloat()
                editor.putFloat("hourly_wage", wage)
                editor.apply()
                
                loadAndDisplayCurrentMonthStats()
                
                Toast.makeText(this, "Settings saved", Toast.LENGTH_SHORT).show()
            } catch (e: NumberFormatException) {
                Toast.makeText(this, "Invalid number", Toast.LENGTH_SHORT).show()
            }
        } else {
            editor.remove("hourly_wage")
            editor.apply()
            loadAndDisplayCurrentMonthStats()
            Toast.makeText(this, "Wage cleared", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showMonthPicker() {
        val sharedPreferences = getSharedPreferences("ShiftApp", Context.MODE_PRIVATE)
        val jsonString = sharedPreferences.getString("shifts_data", null) ?: return

        val availableMonths = mutableListOf<String>()
        try {
            val jsonArray = JSONArray(jsonString)
            for (i in 0 until jsonArray.length()) {
                val date = jsonArray.getJSONObject(i).getString("date")
                val yyyyMM = date.substring(0, 7)
                if (!availableMonths.contains(yyyyMM)) {
                    availableMonths.add(yyyyMM)
                }
            }
        } catch(e: Exception) { e.printStackTrace() }

        availableMonths.sortDescending()
         
        val displayList = availableMonths.map { yyyyMM ->
            val parts = yyyyMM.split("-")
            val cal = Calendar.getInstance()
            cal.set(Calendar.YEAR, parts[0].toInt())
            cal.set(Calendar.MONTH, parts[1].toInt() - 1)
            SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
        }
         
        if (displayList.isEmpty()) {
            Toast.makeText(this, "No other months with shifts", Toast.LENGTH_SHORT).show()
            return
        }

        AlertDialog.Builder(this)
            .setTitle("Select Month")
            .setItems(displayList.toTypedArray()) { _, which ->
                val selectedStr = availableMonths[which]
                val parts = selectedStr.split("-")
                currentMonthCalendar.set(Calendar.YEAR, parts[0].toInt())
                currentMonthCalendar.set(Calendar.MONTH, parts[1].toInt() - 1)
                loadAndDisplayCurrentMonthStats()
            }
            .show()
    }
}
