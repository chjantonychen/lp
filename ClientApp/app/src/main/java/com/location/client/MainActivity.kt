package com.location.client

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.location.client.service.MqttService
import com.location.client.util.LocationHelper
import com.location.client.util.PreferencesManager

class MainActivity : AppCompatActivity() {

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
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineLocationGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseLocationGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        
        if (fineLocationGranted || coarseLocationGranted) {
            Log.d(TAG, "Location permission granted")
        } else {
            Toast.makeText(this, R.string.location_permission_required, Toast.LENGTH_SHORT).show()
        }
    }
    
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        Log.d(TAG, "Notification permission: $granted")
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        
        prefsManager = PreferencesManager.getInstance(this)
        locationHelper = LocationHelper.getInstance(this)
        mqttManager = MqttManager.getInstance(this)
        
        initViews()
        loadSettings()
        requestPermissions()
        setupListeners()
        
        // 设置MQTT回调
        mqttManager.onConnectionStatusChanged = { connected ->
            runOnUiThread {
                updateConnectionStatus(connected)
            }
        }
    }
    
    private fun initViews() {
        etMqttServer = findViewById(R.id.etMqttServer)
        etDeviceId = findViewById(R.id.etDeviceId)
        etInterval = findViewById(R.id.etInterval)
        tvStatus = findViewById(R.id.tvStatus)
        tvLocationInfo = findViewById(R.id.tvLocationInfo)
        btnConnect = findViewById(R.id.btnConnect)
        btnDisconnect = findViewById(R.id.btnDisconnect)
        btnSendLocation = findViewById(R.id.btnSendLocation)
        btnSaveSettings = findViewById(R.id.btnSaveSettings)
    }
    
    private fun loadSettings() {
        etMqttServer.setText(prefsManager.mqttServer)
        etDeviceId.setText(prefsManager.deviceId)
        etInterval.setText(prefsManager.reportInterval.toString())
    }
    
    private fun requestPermissions() {
        // 请求位置权限
        val locationPermissions = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        
        val needsLocationPermission = locationPermissions.any {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        
        if (needsLocationPermission) {
            locationPermissionLauncher.launch(locationPermissions)
        }
        
        // 请求通知权限（Android 13+）
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) 
                != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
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
    }
    
    private fun saveSettings() {
        prefsManager.mqttServer = etMqttServer.text.toString()
        prefsManager.deviceId = etDeviceId.text.toString()
        prefsManager.reportInterval = etInterval.text.toString().toIntOrNull() ?: 60
        
        Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show()
        Log.d(TAG, "Settings saved")
    }
    
    private fun connectMqtt() {
        val serverUri = etMqttServer.text.toString()
        val deviceId = etDeviceId.text.toString()
        
        if (deviceId.isEmpty()) {
            etDeviceId.error = "Required"
            return
        }
        
        // 保存设置
        saveSettings()
        
        // 配置MQTT
        mqttManager.configure(
            serverUri = serverUri,
            deviceId = deviceId,
            username = prefsManager.username,
            password = prefsManager.password
        )
        
        // 启动后台服务
        MqttService.startService(this)
        
        tvStatus.text = getString(R.string.status, getString(R.string.mqtt_connecting))
        btnConnect.isEnabled = false
    }
    
    private fun disconnectMqtt() {
        MqttService.stopService(this)
        mqttManager.disconnect()
    }
    
    private fun sendLocation() {
        if (!locationHelper.hasLocationPermission()) {
            Toast.makeText(this, R.string.location_permission_required, Toast.LENGTH_SHORT).show()
            return
        }
        
        if (!mqttManager.isConnected()) {
            Toast.makeText(this, R.string.mqtt_disconnected, Toast.LENGTH_SHORT).show()
            return
        }
        
        locationHelper.getCurrentLocation { location ->
            location?.let {
                val locationMsg = com.location.client.model.LocationMessage(
                    clientId = prefsManager.deviceId,
                    timestamp = System.currentTimeMillis(),
                    latitude = it.latitude,
                    longitude = it.longitude,
                    accuracy = it.accuracy,
                    battery = 100
                )
                mqttManager.publishLocation(locationMsg)
                
                runOnUiThread {
                    tvLocationInfo.text = "Lat: ${it.latitude}, Lng: ${it.longitude}, Accuracy: ${it.accuracy}m"
                    Toast.makeText(this, R.string.location_sent, Toast.LENGTH_SHORT).show()
                }
            } ?: runOnUiThread {
                Toast.makeText(this, R.string.location_error, Toast.LENGTH_SHORT).show()
            }
        }
    }
    
    private fun updateConnectionStatus(connected: Boolean) {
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
    
    override fun onDestroy() {
        super.onDestroy()
        // 不在这里断开连接，让服务继续在后台运行
    }
}
