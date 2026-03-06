package com.location.client

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.LinearLayoutManager
import com.location.client.LogAdapter
import android.os.Build
import android.content.Intent
import android.provider.Settings
import android.net.Uri
import com.google.android.material.textfield.TextInputEditText
import com.location.client.service.MqttService
import com.location.client.util.LocationHelper
import com.location.client.util.PreferencesManager
import com.location.client.util.LogManager

class MainActivity : AppCompatActivity() {
    private lateinit var rvLogs: RecyclerView
    private lateinit var logAdapter: LogAdapter
    private var logListener: (() -> Unit)? = null

    private val TAG = "MainActivity"

    private lateinit var prefsManager: PreferencesManager
    private lateinit var locationHelper: LocationHelper
    private lateinit var mqttManager: MqttManager

    private lateinit var etMqttServer: EditText
    private lateinit var etDeviceId: EditText
    private lateinit var etInterval: EditText
    private lateinit var tvStatus: TextView
    private lateinit var tvLocationInfo: TextView
    private lateinit var btnConnect: Button
    private lateinit var btnDisconnect: Button
    private lateinit var btnSendLocation: Button
    private lateinit var btnSaveSettings: Button

    private val locationPermissionLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineLocationGranted = permissions[android.Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseLocationGranted = permissions[android.Manifest.permission.ACCESS_COARSE_LOCATION] ?: false

        if (fineLocationGranted || coarseLocationGranted) {
            LogManager.d(TAG, "Location permission granted")
        } else {
            Toast.makeText(this, R.string.location_permission_required, Toast.LENGTH_SHORT).show()
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        LogManager.d(TAG, "Notification permission: $granted")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LogManager.d(TAG, "MainActivity onCreate started")
        setContentView(R.layout.activity_main)

        try {
            prefsManager = PreferencesManager.getInstance(this)
            locationHelper = LocationHelper.getInstance(this)
            mqttManager = MqttManager.getInstance(this)
            LogManager.d(TAG, "Managers initialized successfully")

initViews()
            logListener = { runOnUiThread { refreshLogs() } }
            LogManager.addListener(logListener!!)
            loadSettings()
            requestPermissions()
            setupListeners()

            // 设置MQTT回调
            mqttManager.onConnectionStatusChanged = { connected ->
                runOnUiThread {
                    updateConnectionStatus(connected)
                }
            }

            LogManager.i(TAG, "MainActivity onCreate completed")
        } catch (e: Exception) {
            LogManager.e(TAG, "Error in MainActivity onCreate", e)
            Toast.makeText(this, "初始化失败: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun initViews() {
        try {
            etMqttServer = findViewById(R.id.etMqttServer)
            etDeviceId = findViewById(R.id.etDeviceId)
            etInterval = findViewById(R.id.etInterval)
            tvStatus = findViewById(R.id.tvStatus)
            tvLocationInfo = findViewById(R.id.tvLocationInfo)
            btnConnect = findViewById(R.id.btnConnect)
            btnDisconnect = findViewById(R.id.btnDisconnect)
            btnSendLocation = findViewById(R.id.btnSendLocation)
            btnSaveSettings = findViewById(R.id.btnSaveSettings)
            // 初始化日志列表
            rvLogs = findViewById(R.id.rvLogs)
            logAdapter = LogAdapter(
                logs = LogManager.getAllLogs(),
                onLongClick = { log ->
                    // 长按显示日志详情对话框
                    val message = LogManager.formatLogEntry(log)
                    android.app.AlertDialog.Builder(this)
                        .setTitle("日志详情")
                        .setMessage(message)
                        .setPositiveButton("确定", null)
                        .show()
                }
            )
            rvLogs.layoutManager = LinearLayoutManager(this)
            rvLogs.adapter = logAdapter
            LogManager.d(TAG, "Views initialized successfully")
        } catch (e: Exception) {
            LogManager.e(TAG, "Error initializing views", e)
            throw e
        }
    }

    private fun refreshLogs() {
        // 更新日志列表显示
        logAdapter.updateLogs(LogManager.getAllLogs())
        // 自动滚动到底部
        rvLogs.post { rvLogs.scrollToPosition(logAdapter.itemCount - 1) }
    }

    private fun loadSettings() {
        etMqttServer.setText(prefsManager.mqttServer)
        etDeviceId.setText(prefsManager.deviceId)
        etInterval.setText(prefsManager.reportInterval.toString())
    }

    private fun requestPermissions() {
        // 请求位置权限
        val locationPermissions = arrayOf(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        )

        val needsLocationPermission = locationPermissions.any {
            androidx.core.content.ContextCompat.checkSelfPermission(this, it) != android.content.pm.PackageManager.PERMISSION_GRANTED
        }

        if (needsLocationPermission) {
            locationPermissionLauncher.launch(locationPermissions)
        }

        // 请求通知权限（Android 13+）
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // 请求精确闹钟权限（Android 12+）
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmMgr = getSystemService(android.app.AlarmManager::class.java)
            if (!alarmMgr.canScheduleExactAlarms()) {
                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            }
        }
    }

    private fun setupListeners() {
        btnSaveSettings.setOnClickListener {
            saveSettings()
        }

        btnConnect.setOnClickListener {
            connectMqtt()
        }

        btnDisconnect.setOnClickListener {
            disconnectMqtt()
        }

        btnSendLocation.setOnClickListener {
            sendLocation()
        }

        // ---- Debug Buttons ----
        findViewById<Button>(R.id.btnDebugService).setOnClickListener {
            // Start foreground service to test persistence
            MqttService.startService(this)
            LogManager.i(TAG, "Debug: Started MqttService via button")
            Toast.makeText(this, "MqttService started (check log)", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnDebugAlarm).setOnClickListener {
            // Directly invoke exact alarm permission request logic
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val alarmMgr = getSystemService(android.app.AlarmManager::class.java)
                if (!alarmMgr.canScheduleExactAlarms()) {
                    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                        data = Uri.parse("package:$packageName")
                    }
                    startActivity(intent)
                    LogManager.i(TAG, "Debug: Launched exact alarm permission screen")
                } else {
                    Toast.makeText(this, "Exact alarm permission already granted", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(this, "Exact alarm not required on this Android version", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.btnDebugStatus).setOnClickListener {
            // Simulate receiving an online status message via the generic onMessageArrived callback
            val topic = "devices/${prefsManager.deviceId}/status"
            val payload = "{\"type\":\"status\",\"clientId\":\"${prefsManager.deviceId}\",\"timestamp\":${System.currentTimeMillis()},\"status\":\"online\",\"battery\":100}"
            mqttManager.onMessageArrived?.invoke(topic, payload)
            LogManager.i(TAG, "Debug: Simulated status message via onMessageArrived")
            Toast.makeText(this, "Simulated status sent", Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveSettings() {
        try {
            val server = etMqttServer.text.toString().trim()
            val deviceId = etDeviceId.text.toString().trim()
            val intervalStr = etInterval.text.toString().trim()
            val interval = intervalStr.toIntOrNull()

            if (interval == null || interval < 10) {
                LogManager.w(TAG, "Invalid interval: $intervalStr, using default 60s")
                etInterval.error = "间隔不能小于10秒"
            }

            prefsManager.mqttServer = server
            prefsManager.deviceId = deviceId
            prefsManager.reportInterval = interval ?: 60

            LogManager.i(TAG, "Settings saved - Server: $server, DeviceId: $deviceId, Interval: ${prefsManager.reportInterval}s")
            Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            LogManager.e(TAG, "Error saving settings", e)
            Toast.makeText(this, "保存设置失败: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun connectMqtt() {
        try {
            val serverUri = etMqttServer.text.toString().trim()
            val deviceId = etDeviceId.text.toString().trim()

            if (deviceId.isEmpty()) {
                LogManager.w(TAG, "Device ID is empty")
                etDeviceId.error = "Required"
                return
            }

            if (serverUri.isEmpty()) {
                LogManager.w(TAG, "Server URI is empty, using default")
            }

            LogManager.i(TAG, "Connecting to MQTT - Server: $serverUri, DeviceId: $deviceId")

            // 保存设置
            saveSettings()

            // 配置MQTT
            mqttManager.configure(
                serverUri = serverUri,
                deviceId = deviceId,
                username = prefsManager.username,
                password = prefsManager.password
            )
            LogManager.d(TAG, "MQTT configured, starting service")

            // 启动后台服务
            MqttService.startService(this)
            LogManager.d(TAG, "MQTT service started")

            tvStatus.text = getString(R.string.status, getString(R.string.mqtt_connecting))
            btnConnect.isEnabled = false
        } catch (e: Exception) {
            LogManager.e(TAG, "Error connecting MQTT", e)
            Toast.makeText(this, "连接失败: ${e.message}", Toast.LENGTH_SHORT).show()
            btnConnect.isEnabled = true
        }
    }

    private fun disconnectMqtt() {
        try {
            LogManager.i(TAG, "Disconnecting MQTT")
            MqttService.stopService(this)
            mqttManager.disconnect()
            LogManager.d(TAG, "MQTT disconnected")
        } catch (e: Exception) {
            LogManager.e(TAG, "Error disconnecting MQTT", e)
        }
    }

    private fun sendLocation() {
        if (!locationHelper.hasLocationPermission()) {
            LogManager.w(TAG, "No location permission, cannot send location")
            Toast.makeText(this, R.string.location_permission_required, Toast.LENGTH_SHORT).show()
            return
        }

        if (!mqttManager.isConnected()) {
            LogManager.w(TAG, "MQTT not connected, cannot send location")
            Toast.makeText(this, R.string.mqtt_disconnected, Toast.LENGTH_SHORT).show()
            return
        }

        LogManager.d(TAG, "Getting location to send...")
        locationHelper.getCurrentLocation { location ->
            if (location != null) {
                try {
                    val locationMsg = com.location.client.model.LocationMessage(
                        clientId = prefsManager.deviceId,
                        timestamp = System.currentTimeMillis(),
                        latitude = location.latitude,
                        longitude = location.longitude,
                        accuracy = location.accuracy,
                        battery = 100
                    )
                    mqttManager.publishLocation(locationMsg)
                    LogManager.i(TAG, "Location sent manually: lat=${location.latitude}, lng=${location.longitude}, " +
                            "accuracy=${location.accuracy}m")

                    runOnUiThread {
                        tvLocationInfo.text = "Lat: ${location.latitude}, Lng: ${location.longitude}, Accuracy: ${location.accuracy}m"
                        Toast.makeText(this, R.string.location_sent, Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    LogManager.e(TAG, "Error sending location", e)
                    runOnUiThread {
                        Toast.makeText(this, "发送位置失败: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            } else {
                LogManager.w(TAG, "Failed to get location for manual send")
                runOnUiThread {
                    Toast.makeText(this, R.string.location_error, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun updateConnectionStatus(connected: Boolean) {
        LogManager.d(TAG, "Updating connection status UI: connected=$connected")
        if (connected) {
            tvStatus.text = getString(R.string.status, getString(R.string.mqtt_connected))
            btnConnect.isEnabled = false
            btnDisconnect.isEnabled = true
            btnSendLocation.isEnabled = true
        } else {
            tvStatus.text = getString(R.string.status, getString(R.string.mqtt_disconnected))
            btnConnect.isEnabled = true
            btnDisconnect.isEnabled = false
            btnSendLocation.isEnabled = false
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        LogManager.d(TAG, "Menu item selected: ${item.itemId}")
        return when (item.itemId) {
            R.id.action_logs -> {
                LogManager.d(TAG, "Opening LogActivity")
                startActivity(Intent(this, LogActivity::class.java))
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        LogManager.d(TAG, "MainActivity onDestroy")
        // 不在这里断开连接，让服务继续在后台运行
    }
}
