package com.location.client.model

import com.google.gson.annotations.SerializedName

/**
 * 位置消息 - 客户端上报给控制端
 */
data class LocationMessage(
    @SerializedName("type")
    val type: String = "location",
    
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
