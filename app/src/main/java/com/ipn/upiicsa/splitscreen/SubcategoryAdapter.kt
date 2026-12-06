package com.ipn.upiicsa.splitscreen

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.util.Locale

class SubcategoryAdapter(
    private var subcategories: List<SubcategoryItem>,
    private val onItemClick: (Int) -> Unit,
    private val onItemLongClick: (Int) -> Unit,
    private val onStartDrag: (RecyclerView.ViewHolder) -> Unit
) : RecyclerView.Adapter<SubcategoryAdapter.SubcategoryViewHolder>() {

    class SubcategoryViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvName: TextView = view.findViewById(R.id.tvSubcategoryName)
        val tvPB: TextView = view.findViewById(R.id.tvSubcategoryPB)
        val ivDragHandle: ImageView = view.findViewById(R.id.ivSubDragHandle)
        val layoutItem: View = view.findViewById(R.id.layoutSubcategoryItem)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SubcategoryViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_subcategory, parent, false)
        return SubcategoryViewHolder(view)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onBindViewHolder(holder: SubcategoryViewHolder, position: Int) {
        val subcategory = subcategories[position]
        holder.tvName.text = subcategory.name

        val totalPbMillis = subcategory.splits.lastOrNull()?.targetTimeMillis
        if (totalPbMillis != null && totalPbMillis > 0) {
            holder.tvPB.text = "PB: ${formatTime(totalPbMillis)}"
        } else {
            holder.tvPB.text = "PB: Sin tiempo"
        }

        holder.layoutItem.setOnClickListener { onItemClick(position) }
        holder.layoutItem.setOnLongClickListener {
            onItemLongClick(position)
            true
        }

        holder.ivDragHandle.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN) {
                onStartDrag(holder)
            }
            false
        }
    }

    override fun getItemCount(): Int = subcategories.size

    fun updateSubcategories(newSubcategories: List<SubcategoryItem>) {
        subcategories = newSubcategories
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
}
