package com.example.first_app_on_laptop

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class ShiftAdapter(
    private var shifts: List<Shift>,
    private val onEditClick: (Shift) -> Unit
) : RecyclerView.Adapter<ShiftAdapter.ShiftViewHolder>() {

    class ShiftViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvDate: TextView = view.findViewById(R.id.tvDate)
        val tvTimeRange: TextView = view.findViewById(R.id.tvTimeRange)
        val tvDuration: TextView = view.findViewById(R.id.tvDuration)
        val tvNextDayIndicator: TextView = view.findViewById(R.id.tvNextDayIndicator)
        val btnEdit: MaterialButton = view.findViewById(R.id.btnEdit)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ShiftViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_shift, parent, false)
        return ShiftViewHolder(view)
    }

    override fun onBindViewHolder(holder: ShiftViewHolder, position: Int) {
        val shift = shifts[position]
        
        holder.tvDate.text = shift.date
        holder.tvTimeRange.text = "${shift.startTime} - ${shift.endTime}"
        
        // Calculate duration and check for next day
        val (duration, isNextDay) = calculateDurationAndDay(shift.startTime, shift.endTime)
        holder.tvDuration.text = duration
        holder.tvNextDayIndicator.visibility = if (isNextDay) View.VISIBLE else View.GONE
        
        holder.btnEdit.setOnClickListener {
            onEditClick(shift)
        }
    }

    override fun getItemCount() = shifts.size

    fun updateShifts(newShifts: List<Shift>) {
        shifts = newShifts
        notifyDataSetChanged()
    }

    private fun calculateDurationAndDay(start: String, end: String): Pair<String, Boolean> {
        try {
            val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
            val dateStart = sdf.parse(start)
            val dateEnd = sdf.parse(end)

            if (dateStart != null && dateEnd != null) {
                var diff = dateEnd.time - dateStart.time
                val isNextDay = diff < 0
                if (isNextDay) {
                    diff += TimeUnit.DAYS.toMillis(1)
                }

                val hours = TimeUnit.MILLISECONDS.toHours(diff)
                val minutes = TimeUnit.MILLISECONDS.toMinutes(diff) % 60
                
                val durationString = String.format(Locale.getDefault(), "%02d:%02d", hours, minutes)
                return Pair(durationString, isNextDay)
            }
        } catch (e: Exception) {
            return Pair("N/A", false)
        }
        return Pair("", false)
    }
}
