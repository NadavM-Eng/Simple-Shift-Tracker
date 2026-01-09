package com.example.first_app_on_laptop

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.navigation.NavigationView
import com.google.android.material.textfield.TextInputEditText
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private val shifts = mutableListOf<Shift>()
    private lateinit var shiftAdapter: ShiftAdapter
    private lateinit var tvTotalHours: TextView
    private lateinit var tvTotalSalary: TextView
    private lateinit var btnCurrentMonth: MaterialButton
    private lateinit var btnTitle: MaterialButton
    private lateinit var fabStartShift: FloatingActionButton
    private lateinit var drawerLayout: DrawerLayout
    private val currentMonthCalendar = java.util.Calendar.getInstance()
    private var activeShift: Shift? = null

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            Toast.makeText(this, "Permission granted. You can now start a shift.", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Notification permission denied.", Toast.LENGTH_SHORT).show()
        }
    }

    private val shiftUpdateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == "com.example.first_app_on_laptop.SHIFT_UPDATED") {
                loadShifts()
                loadActiveShift()
                updateMonthDisplay()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)

        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        loadShifts()

        val intentFilter = IntentFilter("com.example.first_app_on_laptop.SHIFT_UPDATED")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(shiftUpdateReceiver, intentFilter, RECEIVER_EXPORTED)
        } else {
            registerReceiver(shiftUpdateReceiver, intentFilter)
        }

        drawerLayout = findViewById(R.id.drawerLayout)
        drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED)

        val navigationView = findViewById<NavigationView>(R.id.navigationView)

        val topAppBar = findViewById<MaterialToolbar>(R.id.topAppBar)
        topAppBar.setNavigationOnClickListener {
            drawerLayout.openDrawer(GravityCompat.START)
        }

        navigationView.setNavigationItemSelectedListener { menuItem ->
            when (menuItem.itemId) {
                R.id.nav_shifts -> {}
                R.id.nav_stats -> {
                    val intent = Intent(this, StatisticsActivity::class.java)
                    startActivity(intent)
                }
                R.id.nav_settings -> Toast.makeText(this, "Settings coming soon", Toast.LENGTH_SHORT).show()
            }
            drawerLayout.closeDrawer(GravityCompat.START)
            true
        }

        btnTitle = findViewById(R.id.btnTitle)
        btnTitle.setOnClickListener {
            showEditTitleDialog(btnTitle)
        }

        tvTotalHours = findViewById(R.id.tvTotalHours)
        tvTotalSalary = findViewById(R.id.tvTotalSalary)
        btnCurrentMonth = findViewById(R.id.btnCurrentMonth)
        val btnPrevMonth = findViewById<MaterialButton>(R.id.btnPrevMonth)
        val btnNextMonth = findViewById<MaterialButton>(R.id.btnNextMonth)

        btnPrevMonth.setOnClickListener { changeMonth(-1) }
        btnNextMonth.setOnClickListener { changeMonth(1) }
        btnCurrentMonth.setOnClickListener { showMonthPicker() }

        val rvShifts = findViewById<RecyclerView>(R.id.rvShifts)

        shiftAdapter = ShiftAdapter(shifts) { shift ->
            showEditShiftDialog(shift)
        }

        rvShifts.adapter = shiftAdapter
        rvShifts.layoutManager = LinearLayoutManager(this)

        val fabAddShift = findViewById<ExtendedFloatingActionButton>(R.id.fabAddShift)
        fabAddShift.setOnClickListener {
            showAddShiftDialogSequence()
        }

        fabStartShift = findViewById(R.id.fabStartShift)

        loadActiveShift()

        fabStartShift.setOnClickListener {
             if (activeShift == null) {
                startNewShift()
            } else {
                endCurrentShift()
            }
        }

        updateMonthDisplay()
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(shiftUpdateReceiver)
    }
    
    override fun onResume() {
        super.onResume()
        loadShifts()
        loadActiveShift()
        updateMonthDisplay()
    }

    private fun startNewShift() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }

        val calendar = java.util.Calendar.getInstance()
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(calendar.time)
        val startTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(calendar.time)

        activeShift = Shift(System.currentTimeMillis(), date, startTime, "")
        saveActiveShift()
        loadActiveShift()

        val serviceIntent = Intent(this, ShiftService::class.java).apply {
            putExtra("EXTRA_START_TIME", startTime)
        }
        startService(serviceIntent)

        sendBroadcast(Intent("com.example.first_app_on_laptop.SHIFT_UPDATED"))
        Toast.makeText(this, "Shift Started at $startTime", Toast.LENGTH_SHORT).show()
    }

    private fun endCurrentShift() {
        val calendar = java.util.Calendar.getInstance()
        val endTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(calendar.time)

        val finalShift = activeShift!!.copy(endTime = endTime)
        addShift(finalShift)

        activeShift = null
        saveActiveShift()
        loadActiveShift()

        stopService(Intent(this, ShiftService::class.java))

        sendBroadcast(Intent("com.example.first_app_on_laptop.SHIFT_UPDATED"))
        Toast.makeText(this, "Shift Ended at $endTime", Toast.LENGTH_SHORT).show()
    }

    private fun saveShifts() {
        val sharedPreferences = getSharedPreferences("ShiftApp", MODE_PRIVATE)
        val editor = sharedPreferences.edit()
        val jsonArray = JSONArray()
        for (shift in shifts) {
            val jsonObject = JSONObject()
            jsonObject.put("id", shift.id)
            jsonObject.put("date", shift.date)
            jsonObject.put("startTime", shift.startTime)
            jsonObject.put("endTime", shift.endTime)
            jsonArray.put(jsonObject)
        }
        editor.putString("shifts_data", jsonArray.toString())
        editor.apply()
    }

    private fun loadShifts() {
        val sharedPreferences = getSharedPreferences("ShiftApp", MODE_PRIVATE)
        val jsonString = sharedPreferences.getString("shifts_data", null)
        if (jsonString != null) {
            shifts.clear()
            try {
                val jsonArray = JSONArray(jsonString)
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    shifts.add(
                        Shift(
                            obj.getLong("id"),
                            obj.getString("date"),
                            obj.getString("startTime"),
                            obj.getString("endTime")
                        )
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun saveActiveShift() {
        val sharedPreferences = getSharedPreferences("ShiftApp", MODE_PRIVATE)
        val editor = sharedPreferences.edit()
        if (activeShift != null) {
            editor.putBoolean("is_active", true)
            editor.putString("active_date", activeShift!!.date)
            editor.putString("active_start", activeShift!!.startTime)
        } else {
            editor.putBoolean("is_active", false)
        }
        editor.apply()
    }

    private fun loadActiveShift() {
        val sharedPreferences = getSharedPreferences("ShiftApp", MODE_PRIVATE)
        val isActive = sharedPreferences.getBoolean("is_active", false)
        activeShift = if (isActive) {
            val date = sharedPreferences.getString("active_date", "") ?: ""
            val start = sharedPreferences.getString("active_start", "") ?: ""
            fabStartShift.contentDescription = "End Shift"
            fabStartShift.setImageResource(android.R.drawable.ic_media_pause)
            Shift(System.currentTimeMillis(), date, start, "")
        } else {
            fabStartShift.contentDescription = "Start Shift"
            fabStartShift.setImageResource(android.R.drawable.ic_media_play)
            null
        }
    }

    private fun changeMonth(amount: Int) {
        currentMonthCalendar.add(java.util.Calendar.MONTH, amount)
        updateMonthDisplay()
    }

    private fun updateMonthDisplay() {
        val monthFormat = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        btnCurrentMonth.text = monthFormat.format(currentMonthCalendar.time)
        filterAndDisplayShifts()
    }

    private fun filterAndDisplayShifts() {
        val selectedMonth = currentMonthCalendar.get(java.util.Calendar.MONTH)
        val selectedYear = currentMonthCalendar.get(java.util.Calendar.YEAR)

        val filteredShifts = shifts.filter { shift ->
            try {
                val parts = shift.date.split("-")
                if (parts.size == 3) {
                    val shiftYear = parts[0].toInt()
                    val shiftMonth = parts[1].toInt() - 1
                    shiftYear == selectedYear && shiftMonth == selectedMonth
                } else false
            } catch (e: Exception) {
                false
            }
        }.sortedWith(Comparator { s1, s2 ->
            val dateResult = s1.date.compareTo(s2.date)
            if (dateResult != 0) {
                dateResult
            } else {
                s1.startTime.compareTo(s2.startTime)
            }
        })

        shiftAdapter.updateShifts(filteredShifts)
        calculateTotals(filteredShifts)
    }

    private fun showMonthPicker() {
        val availableMonths = shifts.map {
            try {
                val parts = it.date.split("-")
                if (parts.size == 3) "${parts[0]}-${parts[1]}" else ""
            } catch (e: Exception) {
                ""
            }
        }.filter { it.isNotEmpty() }.distinct().sortedDescending()

        val displayList = availableMonths.map { yyyyMM ->
            val parts = yyyyMM.split("-")
            val cal = java.util.Calendar.getInstance()
            cal.set(java.util.Calendar.YEAR, parts[0].toInt())
            cal.set(java.util.Calendar.MONTH, parts[1].toInt() - 1)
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
                currentMonthCalendar.set(java.util.Calendar.YEAR, parts[0].toInt())
                currentMonthCalendar.set(java.util.Calendar.MONTH, parts[1].toInt() - 1)
                updateMonthDisplay()
            }
            .show()
    }

    private fun showEditTitleDialog(button: MaterialButton) {
        val input = EditText(this)
        input.setText(button.text)

        AlertDialog.Builder(this)
            .setTitle("Edit Title")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                button.text = input.text.toString()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showAddShiftDialogSequence() {
        val calendar = java.util.Calendar.getInstance()
        calendar.time = currentMonthCalendar.time

        val year = calendar.get(java.util.Calendar.YEAR)
        val month = calendar.get(java.util.Calendar.MONTH)
        val day = calendar.get(java.util.Calendar.DAY_OF_MONTH)

        DatePickerDialog(this, { _, selectedYear, selectedMonth, selectedDay ->
            val formattedDate = String.format(Locale.getDefault(), "%04d-%02d-%02d", selectedYear, selectedMonth + 1, selectedDay)
            showStartTimePickerSequence(formattedDate)
        }, year, month, day).show()
    }

    private fun showStartTimePickerSequence(date: String) {
        val calendar = java.util.Calendar.getInstance()
        val hour = calendar.get(java.util.Calendar.HOUR_OF_DAY)
        val minute = calendar.get(java.util.Calendar.MINUTE)

        val picker = TimePickerDialog(this, android.R.style.Theme_Holo_Light_Dialog_NoActionBar, { _, selectedHour, selectedMinute ->
            val startTime = String.format(Locale.getDefault(), "%02d:%02d", selectedHour, selectedMinute)
            showEndTimePickerSequence(date, startTime)
        }, hour, minute, true)

        picker.setTitle("Start Time")
        picker.window?.setBackgroundDrawableResource(android.R.color.transparent)
        picker.show()
    }

    private fun showEndTimePickerSequence(date: String, startTime: String) {
        val calendar = java.util.Calendar.getInstance()
        val hour = calendar.get(java.util.Calendar.HOUR_OF_DAY)
        val minute = calendar.get(java.util.Calendar.MINUTE)

        val picker = TimePickerDialog(this, android.R.style.Theme_Holo_Light_Dialog_NoActionBar, { _, selectedHour, selectedMinute ->
            val endTime = String.format(Locale.getDefault(), "%02d:%02d", selectedHour, selectedMinute)
            val shift = Shift(System.currentTimeMillis(), date, startTime, endTime)
            addShift(shift)
        }, hour, minute, true)

        picker.setTitle("End Time")
        picker.window?.setBackgroundDrawableResource(android.R.color.transparent)
        picker.show()
    }

    private fun showEditShiftDialog(shift: Shift) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_shift, null)

        val etShiftDate = dialogView.findViewById<TextInputEditText>(R.id.etShiftDate)
        val etStartTime = dialogView.findViewById<TextInputEditText>(R.id.etStartTime)
        val etEndTime = dialogView.findViewById<TextInputEditText>(R.id.etEndTime)

        etShiftDate.setText(shift.date)
        etStartTime.setText(shift.startTime)
        etEndTime.setText(shift.endTime)

        etShiftDate.setOnClickListener { showDatePicker(etShiftDate) }
        etStartTime.setOnClickListener { showTimePicker(etStartTime) }
        etEndTime.setOnClickListener { showTimePicker(etEndTime) }

        AlertDialog.Builder(this)
            .setTitle("Edit Shift")
            .setView(dialogView)
            .setPositiveButton("Save") { _, _ ->
                val date = etShiftDate.text.toString()
                val startTime = etStartTime.text.toString()
                val endTime = etEndTime.text.toString()

                if (date.isNotEmpty() && startTime.isNotEmpty() && endTime.isNotEmpty()) {
                    val newShift = shift.copy(date = date, startTime = startTime, endTime = endTime)
                    updateShift(shift, newShift)
                }
            }
            .setNegativeButton("Cancel", null)
            .setNeutralButton("Delete") { _, _ ->
                deleteShift(shift)
            }
            .show()
    }

    private fun addShift(shift: Shift) {
        shifts.add(shift)
        saveShifts()
        val parts = shift.date.split("-")
        if (parts.size == 3) {
            val year = parts[0].toInt()
            val month = parts[1].toInt() - 1
            currentMonthCalendar.set(java.util.Calendar.YEAR, year)
            currentMonthCalendar.set(java.util.Calendar.MONTH, month)
        }
        updateMonthDisplay()
    }

    private fun updateShift(oldShift: Shift, newShift: Shift) {
        val index = shifts.indexOfFirst { it.id == oldShift.id }
        if (index != -1) {
            shifts[index] = newShift
            saveShifts()
            updateMonthDisplay()
        }
    }

    private fun deleteShift(shift: Shift) {
        shifts.removeIf { it.id == shift.id }
        saveShifts()
        updateMonthDisplay()
    }

    private fun calculateTotals(filteredShifts: List<Shift>) {
        var totalMinutes = 0L
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())

        for (shift in filteredShifts) {
            try {
                val start = sdf.parse(shift.startTime)
                val end = sdf.parse(shift.endTime)
                if (start != null && end != null) {
                    var diff = end.time - start.time
                    if (diff < 0) diff += TimeUnit.DAYS.toMillis(1)
                    totalMinutes += TimeUnit.MILLISECONDS.toMinutes(diff)
                }
            } catch (e: Exception) {
                // Ignore
            }
        }

        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        tvTotalHours.text = String.format(Locale.getDefault(), "Total Time: %02d:%02d", hours, minutes)

        val sharedPreferences = getSharedPreferences("ShiftApp", Context.MODE_PRIVATE)
        val wage = sharedPreferences.getFloat("hourly_wage", 0.0f)
        val currency = sharedPreferences.getString("currency_symbol", "₪") ?: "₪"

        if (wage > 0) {
            tvTotalSalary.visibility = View.VISIBLE
            var totalSalary = 0.0
            for (shift in filteredShifts) {
                totalSalary += SalaryCalculator.calculate(shift, wage.toDouble()).totalSalary
            }
            tvTotalSalary.text = String.format(Locale.getDefault(), "Total Salary: %s%.2f", currency, totalSalary)
        } else {
            tvTotalSalary.visibility = View.GONE
        }
    }

    private fun showDatePicker(editText: TextInputEditText) {
        val calendar = java.util.Calendar.getInstance()
        if (editText.text.toString().isNotEmpty()) {
            try {
                val parts = editText.text.toString().split("-")
                if (parts.size == 3) {
                    calendar.set(java.util.Calendar.YEAR, parts[0].toInt())
                    calendar.set(java.util.Calendar.MONTH, parts[1].toInt() - 1)
                    calendar.set(java.util.Calendar.DAY_OF_MONTH, parts[2].toInt())
                }
            } catch (e: Exception) {}
        } else {
            calendar.time = currentMonthCalendar.time
        }

        val year = calendar.get(java.util.Calendar.YEAR)
        val month = calendar.get(java.util.Calendar.MONTH)
        val day = calendar.get(java.util.Calendar.DAY_OF_MONTH)

        DatePickerDialog(this, { _, selectedYear, selectedMonth, selectedDay ->
            val formattedDate = String.format(Locale.getDefault(), "%04d-%02d-%02d", selectedYear, selectedMonth + 1, selectedDay)
            editText.setText(formattedDate)
        }, year, month, day).show()
    }

    private fun showTimePicker(editText: TextInputEditText) {
        val calendar = java.util.Calendar.getInstance()
        if (editText.text.toString().isNotEmpty()) {
            try {
                val parts = editText.text.toString().split(":")
                if (parts.size == 2) {
                    calendar.set(java.util.Calendar.HOUR_OF_DAY, parts[0].toInt())
                    calendar.set(java.util.Calendar.MINUTE, parts[1].toInt())
                }
            } catch (e: Exception) {}
        }

        val hour = calendar.get(java.util.Calendar.HOUR_OF_DAY)
        val minute = calendar.get(java.util.Calendar.MINUTE)

        val picker = TimePickerDialog(this, android.R.style.Theme_Holo_Light_Dialog_NoActionBar, { _, selectedHour, selectedMinute ->
            val formattedTime = String.format(Locale.getDefault(), "%02d:%02d", selectedHour, selectedMinute)
            editText.setText(formattedTime)
        }, hour, minute, true)

        picker.setTitle("Select Time")
        picker.window?.setBackgroundDrawableResource(android.R.color.transparent)
        picker.show()
    }
}
