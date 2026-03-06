package com.location.control.util

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * 本地存储管理 - 支持简单用户系统
 */
class PreferencesManager(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "control_prefs"
        
        private const val KEY_MQTT_SERVER = "mqtt_server"
        private const val KEY_USERNAME = "username"
        private const val KEY_PASSWORD = "password"
        private const val KEY_DEVICES = "devices"
        private const val KEY_USERS = "users"  // JSON格式存储用户列表
        private const val KEY_LOGGED_IN = "logged_in"
        private const val KEY_SAVED_USERNAME = "saved_username"
        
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
    
    // 登录状态
    var isLoggedIn: Boolean
        get() = prefs.getBoolean(KEY_LOGGED_IN, false)
        set(value) = prefs.edit().putBoolean(KEY_LOGGED_IN, value).apply()
    
    // 保存的用户名（用于记住用户名）
    var savedUsername: String
        get() = prefs.getString(KEY_SAVED_USERNAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SAVED_USERNAME, value).apply()
    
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
    
    /**
     * 注册新用户
     */
    fun registerUser(username: String, password: String): Boolean {
        val users = getUsers()
        if (users.containsKey(username)) {
            return false  // 用户已存在
        }
        
        // 简单密码哈希（实际项目应该用更安全的方式）
        val hashedPassword = hashPassword(password)
        users[username] = hashedPassword
        saveUsers(users)
        
        return true
    }
    
    /**
     * 验证用户登录
     */
    fun validateUser(username: String, password: String): Boolean {
        val users = getUsers()
        val storedHash = users[username] ?: return false
        val inputHash = hashPassword(password)
        return storedHash == inputHash
    }
    
    /**
     * 保存登录状态
     */
    fun saveLogin(username: String, password: String) {
        this.username = username
        this.password = password
        savedUsername = username
        isLoggedIn = true
    }
    
    /**
     * 退出登录
     */
    fun logout() {
        isLoggedIn = false
    }
    
    private fun getUsers(): MutableMap<String, String> {
        val usersJson = prefs.getString(KEY_USERS, "{}") ?: "{}"
        return try {
            parseUsersJson(usersJson)
        } catch (e: Exception) {
            mutableMapOf()
        }
    }
    
    private fun saveUsers(users: Map<String, String>) {
        val usersJson = usersToJson(users)
        prefs.edit().putString(KEY_USERS, usersJson).apply()
    }
    
    private fun hashPassword(password: String): String {
        // 简单哈希，实际项目应该用bcrypt等
        val bytes = MessageDigest.getInstance("SHA-256").digest(password.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
    
    private fun parseUsersJson(json: String): MutableMap<String, String> {
        val result = mutableMapOf<String, String>()
        if (json == "{}" || json.isEmpty()) return result
        
        // 简单解析 {username:hash,username:hash}
        val content = json.trim().removeSurrounding("{", "}")
        if (content.isEmpty()) return result
        
        content.split(",").forEach { pair ->
            val (key, value) = pair.split(":").map { it.trim().removeSurrounding("\"") }
            result[key] = value
        }
        return result
    }
    
    private fun usersToJson(users: Map<String, String>): String {
        if (users.isEmpty()) return "{}"
        return users.entries.joinToString(",", "{", "}") { (key, value) ->
            "\"$key\":\"$value\""
        }
    }
    
    fun clear() {
        prefs.edit().clear().apply()
    }
}
