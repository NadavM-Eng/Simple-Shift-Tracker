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
        
        // Calculate duration
        val duration = calculateDuration(shift.startTime, shift.endTime)
        holder.tvDuration.text = duration
        
        holder.btnEdit.setOnClickListener {
            onEditClick(shift)
        }
    }

    override fun getItemCount() = shifts.size

    fun updateShifts(newShifts: List<Shift>) {
        shifts = newShifts
        notifyDataSetChanged()
    }

    private fun calculateDuration(start: String, end: String): String {
        try {
            val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
            val dateStart = sdf.parse(start)
            val dateEnd = sdf.parse(end)

            if (dateStart != null && dateEnd != null) {
                var diff = dateEnd.time - dateStart.time
                if (diff < 0) {
                    // Handle overnight shift (e.g. 23:00 to 02:00)
                    diff += TimeUnit.DAYS.toMillis(1)
                }

                val hours = TimeUnit.MILLISECONDS.toHours(diff)
                val minutes = TimeUnit.MILLISECONDS.toMinutes(diff) % 60
                
                return if (minutes > 0) {
                    "${hours}h ${minutes}m"
                } else {
                    "${hours}h"
                }
            }
        } catch (e: Exception) {
            return "N/A"
        }
        return ""
    }
}
