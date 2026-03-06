package com.location.client.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.location.client.MainActivity
import com.location.client.MqttManager
import com.location.client.R
import com.location.client.model.CommandMessage
import com.location.client.model.LocationMessage
import com.location.client.model.StatusMessage
import com.location.client.util.LocationHelper
import com.location.client.util.PreferencesManager
import kotlinx.coroutines.*

/**
 * MQTT后台服务 - 使用Foreground Service保证持续运行
 */
class MqttService : Service() {

    private val TAG = "MqttService"
    
    private lateinit var mqttManager: MqttManager
    private lateinit var locationHelper: LocationHelper
    private lateinit var prefsManager: PreferencesManager
    
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    
    private var reportJob: Job? = null
    private var isServiceRunning = false
    
    companion object {
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "mqtt_service_channel"
        
        const val ACTION_START = "com.location.client.START_SERVICE"
        const val ACTION_STOP = "com.location.client.STOP_SERVICE"
        const val ACTION_SEND_LOCATION = "com.location.client.SEND_LOCATION"
        
        fun startService(context: Context) {
            val intent = Intent(context, MqttService::class.java).apply {
                action = ACTION_START
            }
            context.startForegroundService(intent)
        }
        
        fun stopService(context: Context) {
            val intent = Intent(context, MqttService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
    
    override fun onBind(intent: Intent?): IBinder? = null
    
    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "Service created")
        
        mqttManager = MqttManager.getInstance(this)
        locationHelper = LocationHelper.getInstance(this)
        prefsManager = PreferencesManager.getInstance(this)
        
        createNotificationChannel()
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "Service started, action: ${intent?.action}")
        
        when (intent?.action) {
            ACTION_START -> startForegroundService()
            ACTION_STOP -> stopSelf()
            ACTION_SEND_LOCATION -> sendLocationOnce()
        }
        
        return START_STICKY
    }
    
    private fun startForegroundService() {
        if (isServiceRunning) {
            Log.d(TAG, "Service already running")
            return
        }
        
        // 启动前台通知
        val notification = createNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        
        isServiceRunning = true
        
        // 配置并连接MQTT
        val deviceId = prefsManager.deviceId
        if (deviceId.isEmpty()) {
            Log.e(TAG, "Device ID is empty")
            return
        }
        
        locationHelper.setDeviceId(deviceId)
        
        mqttManager.configure(
            serverUri = prefsManager.mqttServer,
            deviceId = deviceId,
            username = prefsManager.username,
            password = prefsManager.password
        )
        
        // 设置回调
        mqttManager.onConnectionStatusChanged = { connected ->
            Log.d(TAG, "MQTT connection status: $connected")
            if (connected) {
                // 发送在线状态
                sendStatus("online")
                // 开始定时上报
                startLocationReporting()
            }
        }
        
        mqttManager.onCommandReceived = { command ->
            handleCommand(command)
        }
        
        // 连接MQTT
        mqttManager.connect()
    }
    
    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.channel_description)
            setShowBadge(false)
        }
        
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(channel)
    }
    
    private fun createNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }
    
    private fun startLocationReporting() {
        reportJob?.cancel()
        
        val interval = (prefsManager.reportInterval * 1000).toLong()
        
        reportJob = serviceScope.launch {
            while (isServiceRunning) {
                sendLocationOnce()
                delay(interval)
            }
        }
    }
    
    private fun sendLocationOnce() {
        if (!mqttManager.isConnected()) {
            Log.w(TAG, "MQTT not connected, cannot send location")
            return
        }
        
        locationHelper.getCurrentLocation { location ->
            location?.let {
                val locationMsg = LocationMessage(
                    clientId = prefsManager.deviceId,
                    timestamp = System.currentTimeMillis(),
                    latitude = it.latitude,
                    longitude = it.longitude,
                    accuracy = it.accuracy,
                    battery = getBatteryLevel()
                )
                mqttManager.publishLocation(locationMsg)
                Log.d(TAG, "Location sent: lat=${it.latitude}, lng=${it.longitude}")
            }
        }
    }
    
    private fun sendStatus(status: String) {
        if (!mqttManager.isConnected()) return
        
        val statusMsg = StatusMessage(
            clientId = prefsManager.deviceId,
            timestamp = System.currentTimeMillis(),
            status = status,
            battery = getBatteryLevel()
        )
        mqttManager.publishStatus(statusMsg)
    }
    
    private fun handleCommand(command: CommandMessage) {
        Log.d(TAG, "Received command: ${command.command}")
        
        when (command.command) {
            "get_location" -> {
                // 立即发送一次位置
                sendLocationOnce()
            }
            "set_interval" -> {
                // 设置上报间隔
                val newInterval = command.params?.get("interval") as? Int
                newInterval?.let {
                    prefsManager.reportInterval = it
                    // 重新开始位置更新
                    startLocationReporting()
                }
            }
        }
    }
    
    private fun getBatteryLevel(): Int {
        return try {
            val batteryIntent = registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
            val level = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
            if (level >= 0 && scale > 0) (level * 100 / scale) else 100
        } catch (e: Exception) {
            100
        }
    }
    
    override fun onDestroy() {
        Log.d(TAG, "Service destroyed")
        
        reportJob?.cancel()
        serviceScope.cancel()
        
        // 发送离线状态
        if (mqttManager.isConnected()) {
            sendStatus("offline")
        }
        
        mqttManager.disconnect()
        locationHelper.stopLocationUpdates()
        
        isServiceRunning = false
        
        super.onDestroy()
    }
}
