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
import com.amap.api.maps.MapView
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.Marker
import com.amap.api.maps.model.MarkerOptions
import com.google.android.material.textfield.TextInputEditText
import com.location.control.model.DeviceInfo
import com.location.control.model.LocationMessage
import com.location.control.model.StatusMessage
import com.location.control.util.PreferencesManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val TAG = "MainActivity"
    
    private lateinit var mapView: MapView
    private lateinit var tvStatus: TextView
    private lateinit var tvDeviceCount: TextView
    private lateinit var btnAddDevice: Button
    private lateinit var btnRefresh: Button
    private lateinit var rvDevices: RecyclerView
    
    private lateinit var mqttManager: MqttManager
    private lateinit var prefsManager: PreferencesManager
    
    private val deviceMarkers = mutableMapOf<String, Marker>()
    private val deviceList = mutableListOf<DeviceInfo>()
    private lateinit var deviceAdapter: DeviceAdapter
    
    private val dateFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        
        prefsManager = PreferencesManager.getInstance(this)
        mqttManager = MqttManager.getInstance(this)
        
        initViews(savedInstanceState)
        setupListeners()
        setupMqttCallbacks()
        
        // 连接MQTT
        connectMqtt()
    }
    
    private fun initViews(savedInstanceState: Bundle?) {
        mapView = findViewById(R.id.mapView)
        mapView.onCreate(savedInstanceState)
        
        tvStatus = findViewById(R.id.tvStatus)
        tvDeviceCount = findViewById(R.id.tvDeviceCount)
        btnAddDevice = findViewById(R.id.btnAddDevice)
        btnRefresh = findViewById(R.id.btnRefresh)
        rvDevices = findViewById(R.id.rvDevices)
        
        // 初始化地图
        val map = mapView.map
        // 默认显示北京
        map.moveCamera(com.amap.api.maps.CameraUpdateFactory.newLatLngZoom(
            LatLng(39.9042, 116.4074), 12f
        ))
        
        // 初始化设备列表
        deviceAdapter = DeviceAdapter(deviceList, 
            onItemClick = { device ->
                // 点击设备项，聚焦到该设备的位置
                deviceMarkers[device.deviceId]?.let { marker ->
                    map.animateCamera(com.amap.api.maps.CameraUpdateFactory.newLatLng(marker.position))
                }
            },
            onItemLongClick = { device ->
                // 长按删除设备
                showDeleteDeviceDialog(device)
            }
        )
        
        rvDevices.layoutManager = LinearLayoutManager(this)
        rvDevices.adapter = deviceAdapter
    }
    
    private fun setupListeners() {
        btnAddDevice.setOnClickListener {
            showAddDeviceDialog()
        }
        
        btnRefresh.setOnClickListener {
            refreshAllDevices()
        }
    }
    
    private fun setupMqttCallbacks() {
        mqttManager.onConnectionStatusChanged = { connected ->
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
        mqttManager.configure(
            serverUri = prefsManager.mqttServer,
            username = prefsManager.username,
            password = prefsManager.password
        )
        mqttManager.connect()
        
        tvStatus.text = getString(R.string.status, "Connecting...")
    }
    
    private fun handleLocationMessage(msg: LocationMessage) {
        Log.d(TAG, "Location received: ${msg.clientId}, lat=${msg.latitude}, lng=${msg.longitude}")
        
        // 添加或更新设备
        var device = deviceList.find { it.deviceId == msg.clientId }
        if (device == null) {
            device = DeviceInfo(deviceId = msg.clientId)
            deviceList.add(device)
            prefsManager.addDevice(msg.clientId)
        }
        
        device.latitude = msg.latitude
        device.longitude = msg.longitude
        device.accuracy = msg.accuracy
        device.battery = msg.battery
        device.lastUpdate = msg.timestamp
        device.isOnline = true
        
        // 更新地图标记
        updateDeviceMarker(device)
        
        // 更新设备列表
        deviceAdapter.notifyDataSetChanged()
        
        // 更新设备计数
        tvDeviceCount.text = "${deviceList.size} devices"
    }
    
    private fun handleStatusMessage(msg: StatusMessage) {
        Log.d(TAG, "Status received: ${msg.clientId}, status=${msg.status}")
        
        val device = deviceList.find { it.deviceId == msg.clientId }
        device?.let {
            it.isOnline = (msg.status == "online")
            it.battery = msg.battery
            it.lastUpdate = msg.timestamp
            
            // 如果离线，标记为离线
            if (!it.isOnline) {
                deviceMarkers[it.deviceId]?.let { marker ->
                    // 可以改变标记颜色表示离线
                }
            }
            
            deviceAdapter.notifyDataSetChanged()
        }
    }
    
    private fun updateDeviceMarker(device: DeviceInfo) {
        val map = mapView.map
        val position = LatLng(device.latitude, device.longitude)
        
        val existingMarker = deviceMarkers[device.deviceId]
        if (existingMarker != null) {
            existingMarker.position = position
        } else {
            val markerOptions = MarkerOptions()
                .position(position)
                .title(device.deviceId)
                .snippet("Battery: ${device.battery}%, Accuracy: ${device.accuracy}m")
            
            val marker = map.addMarker(markerOptions)
            marker?.let {
                deviceMarkers[device.deviceId] = it
            }
        }
        
        // 首次收到位置时，聚焦到该位置
        if (deviceMarkers.size == 1) {
            map.animateCamera(com.amap.api.maps.CameraUpdateFactory.newLatLngZoom(position, 14f))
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
                        tvDeviceCount.text = "${deviceList.size} devices"
                        
                        // 发送命令让设备上报位置
                        mqttManager.sendCommand(deviceId, "get_location")
                    } else {
                        Toast.makeText(this, "Device already exists", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
    
    private fun refreshAllDevices() {
        deviceList.forEach { device ->
            mqttManager.sendCommand(device.deviceId, "get_location")
        }
        Toast.makeText(this, "Refresh command sent", Toast.LENGTH_SHORT).show()
    }
    
    private fun showDeleteDeviceDialog(device: DeviceInfo) {
        AlertDialog.Builder(this)
            .setTitle(R.string.remove_device)
            .setMessage("确定要移除设备 ${device.deviceId} 吗？")
            .setPositiveButton(R.string.remove_device) { _, _ ->
                removeDevice(device)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
    
    private fun removeDevice(device: DeviceInfo) {
        // 从列表中移除
        deviceList.remove(device)
        // 从地图上移除标记
        deviceMarkers[device.deviceId]?.remove()
        deviceMarkers.remove(device.deviceId)
        // 从存储中移除
        prefsManager.removeDevice(device.deviceId)
        // 更新UI
        deviceAdapter.notifyDataSetChanged()
        tvDeviceCount.text = "${deviceList.size} devices"
        Toast.makeText(this, "Device removed", Toast.LENGTH_SHORT).show()
    }
    
    override fun onResume() {
        super.onResume()
        mapView.onResume()
    }
    
    override fun onPause() {
        super.onPause()
        mapView.onPause()
    }
    
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        mapView.onSaveInstanceState(outState)
    }
    
    override fun onDestroy() {
        super.onDestroy()
        mapView.onDestroy()
        mqttManager.disconnect()
    }
    
    // 创建菜单
    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }
    
    // 菜单点击事件
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_logout -> {
                logout()
                true
            }
            R.id.action_settings -> {
                // TODO: 设置页面
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }
    
    private fun logout() {
        AlertDialog.Builder(this)
            .setTitle(R.string.logout)
            .setMessage("确定要退出登录吗？")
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
