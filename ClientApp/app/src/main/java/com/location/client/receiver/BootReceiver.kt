package com.location.client.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.location.client.service.MqttService

/**
 * 接收系统启动广播，在设备开机后启动前台 MQTT 服务。
 * 为了确保服务在手机重启后能够自动恢复运行。
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent == null || context == null) return
        val action = intent.action
        Log.i("BootReceiver", "Received broadcast: $action")
        if (Intent.ACTION_BOOT_COMPLETED == action || "android.intent.action.LOCKED_BOOT_COMPLETED" == action) {
            // 启动前台服务，保持 MQTT 持续运行
            MqttService.startService(context)
        }
    }
}
