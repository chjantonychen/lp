package com.location.client.model

import com.google.gson.annotations.SerializedName

/**
 * 状态消息 - 客户端上报在线/离线状态
 */
data class StatusMessage(
    @SerializedName("type")
    val type: String = "status",
    
    @SerializedName("clientId")
    val clientId: String,
    
    @SerializedName("timestamp")
    val timestamp: Long,
    
    @SerializedName("status")
    val status: String,  // "online" or "offline"
    
    @SerializedName("battery")
    val battery: Int
)

/**
 * 控制命令 - 控制端下发给客户端
 */
data class CommandMessage(
    @SerializedName("type")
    val type: String = "command",
    
    @SerializedName("command")
    val command: String,  // "get_location", "set_interval", etc.
    
    @SerializedName("timestamp")
    val timestamp: Long,
    
    @SerializedName("params")
    val params: Map<String, Any>? = null
)
