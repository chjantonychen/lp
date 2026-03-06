package com.location.client

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.location.client.model.LocationMessage
import com.location.client.model.StatusMessage
import com.location.client.model.CommandMessage
import org.eclipse.paho.client.mqttv3.*
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence

/**
 * MQTT管理器 - 负责MQTT连接、发布和订阅
 */
class MqttManager private constructor(private val context: Context) {

    private var mqttClient: MqttClient? = null
    private var isConnected = false
    private var deviceId: String = ""
    private var serverUri: String = ""
    private var username: String = ""
    private var password: String = ""

    private val gson = Gson()

    // 回调接口
    var onConnectionStatusChanged: ((Boolean) -> Unit)? = null
    var onLocationReceived: ((LocationMessage) -> Unit)? = null
    var onCommandReceived: ((CommandMessage) -> Unit)? = null
    var onMessageArrived: ((String, String) -> Unit)? = null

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
    fun configure(serverUri: String, deviceId: String, username: String, password: String) {
        this.serverUri = serverUri
        this.deviceId = deviceId
        this.username = username
        this.password = password
        Log.d(TAG, "Configured: server=$serverUri, deviceId=$deviceId")
    }

    /**
     * 连接到MQTT服务器
     */
    fun connect() {
        if (isConnected) {
            Log.w(TAG, "Already connected")
            return
        }

        if (serverUri.isEmpty() || deviceId.isEmpty()) {
            Log.e(TAG, "Server URI or Device ID is empty")
            return
        }

        Thread {
            try {
                Log.d(TAG, "Connecting to MQTT server: $serverUri")
                
                mqttClient = MqttClient(serverUri, deviceId, MemoryPersistence())
                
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
                        onMessageArrived?.invoke(topic ?: "", payload)

                        // 解析消息
                        try {
                            val json = gson.fromJson(payload, Map::class.java)
                            val type = json["type"] as? String

                            when (type) {
                                "location" -> {
                                    val locationMsg = gson.fromJson(payload, LocationMessage::class.java)
                                    onLocationReceived?.invoke(locationMsg)
                                }
                                "command" -> {
                                    val commandMsg = gson.fromJson(payload, CommandMessage::class.java)
                                    onCommandReceived?.invoke(commandMsg)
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

                // 订阅命令主题
                subscribeToCommands()

                onConnectionStatusChanged?.invoke(true)

            } catch (e: MqttException) {
                Log.e(TAG, "Failed to connect: ${e.message}")
                isConnected = false
                onConnectionStatusChanged?.invoke(false)
            }
        }.start()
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
     * 订阅命令主题
     */
    private fun subscribeToCommands() {
        val topic = "devices/$deviceId/command"
        try {
            mqttClient?.subscribe(topic, 1)
            Log.d(TAG, "Subscribed to: $topic")
        } catch (e: MqttException) {
            Log.e(TAG, "Failed to subscribe: ${e.message}")
        }
    }

    /**
     * 发布位置消息
     */
    fun publishLocation(location: LocationMessage) {
        val topic = "devices/$deviceId/location"
        publish(topic, gson.toJson(location), 0)
    }

    /**
     * 发布状态消息
     */
    fun publishStatus(status: StatusMessage) {
        val topic = "devices/$deviceId/status"
        publish(topic, gson.toJson(status), 1)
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

    /**
     * 获取设备ID
     */
    fun getDeviceId(): String = deviceId
}
