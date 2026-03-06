package com.location.client.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.location.*
import com.location.client.model.LocationMessage

/**
 * 位置管理器 - 获取GPS位置
 */
class LocationHelper(private val context: Context) {

    private val TAG = "LocationHelper"
    
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var locationCallback: LocationCallback? = null
    
    var onLocationUpdate: ((LocationMessage) -> Unit)? = null
    
    private var deviceId: String = ""
    private var battery: Int = 100
    
    companion object {
        @Volatile
        private var instance: LocationHelper? = null
        
        fun getInstance(context: Context): LocationHelper {
            return instance ?: synchronized(this) {
                instance ?: LocationHelper(context.applicationContext).also { instance = it }
            }
        }
    }
    
    init {
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
    }
    
    fun setDeviceId(deviceId: String) {
        this.deviceId = deviceId
    }
    
    fun setBattery(battery: Int) {
        this.battery = battery
    }
    
    /**
     * 检查位置权限
     */
    fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }
    
    /**
     * 获取单次位置
     */
    fun getCurrentLocation(callback: (Location?) -> Unit) {
        if (!hasLocationPermission()) {
            Log.w(TAG, "No location permission")
            callback(null)
            return
        }
        
        try {
            fusedLocationClient.lastLocation
                .addOnSuccessListener { location ->
                    callback(location)
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "Failed to get location: ${e.message}")
                    callback(null)
                }
        } catch (e: SecurityException) {
            Log.e(TAG, "Security exception: ${e.message}")
            callback(null)
        }
    }
    
    /**
     * 开始位置更新（定时获取）
     */
    fun startLocationUpdates(intervalMs: Long = 60000) {
        if (!hasLocationPermission()) {
            Log.w(TAG, "No location permission")
            return
        }
        
        val locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            intervalMs
        ).apply {
            setMinUpdateIntervalMillis(intervalMs / 2)
            setWaitForAccurateLocation(false)
        }.build()
        
        locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { location ->
                    Log.d(TAG, "Location update: lat=${location.latitude}, lng=${location.longitude}, accuracy=${location.accuracy}")
                    
                    val locationMsg = LocationMessage(
                        clientId = deviceId,
                        timestamp = System.currentTimeMillis(),
                        latitude = location.latitude,
                        longitude = location.longitude,
                        accuracy = location.accuracy,
                        battery = battery
                    )
                    onLocationUpdate?.invoke(locationMsg)
                }
            }
        }
        
        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback!!,
                Looper.getMainLooper()
            )
            Log.d(TAG, "Location updates started, interval: ${intervalMs}ms")
        } catch (e: SecurityException) {
            Log.e(TAG, "Security exception: ${e.message}")
        }
    }
    
    /**
     * 停止位置更新
     */
    fun stopLocationUpdates() {
        locationCallback?.let {
            fusedLocationClient.removeLocationUpdates(it)
            Log.d(TAG, "Location updates stopped")
        }
        locationCallback = null
    }
}
