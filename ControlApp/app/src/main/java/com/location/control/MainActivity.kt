package com.location.control

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.textfield.TextInputEditText
import com.location.control.model.DeviceInfo
import com.location.control.model.LocationMessage
import com.location.control.model.StatusMessage
import com.location.control.util.PreferencesManager
import com.location.control.util.LogManager

class MainActivity : AppCompatActivity() {

    private val TAG = "MainActivity"

    private lateinit var tvStatus: TextView
    private lateinit var tvDeviceCount: TextView
    private lateinit var btnAddDevice: Button
    private lateinit var btnRefresh: Button
    private lateinit var rvDevices: RecyclerView

    private lateinit var mqttManager: MqttManager
    private lateinit var prefsManager: PreferencesManager

    private val deviceList = mutableListOf<DeviceInfo>()
    private lateinit var deviceAdapter: DeviceAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        LogManager.i(TAG, "MainActivity onCreate start")
        // 自动在页面创建时尝试连接 MQTT 服务器
        // (实际连接逻辑在 connectMqtt() 中实现)

        // 自动在页面创建时尝试连接 MQTT 服务器
        // (实际连接逻辑在 connectMqtt() 中实现)

        super.onCreate(savedInstanceState)
        LogManager.d(TAG, "MainActivity onCreate started")
        setContentView(R.layout.activity_main_no_map)

