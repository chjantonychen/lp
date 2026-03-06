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
        try {
            fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
            Log.d(TAG, "LocationHelper initialized")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize FusedLocationProviderClient: ${e.javaClass.simpleName} - ${e.message}", e)
            throw e
        }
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
            Log.w(TAG, "No location permission, returning null")
            callback(null)
            return
        }

        Log.d(TAG, "Getting current location...")
        try {
            fusedLocationClient.lastLocation
                .addOnSuccessListener { location ->
                    if (location != null) {
                        Log.d(TAG, "Got last location: lat=${location.latitude}, lng=${location.longitude}, accuracy=${location.accuracy}m")
                    } else {
                        Log.w(TAG, "Last location is null")
                    }
                    callback(location)
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "Failed to get location: ${e.javaClass.simpleName} - ${e.message}", e)
                    callback(null)
                }
        } catch (e: SecurityException) {
            Log.e(TAG, "Security exception: ${e.javaClass.simpleName} - ${e.message}", e)
            callback(null)
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error getting location: ${e.javaClass.simpleName} - ${e.message}", e)
            callback(null)
        }
    }
    
    /**
     * 开始位置更新（定时获取）
     */
    fun startLocationUpdates(intervalMs: Long = 60000) {
        if (!hasLocationPermission()) {
            Log.w(TAG, "No location permission, cannot start location updates")
            return
        }

        Log.d(TAG, "Starting location updates with interval: ${intervalMs}ms, deviceId: $deviceId")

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
                    Log.d(TAG, "Location update received: lat=${location.latitude}, lng=${location.longitude}, " +
                            "accuracy=${location.accuracy}m, deviceId=$deviceId")

                    val locationMsg = LocationMessage(
                        clientId = deviceId,
                        timestamp = System.currentTimeMillis(),
                        latitude = location.latitude,
                        longitude = location.longitude,
                        accuracy = location.accuracy,
                        battery = battery
                    )
                    onLocationUpdate?.invoke(locationMsg)
                } ?: run {
                    Log.w(TAG, "Location result is null")
                }
            }
        }

        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback!!,
                Looper.getMainLooper()
            )
            Log.i(TAG, "Location updates started successfully, interval: ${intervalMs}ms")
        } catch (e: SecurityException) {
            Log.e(TAG, "Security exception starting location updates: ${e.javaClass.simpleName} - ${e.message}", e)
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error starting location updates: ${e.javaClass.simpleName} - ${e.message}", e)
        }
    }
    
    /**
     * 停止位置更新
     */
    fun stopLocationUpdates() {
        locationCallback?.let {
            try {
                fusedLocationClient.removeLocationUpdates(it)
                Log.d(TAG, "Location updates stopped")
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping location updates: ${e.javaClass.simpleName} - ${e.message}", e)
            }
        }
        locationCallback = null
    }
}
