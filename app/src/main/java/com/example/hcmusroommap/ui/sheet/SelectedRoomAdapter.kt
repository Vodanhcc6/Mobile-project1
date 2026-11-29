package com.example.hcmusroommap.ui.sheet

import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.hcmusroommap.R
import com.google.android.material.button.MaterialButton

data class SelectedRoomRow(val id: String, val code: String, val description: String, val hidden: Boolean,
    val title: String = code, val unavailable: Boolean = false)

class SelectedRoomAdapter(private val locate: (String) -> Unit, private val remove: (String) -> Unit) :
    ListAdapter<SelectedRoomRow, SelectedRoomAdapter.Holder>(object : DiffUtil.ItemCallback<SelectedRoomRow>() {
        override fun areItemsTheSame(a: SelectedRoomRow, b: SelectedRoomRow) = a.id == b.id
        override fun areContentsTheSame(a: SelectedRoomRow, b: SelectedRoomRow) = a == b
    }) {
    class Holder(val row: LinearLayout, val description: TextView, val hidden: TextView,
        val remove: MaterialButton) : RecyclerView.ViewHolder(row)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val context = parent.context
        val row = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            isFocusable = true
        }
        val texts = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val description = TextView(context).apply { textSize = 15f; setTextColor(context.getColor(R.color.map_text)); setPadding(0, 12, 0, 12) }
        val hidden = TextView(context).apply { setText(R.string.hidden_by_filter); textSize = 12f; setTextColor(context.getColor(R.color.text_secondary)) }
        texts.addView(description); texts.addView(hidden)
        row.addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val remove = MaterialButton(ContextThemeWrapper(context, com.google.android.material.R.style.Widget_Material3_Button_IconButton)).apply { setText(R.string.remove_symbol) }
        row.addView(remove, LinearLayout.LayoutParams((56 * context.resources.displayMetrics.density).toInt(),
            (48 * context.resources.displayMetrics.density).toInt()))
        return Holder(row, description, hidden, remove)
    }
    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        holder.description.text = item.description
        holder.hidden.isVisible = item.hidden
        val context = holder.row.context
        holder.description.setTextColor(context.getColor(if (item.unavailable) R.color.map_booked_mark else R.color.map_text))
        holder.row.contentDescription = if (item.hidden) context.getString(R.string.room_info,
            item.description, context.getString(R.string.hidden_by_filter)) else item.description
        holder.remove.contentDescription = context.getString(R.string.remove_room, item.title)
        holder.row.setOnClickListener { locate(item.id) }
        holder.remove.setOnClickListener { remove(item.id) }
    }
}