        try {
            prefsManager = PreferencesManager.getInstance(this)
            mqttManager = MqttManager.getInstance(this)
            LogManager.d(TAG, "Managers initialized successfully")

            // 如果未登录，先跳转登录页面
            if (!prefsManager.isLoggedIn) {
                LogManager.i(TAG, "User not logged in, redirecting to LoginActivity")
                goToLogin()
                return
            }

            initViews()
            loadDevices()
            setupListeners()
            setupMqttCallbacks()

            // 注册内部连接监听，仅在真正成功连接后进行订阅
            mqttManager.internalConnectionListener = { connected ->
                if (connected) {
                    LogManager.i(TAG, "Internal listener: MQTT connected → subscribing topics")
                    mqttManager.subscribeToAllDevices()
                }
            }

            connectMqtt()
            LogManager.i(TAG, "MainActivity onCreate completed")
        } catch (e: Exception) {
            LogManager.e(TAG, "Error in MainActivity onCreate", e)
            Toast.makeText(this, "初始化失败: ${e.message}", Toast.LENGTH_LONG).show()
        }
}
    
    // 自动在页面恢复时尝试重新连接 MQTT（若未连接）
    override fun onResume() {
        super.onResume()
        if (!mqttManager.isConnectedNow() && !mqttManager.isConnectingNow()) {
            LogManager.i(TAG, "onResume: MQTT not connected, attempting reconnect")
            connectMqtt()
        } else if (mqttManager.isConnectedNow()) {
            LogManager.i(TAG, "onResume: MQTT already connected")
        } else {
            LogManager.i(TAG, "onResume: MQTT connection is in progress")
        }
    }
    
    private fun loadDevices() {
        try {
            val savedDevices = prefsManager.devices
            LogManager.d(TAG, "Loading ${savedDevices.size} saved devices")
            savedDevices.forEach { deviceId ->
                val device = DeviceInfo(deviceId = deviceId, isOnline = false)
                deviceList.add(device)
            }
            LogManager.i(TAG, "Loaded ${deviceList.size} devices")
        } catch (e: Exception) {
            LogManager.e(TAG, "Error loading devices", e)
        }
    }

    private fun initViews() {
        try {
            tvStatus = findViewById(R.id.tvStatus)
            tvDeviceCount = findViewById(R.id.tvDeviceCount)
            btnAddDevice = findViewById(R.id.btnAddDevice)
            btnRefresh = findViewById(R.id.btnRefresh)
            rvDevices = findViewById(R.id.rvDevices)

            LogManager.d(TAG, "Views initialized successfully")

            deviceAdapter = DeviceAdapter(deviceList,
                onItemClick = { device ->
                    Toast.makeText(this, "Device: ${device.deviceId}\nLat: ${device.latitude}, Lng: ${device.longitude}", Toast.LENGTH_SHORT).show()
                },
                onItemLongClick = { device ->
                    showDeleteDeviceDialog(device)
                }
            )

            rvDevices.layoutManager = LinearLayoutManager(this)
            rvDevices.adapter = deviceAdapter
        } catch (e: Exception) {
            LogManager.e(TAG, "Error initializing views", e)
            throw e
        }
    }

    private fun setupListeners() {
        btnAddDevice.setOnClickListener {
            showAddDeviceDialog()
        }

        btnRefresh.setOnClickListener {
            refreshAllDevices()
        }

        // Debug: show MQTT connection status
        findViewById<Button>(R.id.btnDebugConnect).setOnClickListener {
            val connected = mqttManager.isConnectedNow()
            val msg = if (connected) "已连接到 MQTT 服务器" else "未连接"
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            LogManager.i(TAG, "Debug: MQTT connection status = $connected")
        }

        // 强制重新连接按钮
        findViewById<Button>(R.id.btnForceConnect).setOnClickListener {
            LogManager.i(TAG, "Debug: Force reconnect clicked")
            connectMqtt()
        }
    }

    private fun setupMqttCallbacks() {
        mqttManager.onConnectionStatusChanged = { connected ->
            LogManager.d(TAG, "MQTT connection status changed: $connected")
            runOnUiThread {
                if (connected) {
                    tvStatus.text = getString(R.string.status, getString(R.string.mqtt_connected))
                } else {
                    tvStatus.text = getString(R.string.status, getString(R.string.mqtt_disconnected))
                }
            }
        }

        mqttManager.onLocationReceived = { locationMsg ->
            runOnUiThread {
                handleLocationMessage(locationMsg)
            }
        }

        mqttManager.onStatusReceived = { statusMsg ->
            runOnUiThread {
                handleStatusMessage(statusMsg)
            }
        }
    }

    private fun connectMqtt() {
        try {
            // Show immediate feedback that we are attempting to connect
            Toast.makeText(this, "尝试连接 MQTT...", Toast.LENGTH_SHORT).show()
            LogManager.i(TAG, "Connecting to MQTT: ${prefsManager.mqttServer}, user=${prefsManager.username}, pwd=${prefsManager.password.take(2)}**")
            mqttManager.configure(
                serverUri = prefsManager.mqttServer,
                username = prefsManager.username,
                password = prefsManager.password
            )
            mqttManager.connect()

            tvStatus.text = getString(R.string.status, "Connecting...")
        } catch (e: Exception) {
            LogManager.e(TAG, "Error connecting MQTT", e)
            Toast.makeText(this, "连接失败: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleLocationMessage(msg: LocationMessage) {
        LogManager.d(TAG, "Location received: ${msg.clientId}, lat=${msg.latitude}, lng=${msg.longitude}")

        try {
            var device = deviceList.find { it.deviceId == msg.clientId }
            if (device == null) {
                device = DeviceInfo(deviceId = msg.clientId)
                deviceList.add(device)
                prefsManager.addDevice(msg.clientId)
                LogManager.d(TAG, "New device added: ${msg.clientId}")
            }

            device.latitude = msg.latitude
            device.longitude = msg.longitude
            device.accuracy = msg.accuracy
            device.battery = msg.battery
            device.lastUpdate = msg.timestamp
            device.isOnline = true

            deviceAdapter.notifyDataSetChanged()
            tvDeviceCount.text = "${deviceList.size} 台设备"
        } catch (e: Exception) {
            LogManager.e(TAG, "Error handling location message: ${msg.clientId}", e)
        }
    }

    private fun handleStatusMessage(msg: StatusMessage) {
        LogManager.d(TAG, "Status received: ${msg.clientId}, status=${msg.status}")

        try {
            val device = deviceList.find { it.deviceId == msg.clientId }
            device?.let {
                it.isOnline = (msg.status == "online")
                it.battery = msg.battery
                it.lastUpdate = msg.timestamp
                deviceAdapter.notifyDataSetChanged()
            } ?: LogManager.w(TAG, "Device not found for status message: ${msg.clientId}")
        } catch (e: Exception) {
            LogManager.e(TAG, "Error handling status message: ${msg.clientId}", e)
        }
    }

    private fun showAddDeviceDialog() {
        val input = TextInputEditText(this)
        input.hint = getString(R.string.device_id)

        AlertDialog.Builder(this)
            .setTitle(R.string.add_device)
            .setView(input)
            .setPositiveButton(R.string.add_device) { _, _ ->
                val deviceId = input.text.toString().trim()
                if (deviceId.isNotEmpty()) {
                    if (!prefsManager.hasDevice(deviceId)) {
                        prefsManager.addDevice(deviceId)
                        val device = DeviceInfo(deviceId = deviceId, isOnline = false)
                        deviceList.add(device)
                        deviceAdapter.notifyDataSetChanged()
                        tvDeviceCount.text = "${deviceList.size} 台设备"
                        LogManager.i(TAG, "Device added: $deviceId")
                        mqttManager.sendCommand(deviceId, "get_location")
                    } else {
                        LogManager.w(TAG, "Device already exists: $deviceId")
                        Toast.makeText(this, "设备已存在", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    LogManager.w(TAG, "Empty device ID")
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun refreshAllDevices() {
        LogManager.d(TAG, "Refreshing all devices (${deviceList.size})")
        deviceList.forEach { device ->
            mqttManager.sendCommand(device.deviceId, "get_location")
        }
        Toast.makeText(this, "已发送刷新命令", Toast.LENGTH_SHORT).show()
    }

    private fun showDeleteDeviceDialog(device: DeviceInfo) {
        AlertDialog.Builder(this)
            .setTitle(R.string.remove_device)
            .setMessage("确定要移除设备 ${device.deviceId} 吗?")
            .setPositiveButton(R.string.remove_device) { _, _ ->
                removeDevice(device)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun removeDevice(device: DeviceInfo) {
        LogManager.i(TAG, "Removing device: ${device.deviceId}")
        deviceList.remove(device)
        prefsManager.removeDevice(device.deviceId)
        deviceAdapter.notifyDataSetChanged()
        tvDeviceCount.text = "${deviceList.size} 台设备"
        Toast.makeText(this, "设备已移除", Toast.LENGTH_SHORT).show()
    }

    private fun goToLogin() {
        LogManager.i(TAG, "Redirecting to LoginActivity")
        val intent = Intent(this, LoginActivity::class.java)
        startActivity(intent)
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        LogManager.d(TAG, "MainActivity onDestroy")
        mqttManager.disconnect()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_logout -> {
                logout()
                true
            }
            R.id.action_settings -> {
                Toast.makeText(this, "Settings - TODO", Toast.LENGTH_SHORT).show()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun logout() {
        AlertDialog.Builder(this)
            .setTitle(R.string.logout)
            .setMessage("确定要退出登录吗?")
            .setPositiveButton(R.string.logout) { _, _ ->
                prefsManager.logout()
                val intent = Intent(this, LoginActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
