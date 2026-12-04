package com.example.autoclockin

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class LogAdapter(private val logs: List<LogEntry>) : RecyclerView.Adapter<LogAdapter.LogViewHolder>() {

    inner class LogViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivIcon: ImageView = view.findViewById(R.id.ivLogIcon)
        val tvMessage: TextView = view.findViewById(R.id.tvLogMessage)
        val tvTime: TextView = view.findViewById(R.id.tvLogTime)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LogViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_log, parent, false)
        return LogViewHolder(view)
    }

    override fun onBindViewHolder(holder: LogViewHolder, position: Int) {
        val log = logs[position]
        holder.tvMessage.text = log.message
        holder.tvTime.text = log.formattedTime

        // Set icon based on log type
        when (log.type) {
            LogType.SUCCESS -> holder.ivIcon.setImageResource(R.drawable.ic_success)
            LogType.ERROR -> holder.ivIcon.setImageResource(R.drawable.ic_error)
            LogType.WARNING -> holder.ivIcon.setImageResource(R.drawable.ic_info)
            else -> holder.ivIcon.setImageResource(R.drawable.ic_info)
        }
    }

    override fun getItemCount(): Int = logs.size

    fun updateLogs(newLogs: List<LogEntry>) {
        // This would need DiffUtil for proper updates, but for simplicity:
        // notifyDataSetChanged() would be called from Activity
    }
}