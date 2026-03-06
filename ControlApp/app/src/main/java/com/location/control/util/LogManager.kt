package com.location.control.util

import android.text.TextUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * 应用日志管理器 - 用于在APP中显示日志
 */
object LogManager {

    private const val MAX_LOG_ENTRIES = 500

    data class LogEntry(
        val timestamp: Long,
        val level: Level,
        val tag: String,
        val message: String,
        val throwable: Throwable? = null
    )

    enum class Level(val priority: Int, val displayName: String) {
        VERBOSE(1, "V"),
        DEBUG(2, "D"),
        INFO(3, "I"),
        WARN(4, "W"),
        ERROR(5, "E")
    }

    private val logs = ConcurrentLinkedQueue<LogEntry>()
    private val dateFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())

    // 日志监听器
    var onLogAdded: ((LogEntry) -> Unit)? = null

    /**
     * 添加日志
     */
    private fun addLog(level: Level, tag: String, message: String, throwable: Throwable? = null) {
        val entry = LogEntry(
            timestamp = System.currentTimeMillis(),
            level = level,
            tag = tag,
            message = message,
            throwable = throwable
        )

        logs.add(entry)

        // 限制日志数量
        while (logs.size > MAX_LOG_ENTRIES) {
            logs.poll()
        }

        // 触发监听器
        onLogAdded?.invoke(entry)
    }

    /**
     * 添加 VERBOSE 日志
     */
    fun v(tag: String, message: String) {
        addLog(Level.VERBOSE, tag, message)
        android.util.Log.v(tag, message)
    }

    /**
     * 添加 DEBUG 日志
     */
    fun d(tag: String, message: String) {
        addLog(Level.DEBUG, tag, message)
        android.util.Log.d(tag, message)
    }

    /**
     * 添加 INFO 日志
     */
    fun i(tag: String, message: String) {
        addLog(Level.INFO, tag, message)
        android.util.Log.i(tag, message)
    }

    /**
     * 添加 WARN 日志
     */
    fun w(tag: String, message: String, throwable: Throwable? = null) {
        addLog(Level.WARN, tag, message, throwable)
        android.util.Log.w(tag, message, throwable)
    }

    /**
     * 添加 ERROR 日志
     */
    fun e(tag: String, message: String, throwable: Throwable? = null) {
        addLog(Level.ERROR, tag, message, throwable)
        android.util.Log.e(tag, message, throwable)
    }

    /**
     * 获取所有日志
     */
    fun getAllLogs(): List<LogEntry> = logs.toList()

    /**
     * 获取指定级别的日志
     */
    fun getLogsByLevel(level: Level): List<LogEntry> {
        return logs.filter { it.level == level }
    }

    /**
     * 搜索日志
     */
    fun searchLogs(query: String): List<LogEntry> {
        val lowercaseQuery = query.lowercase()
        return logs.filter {
            it.tag.lowercase().contains(lowercaseQuery) ||
            it.message.lowercase().contains(lowercaseQuery) ||
            (it.throwable != null && it.throwable.toString().lowercase().contains(lowercaseQuery))
        }
    }

    /**
     * 清空日志
     */
    fun clearLogs() {
        logs.clear()
        android.util.Log.i("LogManager", "Logs cleared")
    }

    /**
     * 格式化日志为文本
     */
    fun formatLogs(logs: List<LogEntry>): String {
        return buildString {
            logs.forEach { entry ->
                append(formatLogEntry(entry))
                append("\n")
            }
        }
    }

    /**
     * 格式化单个日志条目
     */
    fun formatLogEntry(entry: LogEntry): String {
        val timeStr = dateFormat.format(Date(entry.timestamp))
        val levelStr = entry.level.displayName
        val throwableStr = if (entry.throwable != null) {
            "\n${android.util.Log.getStackTraceString(entry.throwable)}"
        } else {
            ""
        }
        return "$timeStr [$levelStr] ${entry.tag}: ${entry.message}$throwableStr"
    }

    /**
     * 导出日志为文本
     */
    fun exportLogs(): String {
        return formatLogs(getAllLogs())
    }

    /**
     * 获取日志统计信息
     */
    fun getLogStats(): Map<String, Int> {
        return mutableMapOf<String, Int>().apply {
            put("total", logs.size)
            put("error", logs.count { it.level == Level.ERROR })
            put("warn", logs.count { it.level == Level.WARN })
            put("info", logs.count { it.level == Level.INFO })
            put("debug", logs.count { it.level == Level.DEBUG })
            put("verbose", logs.count { it.level == Level.VERBOSE })
        }
    }
}
