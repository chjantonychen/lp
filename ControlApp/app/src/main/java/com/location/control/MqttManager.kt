package com.location.control

import android.content.Context
import android.util.Log
import android.os.Handler
import android.os.Looper
import com.google.gson.Gson
import com.location.control.model.CommandMessage
import com.location.control.model.LocationMessage
import com.location.control.model.StatusMessage
import com.location.control.util.LogManager
import org.eclipse.paho.client.mqttv3.*
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence

/**
 * MQTT管理器 - 控制端
 */
class MqttManager private constructor(private val context: Context) {

    private var mqttClient: MqttClient? = null
    private var connected = false
    private var serverUri: String = ""
    private var username: String = ""
    private var password: String = ""

    private val gson = Gson()
    private val TAG = "MqttManager"

    // 回调接口
    var onConnectionStatusChanged: ((Boolean) -> Unit)? = null
    var onLocationReceived: ((LocationMessage) -> Unit)? = null
    var onStatusReceived: ((StatusMessage) -> Unit)? = null

    companion object {
        @Volatile
        private var instance: MqttManager? = null

        fun getInstance(context: Context): MqttManager {
            return instance ?: synchronized(this) {
                instance ?: MqttManager(context.applicationContext).also { instance = it }
            }
        }
    }

    /**
     * 配置MQTT连接参数
     */
    fun configure(serverUri: String, username: String, password: String) {
        this.serverUri = serverUri
        this.username = username
        this.password = password
        LogManager.d(TAG, "Configured: server=$serverUri")
    }

    /**
     * 连接到MQTT服务器
     */
private var connecting = false

    // 可选的内部回调，仅在成功建立连接后触发，供 UI 在需要时进行订阅等操作
    var internalConnectionListener: ((Boolean) -> Unit)? = null

    fun connect() {
        if (connected || connecting) {
            LogManager.w(TAG, "Already connected or connecting, skipping")
            return
        }
        if (serverUri.isEmpty()) {
            LogManager.e(TAG, "Server URI is empty")
            return
        }
        LogManager.i(TAG, "Connecting to MQTT: $serverUri, user=${username}, pwd=${password.take(2)}**")
        connecting = true
        Thread {
            try {
                // 使用客户端ID "control_app"
                mqttClient = MqttClient(serverUri, "control_app", MemoryPersistence())
                val options = MqttConnectOptions().apply {
                    isCleanSession = true
                    connectionTimeout = 30
                    keepAliveInterval = 60 // 与服务器保持一致，防止心跳超时
                    userName = this@MqttManager.username
                    password = this@MqttManager.password.toCharArray()
                    isAutomaticReconnect = true
                }
                mqttClient?.connect(options)
                connected = true
                connecting = false
                LogManager.i(TAG, "Connected to MQTT server")
                // 触发内部监听（此时可以安全订阅）
                internalConnectionListener?.invoke(true)
                // 同时向 UI 报告连接状态
                onConnectionStatusChanged?.invoke(true)

                // 设置回调
                mqttClient?.setCallback(object : MqttCallback {
                    override fun connectionLost(cause: Throwable?) {
                        LogManager.w(TAG, "Connection lost: ${cause?.message}", cause)
                        connected = false
                        onConnectionStatusChanged?.invoke(false)
                        // Attempt reconnection after short delay
                        if (!connecting) {
                            LogManager.i(TAG, "Scheduling reconnection in 2 seconds")
                            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                                connect()
                            }, 2000)
                        }
                    }

                    override fun messageArrived(topic: String?, message: MqttMessage?) {
                        val payload = message?.payload?.let { String(it, Charsets.UTF_8) } ?: return
                        val preview = if (payload.length > 500) payload.take(500) + "…" else payload
                        LogManager.d(TAG, "Message arrived on topic: $topic, payload: $preview")
                        try {
                            val json = gson.fromJson(payload, Map::class.java)
                            val type = json["type"] as? String
                            when (type) {
                                "location" -> {
                                    val locationMsg = gson.fromJson(payload, LocationMessage::class.java)
                                    onLocationReceived?.invoke(locationMsg)
                                    LogManager.d(TAG, "Processed location message: ${locationMsg.clientId}")
                                }
                                "status" -> {
                                    val statusMsg = gson.fromJson(payload, StatusMessage::class.java)
                                    onStatusReceived?.invoke(statusMsg)
                                    LogManager.d(TAG, "Processed status message: ${statusMsg.clientId}")
                                }
                                else -> LogManager.w(TAG, "Unknown message type: $type")
                            }
                        } catch (e: Exception) {
                            LogManager.e(TAG, "Failed to parse message: ${e.message}", e)
                        }
                    }

                    override fun deliveryComplete(token: IMqttDeliveryToken?) {
                        LogManager.d(TAG, "Delivery complete")
                    }
                })
                // 不再在这里直接订阅，交由 internalConnectionListener 处理
            } catch (e: MqttException) {
                connecting = false
                LogManager.e(TAG, "Failed to connect: ${e.message}, reasonCode=${e.reasonCode}", e)
                connected = false
                onConnectionStatusChanged?.invoke(false)
            }
        }.start()
    }

    /**
     * 订阅所有设备的位置和状态主题（在已经成功连接的前提下调用）
     */
    fun subscribeToAllDevices() {
        try {
            mqttClient?.subscribe("devices/+/location", 1)
            LogManager.d(TAG, "Subscribed to: devices/+/location")
            mqttClient?.subscribe("devices/+/status", 1)
            LogManager.d(TAG, "Subscribed to: devices/+/status")
        } catch (e: MqttException) {
            LogManager.e(TAG, "Failed to subscribe: ${e.message}, reasonCode=${e.reasonCode}", e)
        }
    }




    /**
     * 断开MQTT连接
     */
    fun disconnect() {
        if (!connected) {
            LogManager.d(TAG, "Already disconnected")
            return
        }

        LogManager.i(TAG, "Disconnecting from MQTT server")

        Thread {
            try {
                mqttClient?.disconnect()
                mqttClient?.close()
                connected = false
                LogManager.i(TAG, "Disconnected from MQTT server")
                onConnectionStatusChanged?.invoke(false)
            } catch (e: MqttException) {
                LogManager.e(TAG, "Failed to disconnect: ${e.message}, reasonCode=${e.reasonCode}", e)
            }
        }.start()
    }

    /**
     * 向指定设备发送命令
     */
    fun sendCommand(deviceId: String, command: String, params: Map<String, Any>? = null) {
        val topic = "devices/$deviceId/command"
        val commandMsg = CommandMessage(
            command = command,
            params = params
        )
        LogManager.i(TAG, "Sending command '$command' to device: $deviceId, params: $params")
        publish(topic, gson.toJson(commandMsg), 1)
    }

    /**
     * 发布消息到指定主题
     */
    private fun publish(topic: String, payload: String, qos: Int) {
        if (!connected) {
            LogManager.w(TAG, "Not connected, cannot publish to: $topic")
            return
        }

        Thread {
            try {
                val message = MqttMessage(payload.toByteArray()).apply {
                    this.qos = qos
                }
                mqttClient?.publish(topic, message)
                LogManager.d(TAG, "Published to $topic: $payload")
            } catch (e: MqttException) {
                LogManager.e(TAG, "Failed to publish to $topic: ${e.message}, reasonCode=${e.reasonCode}", e)
            }
        }.start()
    }

    /**
     * 检查是否已连接
     */
    fun isConnectedNow(): Boolean = connected
    fun isConnectingNow(): Boolean = connecting
}
