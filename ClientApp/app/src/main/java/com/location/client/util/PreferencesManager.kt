package com.location.client.util

import android.content.Context
import android.content.SharedPreferences

/**
 * 本地存储管理 - 保存用户设置
 */
class PreferencesManager(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "client_prefs"
        
        private const val KEY_MQTT_SERVER = "mqtt_server"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_USERNAME = "username"
        private const val KEY_PASSWORD = "password"
        private const val KEY_REPORT_INTERVAL = "report_interval"
        private const val KEY_AUTO_START = "auto_start"
        
        @Volatile
        private var instance: PreferencesManager? = null
        
        fun getInstance(context: Context): PreferencesManager {
            return instance ?: synchronized(this) {
                instance ?: PreferencesManager(context.applicationContext).also { instance = it }
            }
        }
    }
    
    var mqttServer: String
        get() = prefs.getString(KEY_MQTT_SERVER, "tcp://192.168.1.6:1883") ?: "tcp://192.168.1.6:1883"
        set(value) = prefs.edit().putString(KEY_MQTT_SERVER, value).apply()
    
    var deviceId: String
        get() = prefs.getString(KEY_DEVICE_ID, "") ?: ""
        set(value) = prefs.edit().putString(KEY_DEVICE_ID, value).apply()
    
    var username: String
        get() = prefs.getString(KEY_USERNAME, "antony") ?: "antony"
        set(value) = prefs.edit().putString(KEY_USERNAME, value).apply()
    
    var password: String
        get() = prefs.getString(KEY_PASSWORD, "ca8671671") ?: "ca8671671"
        set(value) = prefs.edit().putString(KEY_PASSWORD, value).apply()
    
    var reportInterval: Int
        get() = prefs.getInt(KEY_REPORT_INTERVAL, 60)
        set(value) = prefs.edit().putInt(KEY_REPORT_INTERVAL, value).apply()
    
    var autoStart: Boolean
        get() = prefs.getBoolean(KEY_AUTO_START, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_START, value).apply()
    
    fun clear() {
        prefs.edit().clear().apply()
    }
}
