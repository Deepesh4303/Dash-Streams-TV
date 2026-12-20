package com.dashstreamer.tv

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class RecentStreamsAdapter(
    private val onSelect: (String) -> Unit,
    private val onRemove: (String) -> Unit
) : RecyclerView.Adapter<RecentStreamsAdapter.ViewHolder>() {

    private val items = mutableListOf<String>()

    fun submitList(newItems: List<String>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_recent_stream, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val container: View = itemView.findViewById(R.id.itemContainer)
        private val tvBadge: TextView = itemView.findViewById(R.id.tvTypeBadge)
        private val tvUrl: TextView = itemView.findViewById(R.id.tvUrl)
        private val btnRemove: Button = itemView.findViewById(R.id.btnRemove)

        fun bind(url: String) {
            tvBadge.text = StreamClassifier.classify(url).label
            tvUrl.text = url
            container.setOnClickListener { onSelect(url) }
            btnRemove.setOnClickListener { onRemove(url) }
        }
    }
}
