package com.ipn.upiicsa.splitscreen

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.util.Locale

class SplitAdapter(
    private var splits: List<SplitItem>,
    private val onItemClick: (Int) -> Unit
) : RecyclerView.Adapter<SplitAdapter.SplitViewHolder>() {

    class SplitViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val layout: View = view.findViewById(R.id.layoutSplitItem)
        val tvName: TextView = view.findViewById(R.id.tvSplitName)
        val tvDelta: TextView = view.findViewById(R.id.tvSplitDelta)
        val tvTime: TextView = view.findViewById(R.id.tvSplitTime)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SplitViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_split, parent, false)
        return SplitViewHolder(view)
    }

    override fun onBindViewHolder(holder: SplitViewHolder, position: Int) {
        val split = splits[position]
        val context = holder.itemView.context
        val isDark = (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES

        holder.tvName.text = split.name

        // Formatear tiempo alcanzado o de referencia
        holder.tvTime.text = if (split.achievedTimeMillis != null) {
            formatTime(split.achievedTimeMillis!!)
        } else {
            formatTime(split.targetTimeMillis)
        }

        // Formatear Delta y color
        if (split.deltaMillis != null) {
            val delta = split.deltaMillis!!
            val sign = if (delta >= 0) "+" else ""
            holder.tvDelta.text = "$sign${formatSeconds(delta)}"
            if (delta < 0) {
                holder.tvDelta.setTextColor(Color.parseColor("#4CAF50"))
            } else {
                holder.tvDelta.setTextColor(Color.RED)
            }
        } else {
            holder.tvDelta.text = ""
        }

        // Resaltar según modo claro u oscuro
        if (split.isCurrent) {
            if (isDark) {
                holder.layout.setBackgroundColor(Color.parseColor("#004D40"))
                holder.tvName.setTextColor(Color.WHITE)
                holder.tvTime.setTextColor(Color.WHITE)
            } else {
                holder.layout.setBackgroundColor(Color.parseColor("#E0F7FA"))
                holder.tvName.setTextColor(Color.BLACK)
                holder.tvTime.setTextColor(Color.DKGRAY)
            }
        } else if (position % 2 == 1) {
            if (isDark) {
                holder.layout.setBackgroundColor(Color.parseColor("#1E1E1E"))
                holder.tvName.setTextColor(Color.WHITE)
                holder.tvTime.setTextColor(Color.WHITE)
            } else {
                holder.layout.setBackgroundColor(Color.parseColor("#F1F3F4"))
                holder.tvName.setTextColor(Color.BLACK)
                holder.tvTime.setTextColor(Color.DKGRAY)
            }
        } else {
            holder.layout.setBackgroundColor(Color.TRANSPARENT)
            if (isDark) {
                holder.tvName.setTextColor(Color.WHITE)
                holder.tvTime.setTextColor(Color.WHITE)
            } else {
                holder.tvName.setTextColor(Color.BLACK)
                holder.tvTime.setTextColor(Color.DKGRAY)
            }
        }

        holder.itemView.setOnClickListener {
            onItemClick(position)
        }
    }

    override fun getItemCount(): Int = splits.size

    fun updateSplits(newSplits: List<SplitItem>) {
        splits = newSplits
        notifyDataSetChanged()
    }

    private fun formatTime(millis: Long): String {
        val totalSeconds = millis / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        val millisPart = (millis % 1000) / 10

        return if (hours > 0) {
            String.format(Locale.getDefault(), "%d:%02d:%02d.%02d", hours, minutes, seconds, millisPart)
        } else {
            String.format(Locale.getDefault(), "%02d:%02d.%02d", minutes, seconds, millisPart)
        }
    }

    private fun formatSeconds(millis: Long): String {
        val absMillis = Math.abs(millis)
        val seconds = absMillis / 1000
        val millisPart = (absMillis % 1000) / 10
        return String.format(Locale.getDefault(), "%d.%02d", seconds, millisPart)
    }
}
