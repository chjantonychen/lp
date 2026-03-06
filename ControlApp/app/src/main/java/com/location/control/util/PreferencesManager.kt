package com.location.control.util

import android.content.Context
import android.content.SharedPreferences

/**
 * 本地存储管理
 */
class PreferencesManager(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "control_prefs"
        
        private const val KEY_MQTT_SERVER = "mqtt_server"
        private const val KEY_USERNAME = "username"
        private const val KEY_PASSWORD = "password"
        private const val KEY_DEVICES = "devices"
        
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
    
    var username: String
        get() = prefs.getString(KEY_USERNAME, "antony") ?: "antony"
        set(value) = prefs.edit().putString(KEY_USERNAME, value).apply()
    
    var password: String
        get() = prefs.getString(KEY_PASSWORD, "ca8671671") ?: "ca8671671"
        set(value) = prefs.edit().putString(KEY_PASSWORD, value).apply()
    
    var devices: Set<String>
        get() = prefs.getStringSet(KEY_DEVICES, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_DEVICES, value).apply()
    
    fun addDevice(deviceId: String) {
        val currentDevices = devices.toMutableSet()
        currentDevices.add(deviceId)
        devices = currentDevices
    }
    
    fun removeDevice(deviceId: String) {
        val currentDevices = devices.toMutableSet()
        currentDevices.remove(deviceId)
        devices = currentDevices
    }
    
    fun hasDevice(deviceId: String): Boolean {
        return devices.contains(deviceId)
    }
    
    fun clear() {
        prefs.edit().clear().apply()
    }
}
