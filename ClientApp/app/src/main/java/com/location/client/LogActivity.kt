package com.location.client

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.location.client.util.LogManager
import com.location.client.util.LogManager.LogLevel
import com.google.android.material.floatingactionbutton.FloatingActionButton

/**
 * 日志查看Activity
 */
class LogActivity : AppCompatActivity() {

    private var logListener: (() -> Unit)? = null

    private lateinit var rvLogs: RecyclerView
    private lateinit var fabClear: FloatingActionButton
    private lateinit var fabFilter: FloatingActionButton
    private lateinit var logAdapter: LogAdapter

    private var currentFilter: LogLevel? = null
    private var currentSearchQuery: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        logListener = { refreshLogs() }
        LogManager.addListener(logListener!!)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_log)

        rvLogs = findViewById(R.id.rvLogs)
        fabClear = findViewById(R.id.fabClear)
        fabFilter = findViewById(R.id.fabFilter)

        initRecyclerView()
        setupListeners()
    }

    private fun initRecyclerView() {
        logAdapter = LogAdapter(
            logs = getFilteredLogs(),
            onLongClick = { log ->
                showLogDetailDialog(log)
            }
        )

        rvLogs.layoutManager = LinearLayoutManager(this).apply {
            stackFromEnd = true
            reverseLayout = false
        }
        rvLogs.adapter = logAdapter
        scrollToBottom()
    }

    private fun setupListeners() {
        fabClear.setOnClickListener {
            showClearConfirmDialog()
        }

        fabFilter.setOnClickListener {
            showFilterDialog()
        }
    }

    private fun getFilteredLogs(): List<LogManager.LogEntry> {
        var logs = when (currentFilter) {
            LogLevel.ERROR -> LogManager.getLogsByLevel(LogLevel.ERROR)
            LogLevel.WARN -> LogManager.getLogsByLevel(LogLevel.WARN)
            LogLevel.INFO -> LogManager.getLogsByLevel(LogLevel.INFO)
            LogLevel.DEBUG -> LogManager.getLogsByLevel(LogLevel.DEBUG)
            LogLevel.VERBOSE -> LogManager.getLogsByLevel(LogLevel.VERBOSE)
            null -> LogManager.getAllLogs()
        }

        currentSearchQuery?.let { query ->
            if (query.isNotBlank()) {
                logs = LogManager.searchLogs(query)
            }
        }

        return logs
    }

    private fun refreshLogs() {
        logAdapter.updateLogs(getFilteredLogs())
        scrollToBottom()
    }

    private fun scrollToBottom() {
        rvLogs.post {
            rvLogs.scrollToPosition(logAdapter.itemCount - 1)
        }
    }

    private fun showClearConfirmDialog() {
        AlertDialog.Builder(this)
            .setTitle("清空日志")
            .setMessage("确定要清空所有日志吗？")
            .setPositiveButton("确定") { _, _ ->
                LogManager.clearLogs()
                refreshLogs()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showFilterDialog() {
        val levels = arrayOf("全部", "错误", "警告", "信息", "调试", "详细")
        val currentIndex = when (currentFilter) {
            null -> 0
            LogLevel.ERROR -> 1
            LogLevel.WARN -> 2
            LogLevel.INFO -> 3
            LogLevel.DEBUG -> 4
            LogLevel.VERBOSE -> 5
        }

        AlertDialog.Builder(this)
            .setTitle("筛选日志级别")
            .setSingleChoiceItems(levels, currentIndex) { dialog, which ->
                currentFilter = when (which) {
                    0 -> null
                    1 -> LogLevel.ERROR
                    2 -> LogLevel.WARN
                    3 -> LogLevel.INFO
                    4 -> LogLevel.DEBUG
                    5 -> LogLevel.VERBOSE
                    else -> null
                }
                refreshLogs()
                dialog.dismiss()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showLogDetailDialog(log: LogManager.LogEntry) {
        val message = LogManager.formatLogEntry(log)

        AlertDialog.Builder(this)
            .setTitle("日志详情")
            .setMessage(message)
            .setPositiveButton("确定", null)
            .setNeutralButton("复制") { _, _ ->
                copyToClipboard(message)
            }
            .show()
    }

    private fun copyToClipboard(text: String) {
        val clipboard = getSystemService(android.content.ClipboardManager::class.java)
        val clip = android.content.ClipData.newPlainText("log", text)
        clipboard.setPrimaryClip(clip)
        android.widget.Toast.makeText(this, "已复制", android.widget.Toast.LENGTH_SHORT).show()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.log_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_search -> {
                showSearchDialog()
                true
            }
            R.id.action_export -> {
                exportLogs()
                true
            }
            R.id.action_stats -> {
                showStatsDialog()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showSearchDialog() {
        val input = android.widget.EditText(this)
        input.hint = "搜索日志"
        currentSearchQuery?.let { input.setText(it) }

        AlertDialog.Builder(this)
            .setTitle("搜索日志")
            .setView(input)
            .setPositiveButton("搜索") { _, _ ->
                currentSearchQuery = input.text.toString().trim()
                refreshLogs()
            }
            .setNegativeButton("取消", null)
            .setNeutralButton("清除") { _, _ ->
                currentSearchQuery = null
                refreshLogs()
            }
            .show()
    }

    private fun exportLogs() {
        val logsText = LogManager.exportLogs()
        val stats = LogManager.getLogStats()

        val message = """
            总日志数: ${stats["total"]}
            错误: ${stats["error"]}
            警告: ${stats["warn"]}
            信息: ${stats["info"]}
            调试: ${stats["debug"]}

            是否导出完整日志到剪贴板？
        """.trimIndent()

        AlertDialog.Builder(this)
            .setTitle("导出日志")
            .setMessage(message)
            .setPositiveButton("导出") { _, _ ->
                copyToClipboard(logsText)
                android.widget.Toast.makeText(this, "日志已复制到剪贴板", android.widget.Toast.LENGTH_LONG).show()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showStatsDialog() {
        val stats = LogManager.getLogStats()

        val message = """
            总日志数: ${stats["total"]}

            按级别分类:
            错误 (E): ${stats["error"]}
            警告 (W): ${stats["warn"]}
            信息 (I): ${stats["info"]}
            调试 (D): ${stats["debug"]}
            详细 (V): ${stats["verbose"]}
        """.trimIndent()

        AlertDialog.Builder(this)
            .setTitle("日志统计")
            .setMessage(message)
            .setPositiveButton("确定", null)
            .show()
    }

    override fun onDestroy() {
        super.onDestroy()
        logListener?.let { LogManager.removeListener(it) }
    }
}
