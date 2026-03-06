package com.location.control

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.location.control.model.CommandMessage
import com.location.control.model.LocationMessage
import com.location.control.model.StatusMessage
import org.eclipse.paho.client.mqttv3.*
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence

/**
 * MQTT管理器 - 控制端
 */
class MqttManager private constructor(private val context: Context) {

    private var mqttClient: MqttClient? = null
    private var isConnected = false
    private var serverUri: String = ""
    private var username: String = ""
    private var password: String = ""

    private val gson = Gson()

    // 回调接口
    var onConnectionStatusChanged: ((Boolean) -> Unit)? = null
    var onLocationReceived: ((LocationMessage) -> Unit)? = null
    var onStatusReceived: ((StatusMessage) -> Unit)? = null

    companion object {
        private const val TAG = "MqttManager"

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
        Log.d(TAG, "Configured: server=$serverUri")
    }

    /**
     * 连接到MQTT服务器
     */
    fun connect() {
        if (isConnected) {
            Log.w(TAG, "Already connected")
            return
        }

        if (serverUri.isEmpty()) {
            Log.e(TAG, "Server URI is empty")
            return
        }

        Thread {
            try {
                Log.d(TAG, "Connecting to MQTT server: $serverUri")
                
                // 使用客户端ID "control" 避免与其他客户端冲突
                mqttClient = MqttClient(serverUri, "control_app", MemoryPersistence())
                
                val options = MqttConnectOptions().apply {
                    isCleanSession = true
                    connectionTimeout = 30
                    keepAliveInterval = 60
                    this.username = this@MqttManager.username
                    this.password = this@MqttManager.password.toCharArray()
                    isAutomaticReconnect = true
                }

                mqttClient?.connect(options)
                
                isConnected = true
                Log.i(TAG, "Connected to MQTT server")

                // 设置回调
                mqttClient?.setCallback(object : MqttCallback {
                    override fun connectionLost(cause: Throwable?) {
                        Log.w(TAG, "Connection lost: ${cause?.message}")
                        isConnected = false
                        onConnectionStatusChanged?.invoke(false)
                    }

                    override fun messageArrived(topic: String?, message: MqttMessage?) {
                        val payload = message?.payload?.toString() ?: return
                        Log.d(TAG, "Message arrived on topic: $topic, payload: $payload")

                        // 解析消息
                        try {
                            val json = gson.fromJson(payload, Map::class.java)
                            val type = json["type"] as? String

                            when (type) {
                                "location" -> {
                                    val locationMsg = gson.fromJson(payload, LocationMessage::class.java)
                                    onLocationReceived?.invoke(locationMsg)
                                }
                                "status" -> {
                                    val statusMsg = gson.fromJson(payload, StatusMessage::class.java)
                                    onStatusReceived?.invoke(statusMsg)
                                }
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Failed to parse message: ${e.message}")
                        }
                    }

                    override fun deliveryComplete(token: IMqttDeliveryToken?) {
                        Log.d(TAG, "Delivery complete")
                    }
                })

                // 订阅所有设备的位置主题
                subscribeToAllDevices()

                onConnectionStatusChanged?.invoke(true)

            } catch (e: MqttException) {
                Log.e(TAG, "Failed to connect: ${e.message}")
                isConnected = false
                onConnectionStatusChanged?.invoke(false)
            }
        }.start()
    }

    /**
     * 订阅所有设备的位置和状态主题
     */
    private fun subscribeToAllDevices() {
        try {
            // 订阅所有设备的位置消息
            mqttClient?.subscribe("devices/+/location", 1)
            Log.d(TAG, "Subscribed to: devices/+/location")
            
            // 订阅所有设备的状态消息
            mqttClient?.subscribe("devices/+/status", 1)
            Log.d(TAG, "Subscribed to: devices/+/status")
        } catch (e: MqttException) {
            Log.e(TAG, "Failed to subscribe: ${e.message}")
        }
    }

    /**
     * 断开MQTT连接
     */
    fun disconnect() {
        Thread {
            try {
                mqttClient?.disconnect()
                mqttClient?.close()
                isConnected = false
                Log.i(TAG, "Disconnected from MQTT server")
                onConnectionStatusChanged?.invoke(false)
            } catch (e: MqttException) {
                Log.e(TAG, "Failed to disconnect: ${e.message}")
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
        publish(topic, gson.toJson(commandMsg), 1)
    }

    /**
     * 发布消息到指定主题
     */
    private fun publish(topic: String, payload: String, qos: Int) {
        if (!isConnected) {
            Log.w(TAG, "Not connected, cannot publish")
            return
        }

        Thread {
            try {
                val message = MqttMessage(payload.toByteArray()).apply {
                    this.qos = qos
                }
                mqttClient?.publish(topic, message)
                Log.d(TAG, "Published to $topic: $payload")
            } catch (e: MqttException) {
                Log.e(TAG, "Failed to publish: ${e.message}")
            }
        }.start()
    }

    /**
     * 检查是否已连接
     */
    fun isConnected(): Boolean = isConnected
}
