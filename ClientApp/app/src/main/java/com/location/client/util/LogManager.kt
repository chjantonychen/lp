package com.location.client.util

import android.util.Log

/**
 * 日志管理器 - 提供 APP 内部可查看的日志记录功能
 * 所有日志都会同时输出到 Logcat 和保存到内存中供 UI 显示
 */
object LogManager {

    private const val TAG = "LogManager"

    // 日志实体
    data class LogEntry(
        val timestamp: Long,
        val level: LogLevel,
        val tag: String,
        val message: String,
        val throwable: Throwable? = null
    )

    // 日志级别
    enum class LogLevel(val priority: Int, val displayName: String) {
        VERBOSE(Log.VERBOSE, "V"),
        DEBUG(Log.DEBUG, "D"),
        INFO(Log.INFO, "I"),
        WARN(Log.WARN, "W"),
        ERROR(Log.ERROR, "E")
    }

    // 内存日志存储，最多保存 500 条
    private val logs = mutableListOf<LogEntry>()
    private const val MAX_LOGS = 500

    // 日志监听器，当新日志添加时通知
    private val listeners = mutableListOf<() -> Unit>()

    /**
     * 添加日志监听器
     */
    fun addListener(listener: () -> Unit) {
        listeners.add(listener)
    }

    /**
     * 移除日志监听器
     */
    fun removeListener(listener: () -> Unit) {
        listeners.remove(listener)
    }

    /**
     * 通知所有监听器
     */
    private fun notifyListeners() {
        listeners.forEach { it() }
    }

    /**
     * 添加日志记录
     */
    private fun addLog(level: LogLevel, tag: String, message: String, throwable: Throwable? = null) {
        val entry = LogEntry(
            timestamp = System.currentTimeMillis(),
            level = level,
            tag = tag,
            message = message,
            throwable = throwable
        )

        synchronized(logs) {
            logs.add(entry)
            // 超过最大数量时删除最旧的
            if (logs.size > MAX_LOGS) {
                logs.removeAt(0)
            }
        }

        // 输出到 Logcat
        if (throwable != null) {
            Log.println(level.priority, tag, "$message\n${Log.getStackTraceString(throwable)}")
        } else {
            Log.println(level.priority, tag, message)
        }

        // 通知监听器
        notifyListeners()
    }

    /**
     * 获取所有日志
     */
    fun getAllLogs(): List<LogEntry> {
        synchronized(logs) {
            return logs.toList()
        }
    }

    /**
     * 清空所有日志
     */
    fun clearLogs() {
        synchronized(logs) {
            logs.clear()
        }
        notifyListeners()
        android.util.Log.i(TAG, "Logs cleared")
    }

    /**
     * 导出日志为字符串
     */
    fun exportLogs(): String {
        synchronized(logs) {
            return buildString {
                appendLine("=== Exported Logs at ${java.time.Instant.now().toString()} ===")
                logs.forEach { entry ->
                    appendLine("[${entry.level.displayName}] ${entry.tag}: ${entry.message}")
                    if (entry.throwable != null) {
                        appendLine(Log.getStackTraceString(entry.throwable))
                    }
                }
                appendLine("=== End of Export ===")
            }
        }
    }

    // ========== 供开发人员使用的便捷方法 ==========

    fun v(tag: String, message: String) {
        addLog(LogLevel.VERBOSE, tag, message)
    }

    fun d(tag: String, message: String) {
        addLog(LogLevel.DEBUG, tag, message)
    }

    fun i(tag: String, message: String) {
        addLog(LogLevel.INFO, tag, message)
    }

    fun w(tag: String, message: String) {
        addLog(LogLevel.WARN, tag, message)
    }

    fun w(tag: String, message: String, throwable: Throwable) {
        addLog(LogLevel.WARN, tag, message, throwable)
    }

    fun e(tag: String, message: String) {
        addLog(LogLevel.ERROR, tag, message)
    }

    fun e(tag: String, message: String, throwable: Throwable) {
        addLog(LogLevel.ERROR, tag, message, throwable)
    }

    /**
     * 获取日志总数
     */
    fun getLogCount(): Int {
        synchronized(logs) {
            return logs.size
        }
    }

    /**
     * 按级别过滤日志
     */
    fun getLogsByLevel(level: LogLevel?): List<LogEntry> {
        synchronized(logs) {
            return if (level == null) {
                logs.toList()
            } else {
                logs.filter { it.level == level }
            }
        }
    }

    /**
     * 按关键字搜索日志
     */
    fun searchLogs(keyword: String): List<LogEntry> {
        synchronized(logs) {
            return logs.filter { it.other.contains(keyword, ignoreCase = true) }
        }
    }

    private val LogEntry.other: String
        get() = "$tag$message${throwable?.let { Log.getStackTraceString(it) } ?: ""}"

    /**
     * 格式化单条日志为可读字符串
     */
    fun formatLogEntry(entry: LogEntry): String {
        val time = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", java.util.Locale.getDefault())
            .format(java.util.Date(entry.timestamp))

        return buildString {
            appendLine("时间: $time")
            appendLine("级别: ${entry.level.displayName} (${entry.level.name})")
            appendLine("标签: ${entry.tag}")
            appendLine("消息: ${entry.message}")
            if (entry.throwable != null) {
                appendLine("异常:")
                appendLine(Log.getStackTraceString(entry.throwable))
            }
        }
    }

    /**
     * 获取日志统计信息
     */
    fun getLogStats(): Map<String, Int> {
        synchronized(logs) {
            return mapOf(
                "total" to logs.size,
                "error" to logs.count { it.level == LogLevel.ERROR },
                "warn" to logs.count { it.level == LogLevel.WARN },
                "info" to logs.count { it.level == LogLevel.INFO },
                "debug" to logs.count { it.level == LogLevel.DEBUG },
                "verbose" to logs.count { it.level == LogLevel.VERBOSE }
            )
        }
    }
}
