package com.example.first_app_on_laptop

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : AppCompatActivity() {

    private val shifts = mutableListOf<Shift>()
    private lateinit var shiftAdapter: ShiftAdapter
    private lateinit var tvTotalHours: TextView
    private lateinit var btnCurrentMonth: MaterialButton
    private lateinit var btnTitle: MaterialButton
    private lateinit var fabStartShift: FloatingActionButton
    private lateinit var drawerLayout: DrawerLayout
    private val currentMonthCalendar = Calendar.getInstance()
    private var activeShift: Shift? = null 

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Force light mode
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        // Load saved data
        loadShifts()
        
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
                R.id.nav_stats -> Toast.makeText(this, "Statistics coming soon", Toast.LENGTH_SHORT).show()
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
        btnCurrentMonth = findViewById(R.id.btnCurrentMonth)
        val btnPrevMonth = findViewById<MaterialButton>(R.id.btnPrevMonth)
        val btnNextMonth = findViewById<MaterialButton>(R.id.btnNextMonth)
        
        btnPrevMonth.setOnClickListener {
            changeMonth(-1)
        }
        
        btnNextMonth.setOnClickListener {
            changeMonth(1)
        }

        btnCurrentMonth.setOnClickListener {
             showMonthPicker()
        }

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
        
        // Load active shift state and update UI
        loadActiveShift()
        
        fabStartShift.setOnClickListener {
            handleStartShiftClick()
        }
        
        updateMonthDisplay()
    }

    private fun handleStartShiftClick() {
        if (activeShift == null) {
            // Start Shift
            val calendar = Calendar.getInstance()
            val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(calendar.time)
            val startTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(calendar.time)
            
            activeShift = Shift(System.currentTimeMillis(), date, startTime, "")
            saveActiveShift() // Save state
            
            fabStartShift.contentDescription = "End Shift"
            fabStartShift.setImageResource(android.R.drawable.ic_media_pause)
            
            Toast.makeText(this, "Shift Started at $startTime", Toast.LENGTH_SHORT).show()
            
        } else {
            // End Shift
            val calendar = Calendar.getInstance()
            val endTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(calendar.time)
            
            val finalShift = activeShift!!.copy(endTime = endTime)
            
            addShift(finalShift) // This saves shifts list
            
            activeShift = null
            saveActiveShift() // Clear active state
            
            fabStartShift.contentDescription = "Start Shift"
            fabStartShift.setImageResource(android.R.drawable.ic_media_play)
            
            Toast.makeText(this, "Shift Ended at $endTime", Toast.LENGTH_SHORT).show()
        }
    }

    // Persistence Methods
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
                    shifts.add(Shift(
                        obj.getLong("id"),
                        obj.getString("date"),
                        obj.getString("startTime"),
                        obj.getString("endTime")
                    ))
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
        if (isActive) {
            val date = sharedPreferences.getString("active_date", "") ?: ""
            val start = sharedPreferences.getString("active_start", "") ?: ""
            activeShift = Shift(System.currentTimeMillis(), date, start, "")
            
            fabStartShift.contentDescription = "End Shift"
            fabStartShift.setImageResource(android.R.drawable.ic_media_pause)
        }
    }

    private fun changeMonth(amount: Int) {
        currentMonthCalendar.add(Calendar.MONTH, amount)
        updateMonthDisplay()
    }

    private fun updateMonthDisplay() {
        val monthFormat = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        btnCurrentMonth.text = monthFormat.format(currentMonthCalendar.time)
        filterAndDisplayShifts()
    }

    private fun filterAndDisplayShifts() {
        val selectedMonth = currentMonthCalendar.get(Calendar.MONTH)
        val selectedYear = currentMonthCalendar.get(Calendar.YEAR)
        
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
        calculateTotalHours(filteredShifts)
    }

    private fun showMonthPicker() {
         val availableMonths = shifts.map { shift ->
             try {
                val parts = shift.date.split("-")
                if (parts.size == 3) "${parts[0]}-${parts[1]}" else ""
             } catch(e: Exception) { "" }
         }.filter { it.isNotEmpty() }.distinct().sortedDescending()
         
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
        val calendar = Calendar.getInstance()
        calendar.time = currentMonthCalendar.time
        
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH)
        val day = calendar.get(Calendar.DAY_OF_MONTH)

        DatePickerDialog(this, { _, selectedYear, selectedMonth, selectedDay ->
            val formattedDate = String.format(Locale.getDefault(), "%04d-%02d-%02d", selectedYear, selectedMonth + 1, selectedDay)
            showStartTimePickerSequence(formattedDate)
        }, year, month, day).show()
    }

    private fun showStartTimePickerSequence(date: String) {
        val calendar = Calendar.getInstance()
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)

        val picker = TimePickerDialog(this, android.R.style.Theme_Holo_Light_Dialog_NoActionBar, { _, selectedHour, selectedMinute ->
            val startTime = String.format(Locale.getDefault(), "%02d:%02d", selectedHour, selectedMinute)
            showEndTimePickerSequence(date, startTime)
        }, hour, minute, true)
        
        picker.setTitle("Start Time")
        picker.window?.setBackgroundDrawableResource(android.R.color.transparent)
        picker.show()
    }

    private fun showEndTimePickerSequence(date: String, startTime: String) {
        val calendar = Calendar.getInstance()
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)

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
        saveShifts() // Save to persistence
        val parts = shift.date.split("-")
        if (parts.size == 3) {
            val year = parts[0].toInt()
            val month = parts[1].toInt() - 1
            currentMonthCalendar.set(Calendar.YEAR, year)
            currentMonthCalendar.set(Calendar.MONTH, month)
        }
        updateMonthDisplay()
    }
    
    private fun updateShift(oldShift: Shift, newShift: Shift) {
        val index = shifts.indexOfFirst { it.id == oldShift.id }
        if (index != -1) {
            shifts[index] = newShift
            saveShifts() // Save to persistence
            updateMonthDisplay()
        }
    }
    
    private fun deleteShift(shift: Shift) {
        shifts.removeIf { it.id == shift.id }
        saveShifts() // Save to persistence
        updateMonthDisplay()
    }

    private fun calculateTotalHours(filteredShifts: List<Shift>) {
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
    }

    private fun showDatePicker(editText: TextInputEditText) {
        val calendar = Calendar.getInstance()
        if (editText.text.toString().isNotEmpty()) {
             try {
                 val parts = editText.text.toString().split("-")
                 if (parts.size == 3) {
                     calendar.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
                 }
             } catch (e: Exception) {}
        } else {
            calendar.time = currentMonthCalendar.time
        }
        
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH)
        val day = calendar.get(Calendar.DAY_OF_MONTH)

        DatePickerDialog(this, { _, selectedYear, selectedMonth, selectedDay ->
            val formattedDate = String.format(Locale.getDefault(), "%04d-%02d-%02d", selectedYear, selectedMonth + 1, selectedDay)
            editText.setText(formattedDate)
        }, year, month, day).show()
    }

    private fun showTimePicker(editText: TextInputEditText) {
        val calendar = Calendar.getInstance()
        if (editText.text.toString().isNotEmpty()) {
            try {
                val parts = editText.text.toString().split(":")
                if (parts.size == 2) {
                    calendar.set(Calendar.HOUR_OF_DAY, parts[0].toInt())
                    calendar.set(Calendar.MINUTE, parts[1].toInt())
                }
            } catch (e: Exception) {}
        }

        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)

        val picker = TimePickerDialog(this, android.R.style.Theme_Holo_Light_Dialog_NoActionBar, { _, selectedHour, selectedMinute ->
            val formattedTime = String.format(Locale.getDefault(), "%02d:%02d", selectedHour, selectedMinute)
            editText.setText(formattedTime)
        }, hour, minute, true)
        
        picker.setTitle("Select Time")
        picker.window?.setBackgroundDrawableResource(android.R.color.transparent)
        picker.show()
    }
}
