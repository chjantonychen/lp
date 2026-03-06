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
import android.os.PowerManager
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import android.app.AlarmManager
import com.location.client.receiver.ServiceRestartReceiver
import com.location.client.MainActivity
import com.location.client.MqttManager
import com.location.client.R
import com.location.client.model.CommandMessage
import com.location.client.model.LocationMessage
import com.location.client.model.StatusMessage
import com.location.client.util.LocationHelper
import com.location.client.util.PreferencesManager
import com.location.client.util.LogManager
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
    private lateinit var wakeLock: PowerManager.WakeLock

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
        LogManager.i(TAG, "Service created")

        mqttManager = MqttManager.getInstance(this)
        locationHelper = LocationHelper.getInstance(this)
        prefsManager = PreferencesManager.getInstance(this)

        // 申请部分唤醒锁，防止 CPU 在后台被完全休眠
        val pm = getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager
        wakeLock = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "$TAG::WakeLock")
        if (!wakeLock.isHeld) {
            wakeLock.acquire()
        }

        createNotificationChannel()
        scheduleRestartAlarm()
    }

    // ------------------------------------------------------------------
    // 定时闹钟，用于在系统回收或异常停止时自动重新启动 Service
    // 每 15 分钟触发一次（可根据需求调节）
    // ------------------------------------------------------------------
    private fun scheduleRestartAlarm() {
        val alarmIntent = Intent(this, ServiceRestartReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            this,
            0,
            alarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarmMgr = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val interval = 15 * 60 * 1000L // 15 分钟
        val triggerAt = System.currentTimeMillis() + interval
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Android 12+ requires SCHEDULE_EXACT_ALARM permission for exact alarms.
            // If the app lacks it, fall back to inexact alarm to avoid SecurityException.
            if (alarmMgr.canScheduleExactAlarms()) {
                alarmMgr.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pending
                )
            } else {
                // Use non‑exact alarm as a fallback (still wakes device)
                alarmMgr.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pending
                )
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmMgr.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pending
            )
        } else {
            alarmMgr.setExact(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pending
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        LogManager.d(TAG, "onStartCommand called, action: ${intent?.action}, startId: $startId, flags: $flags")

        when (intent?.action) {
            ACTION_START -> {
                LogManager.i(TAG, "ACTION_START received")
                startMqttService()
            }
            ACTION_STOP -> {
                LogManager.i(TAG, "ACTION_STOP received")
                stopSelf()
            }
            ACTION_SEND_LOCATION -> {
                LogManager.i(TAG, "ACTION_SEND_LOCATION received")
                sendLocationOnce()
            }
            else -> {
                LogManager.w(TAG, "Unknown action: ${intent?.action}")
            }
        }

        return START_STICKY
    }

private fun startMqttService() {
        if (isServiceRunning) {
            LogManager.d(TAG, "Service already running")
            return
        }
        // ----- 前台服务启动 -----
        val notification = createNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        // ---------------------------
        isServiceRunning = true
        // 配置并连接 MQTT
        val deviceId = prefsManager.deviceId
        if (deviceId.isEmpty()) {
            LogManager.e(TAG, "Device ID is empty")
            return
        }
        locationHelper.setDeviceId(deviceId)
        mqttManager.configure(
            serverUri = prefsManager.mqttServer,
            deviceId = deviceId,
            username = prefsManager.username,
            password = prefsManager.password
        )
        // 只保留状态回调用于启动上报
        mqttManager.onConnectionStatusChanged = { connected ->
            LogManager.d(TAG, "MQTT connection status: $connected")
            if (connected) {
                sendStatus("online")
                startLocationReporting()
            }
        }
        mqttManager.onCommandReceived = { command -> handleCommand(command) }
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
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun startLocationReporting() {
        reportJob?.cancel()

        val interval = (prefsManager.reportInterval * 1000).toLong()
        LogManager.i(TAG, "Starting location reporting with interval: ${interval}ms")

        reportJob = serviceScope.launch {
            while (isServiceRunning) {
                try {
                    sendLocationOnce()
                } catch (e: Exception) {
                    LogManager.e(TAG, "Error in location reporting loop: ${e.javaClass.simpleName} - ${e.message}", e)
                }
                delay(interval)
            }
            LogManager.d(TAG, "Location reporting loop stopped")
        }
    }

    private fun sendLocationOnce() {
        if (!mqttManager.isConnected()) {
            LogManager.w(TAG, "MQTT not connected, skipping location send")
            return
        }

        LogManager.d(TAG, "Getting current location...")
        locationHelper.getCurrentLocation { location ->
            if (location == null) {
                LogManager.w(TAG, "Failed to get location, null returned")
                return@getCurrentLocation
            }

            try {
                val locationMsg = LocationMessage(
                    clientId = prefsManager.deviceId,
                    timestamp = System.currentTimeMillis(),
                    latitude = location.latitude,
                    longitude = location.longitude,
                    accuracy = location.accuracy,
                    battery = getBatteryLevel()
                )
                mqttManager.publishLocation(locationMsg)
                LogManager.d(TAG, "Location sent successfully: lat=${location.latitude}, lng=${location.longitude}, " +
                        "accuracy=${location.accuracy}m, battery=${locationMsg.battery}%")
            } catch (e: Exception) {
                LogManager.e(TAG, "Error sending location: ${e.javaClass.simpleName} - ${e.message}", e)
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
        LogManager.i(TAG, "Received command: ${command.command}, params: ${command.params}")

        when (command.command) {
            "get_location" -> {
                LogManager.d(TAG, "Executing get_location command")
                sendLocationOnce()
            }
            "set_interval" -> {
                val newInterval = command.params?.get("interval") as? Int
                if (newInterval != null && newInterval > 0) {
                    LogManager.i(TAG, "Setting new interval: ${newInterval}s")
                    prefsManager.reportInterval = newInterval
                    startLocationReporting()
                } else {
                    LogManager.e(TAG, "Invalid interval value: $newInterval")
                }
            }
            else -> {
                LogManager.w(TAG, "Unknown command: ${command.command}")
            }
        }
    }

    private fun getBatteryLevel(): Int {
        return try {
            val batteryIntent = registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
            val level = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
            if (level >= 0 && scale > 0) {
                val battery = level * 100 / scale
                LogManager.d(TAG, "Battery level: $battery% (level=$level, scale=$scale)")
                battery
            } else {
                LogManager.w(TAG, "Invalid battery data: level=$level, scale=$scale, using default 100")
                100
            }
        } catch (e: Exception) {
            LogManager.e(TAG, "Failed to get battery level: ${e.javaClass.simpleName} - ${e.message}", e)
            100
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        LogManager.i(TAG, "Task removed, restarting service")
        val restartIntent = Intent(applicationContext, MqttService::class.java).apply {
            action = ACTION_START
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(restartIntent)
        } else {
            startService(restartIntent)
        }
    }

    // 释放唤醒锁并在销毁时取消后续闹钟
    override fun onDestroy() {
        LogManager.i(TAG, "Service destroying...")

        reportJob?.cancel()
        serviceScope.cancel()
        LogManager.d(TAG, "Coroutines cancelled")
        // 释放唤醒锁
        if (this::wakeLock.isInitialized && wakeLock.isHeld) {
            wakeLock.release()
        }
        // 取消已设定的重启闹钟（使用同一 PendingIntent）
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val alarmIntent = Intent(this, ServiceRestartReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            this, 0, alarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)

        // 发送离线状态
        try {
            if (mqttManager.isConnected()) {
                sendStatus("offline")
                LogManager.d(TAG, "Offline status sent")
            }
        } catch (e: Exception) {
            LogManager.e(TAG, "Error sending offline status: ${e.javaClass.simpleName} - ${e.message}", e)
        }

        try {
            mqttManager.disconnect()
            locationHelper.stopLocationUpdates()
        } catch (e: Exception) {
            LogManager.e(TAG, "Error cleanup: ${e.javaClass.simpleName} - ${e.message}", e)
        }

        isServiceRunning = false
        LogManager.i(TAG, "Service destroyed")

        super.onDestroy()
    }
}
