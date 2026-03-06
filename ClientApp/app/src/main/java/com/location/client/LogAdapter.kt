package com.location.client

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.location.client.util.LogManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LogAdapter(
    private var logs: List<LogManager.LogEntry>,
    private val onLongClick: (LogManager.LogEntry) -> Unit
) : RecyclerView.Adapter<LogAdapter.LogViewHolder>() {

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    class LogViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvTime: TextView = view.findViewById(R.id.tvTime)
        val tvLevel: TextView = view.findViewById(R.id.tvLevel)
        val tvTag: TextView = view.findViewById(R.id.tvTag)
        val tvMessage: TextView = view.findViewById(R.id.tvMessage)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LogViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_log, parent, false)
        return LogViewHolder(view)
    }

    override fun onBindViewHolder(holder: LogViewHolder, position: Int) {
        val log = logs[position]

        holder.tvTime.text = timeFormat.format(Date(log.timestamp))
        holder.tvLevel.text = log.level.displayName
        holder.tvTag.text = log.tag
        holder.tvMessage.text = log.message

        // 根据日志级别设置颜色
        when (log.level) {
            LogManager.LogLevel.ERROR -> {
                holder.tvLevel.setTextColor(Color.parseColor("#FF5252"))
                holder.tvMessage.setTextColor(Color.parseColor("#FF8A80"))
            }
            LogManager.LogLevel.WARN -> {
                holder.tvLevel.setTextColor(Color.parseColor("#FF9800"))
                holder.tvMessage.setTextColor(Color.parseColor("#FFB74D"))
            }
            LogManager.LogLevel.INFO -> {
                holder.tvLevel.setTextColor(Color.parseColor("#2196F3"))
            }
            LogManager.LogLevel.DEBUG -> {
                holder.tvLevel.setTextColor(Color.parseColor("#4CAF50"))
            }
            LogManager.LogLevel.VERBOSE -> {
                holder.tvLevel.setTextColor(Color.parseColor("#9E9E9E"))
            }
        }

        holder.itemView.setOnLongClickListener {
            onLongClick(log)
            true
        }
    }

    override fun getItemCount(): Int = logs.size

    fun updateLogs(newLogs: List<LogManager.LogEntry>) {
        logs = newLogs
        notifyDataSetChanged()
    }
}
