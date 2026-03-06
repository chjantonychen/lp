package com.location.client

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.location.client.model.LocationMessage
import com.location.client.model.StatusMessage
import com.location.client.model.CommandMessage
import com.location.client.util.LogManager
import org.eclipse.paho.client.mqttv3.*
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence

/**
 * MQTT管理器
 */
class MqttManager private constructor(private val context: Context) {

    private var mqttClient: MqttClient? = null
    private var isConnected = false
    private var serverUri: String = ""
    private var username: String = ""
    private var password: String = ""
    private lateinit var deviceId: String

    private val gson = Gson()
    private val TAG = "MqttManager"

    // 回调接口
    var onConnectionStatusChanged: ((Boolean) -> Unit)? = null
    var onLocationReceived: ((LocationMessage) -> Unit)? = null
    var onCommandReceived: ((CommandMessage) -> Unit)? = null
    var onMessageArrived: ((String, String) -> Unit)? = null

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
    fun configure(serverUri: String, deviceId: String, username: String, password: String) {
        this.serverUri = serverUri
        this.deviceId = deviceId
        this.username = username
        this.password = password
        LogManager.d(TAG, "Configured: server=$serverUri, deviceId=$deviceId")
    }

    /**
     * 连接到MQTT服务器
     */
    fun connect() {
        if (isConnected) {
            LogManager.w(TAG, "Already connected, skipping")
            return
        }

        if (serverUri.isEmpty() || deviceId.isEmpty()) {
            LogManager.e(TAG, "Server URI or Device ID is empty - serverUri='${serverUri}', deviceId='${deviceId}'")
            return
        }

        LogManager.i(TAG, "Starting MQTT connection: server=$serverUri, deviceId=$deviceId")

        Thread {
            try {
                LogManager.d(TAG, "Creating MQTT client...")
                mqttClient = MqttClient(serverUri, deviceId, MemoryPersistence())

                val options = MqttConnectOptions().apply {
                    isCleanSession = true
                    connectionTimeout = 30
                    keepAliveInterval = 60
                    userName = this@MqttManager.username
                    password = this@MqttManager.password.toCharArray()
                    isAutomaticReconnect = true
                }
                LogManager.d(TAG, "MQTT options configured: cleanSession=true, timeout=30s, keepAlive=60s")

                mqttClient?.connect(options)

                isConnected = true
                LogManager.i(TAG, "Successfully connected to MQTT server: $serverUri")

                // 设置回调
                mqttClient?.setCallback(object : MqttCallback {
                    override fun connectionLost(cause: Throwable?) {
                        LogManager.w(TAG, "Connection lost: ${cause?.javaClass?.simpleName} - ${cause?.message}")
                        isConnected = false
                        onConnectionStatusChanged?.invoke(false)
                    }

                    override fun messageArrived(topic: String?, message: MqttMessage?) {
                        val payload = message?.payload?.toString() ?: run {
                            LogManager.w(TAG, "Message arrived but payload is null")
                            return
                        }
                        LogManager.d(TAG, "Message arrived on topic: $topic, payload: $payload")
                        onMessageArrived?.invoke(topic ?: "", payload)

                        // 解析消息
                        try {
                            val json = gson.fromJson(payload, Map::class.java)
                            val type = json["type"] as? String

                            when (type) {
                                "location" -> {
                                    val locationMsg = gson.fromJson(payload, LocationMessage::class.java)
                                    LogManager.d(TAG, "Parsed location message: ${locationMsg.clientId}")
                                    onLocationReceived?.invoke(locationMsg)
                                }
                                "command" -> {
                                    val commandMsg = gson.fromJson(payload, CommandMessage::class.java)
                                    LogManager.d(TAG, "Parsed command message: ${commandMsg.command}")
                                    onCommandReceived?.invoke(commandMsg)
                                }
                                else -> {
                                    LogManager.w(TAG, "Unknown message type: $type")
                                }
                            }
                        } catch (e: Exception) {
                            LogManager.e(TAG, "Failed to parse message: ${e.javaClass.simpleName} - ${e.message}, payload=$payload", e)
                        }
                    }

                    override fun deliveryComplete(token: IMqttDeliveryToken?) {
                        LogManager.d(TAG, "Message delivery complete")
                    }
                })

                // 订阅命令主题
                subscribeToCommands()

                onConnectionStatusChanged?.invoke(true)

            } catch (e: MqttException) {
                LogManager.e(TAG, "MQTT connection failed: ${e.javaClass.simpleName} - ${e.message}, " +
                        "reasonCode=${e.reasonCode}", e)
                isConnected = false
                onConnectionStatusChanged?.invoke(false)
            } catch (e: Exception) {
                LogManager.e(TAG, "Unexpected error connecting MQTT: ${e.javaClass.simpleName} - ${e.message}", e)
                isConnected = false
                onConnectionStatusChanged?.invoke(false)
            }
        }.start()
    }

    /**
     * 断开MQTT连接
     */
    fun disconnect() {
        if (!isConnected) {
            Log.d(TAG, "Already disconnected, skipping")
            return
        }

        Log.i(TAG, "Disconnecting from MQTT server...")
        Thread {
            try {
                mqttClient?.disconnect()
                mqttClient?.close()
                isConnected = false
                LogManager.i(TAG, "Disconnected from MQTT server")
                onConnectionStatusChanged?.invoke(false)
            } catch (e: MqttException) {
                LogManager.e(TAG, "Failed to disconnect: ${e.javaClass.simpleName} - ${e.message}", e)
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
            LogManager.d(TAG, "Subscribed to: $topic")
        } catch (e: MqttException) {
            LogManager.e(TAG, "Failed to subscribe: ${e.javaClass.simpleName} - ${e.message}, reasonCode=${e.reasonCode}", e)
        } catch (e: Exception) {
            LogManager.e(TAG, "Failed to subscribe: ${e.javaClass.simpleName} - ${e.message}", e)
        }
    }

    /**
     * 发布位置消息
     */
    fun publishLocation(location: LocationMessage) {
        val topic = "devices/$deviceId/location"
        Log.d(TAG, "Publishing location message for device: $deviceId")
        publish(topic, gson.toJson(location), 0)
    }

    /**
     * 发布状态消息
     */
    fun publishStatus(status: StatusMessage) {
        val topic = "devices/$deviceId/status"
        Log.d(TAG, "Publishing status message for device: $deviceId, status: ${status.status}")
        publish(topic, gson.toJson(status), 1)
    }

    /**
     * 发布消息到指定主题
     */
    private fun publish(topic: String, payload: String, qos: Int) {
        if (!isConnected) {
            LogManager.w(TAG, "Not connected, cannot publish")
            return
        }

        Thread {
            try {
                val message = MqttMessage(payload.toByteArray()).apply {
                    this.qos = qos
                    // 对状态主题使用 retained 标记，保证后续订阅者能收到最新状态
                    if (topic.endsWith("/status")) {
                        this.isRetained = true
                    }
                }
                mqttClient?.publish(topic, message)
                LogManager.d(TAG, "Published to $topic (retained=${topic.endsWith("/status")}) : $payload")
            } catch (e: MqttException) {
                LogManager.e(TAG, "Failed to publish: ${e.javaClass.simpleName} - ${e.message}, reasonCode=${e.reasonCode}", e)
            } catch (e: Exception) {
                LogManager.e(TAG, "Failed to publish: ${e.javaClass.simpleName} - ${e.message}", e)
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
