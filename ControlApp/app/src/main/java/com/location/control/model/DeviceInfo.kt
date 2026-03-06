package com.location.control.model

import com.google.gson.annotations.SerializedName

/**
 * 设备位置信息
 */
data class DeviceInfo(
    val deviceId: String,
    var latitude: Double = 0.0,
    var longitude: Double = 0.0,
    var accuracy: Float = 0f,
    var battery: Int = 0,
    var lastUpdate: Long = 0,
    var isOnline: Boolean = false
)

/**
 * 位置消息 - 从客户端接收
 */
data class LocationMessage(
    @SerializedName("type")
    val type: String,
    
    @SerializedName("clientId")
    val clientId: String,
    
    @SerializedName("timestamp")
    val timestamp: Long,
    
    @SerializedName("latitude")
    val latitude: Double,
    
    @SerializedName("longitude")
    val longitude: Double,
    
    @SerializedName("accuracy")
    val accuracy: Float,
    
    @SerializedName("battery")
    val battery: Int
)

/**
 * 状态消息 - 从客户端接收
 */
data class StatusMessage(
    @SerializedName("type")
    val type: String,
    
    @SerializedName("clientId")
    val clientId: String,
    
    @SerializedName("timestamp")
    val timestamp: Long,
    
    @SerializedName("status")
    val status: String,
    
    @SerializedName("battery")
    val battery: Int
)

/**
 * 控制命令 - 下发给客户端
 */
data class CommandMessage(
    @SerializedName("type")
    val type: String = "command",
    
    @SerializedName("command")
    val command: String,
    
    @SerializedName("timestamp")
    val timestamp: Long = System.currentTimeMillis(),
    
    @SerializedName("params")
    val params: Map<String, Any>? = null
)
