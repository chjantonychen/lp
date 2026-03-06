package com.location.client.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.location.client.service.MqttService

/**
 * 用于在 AlarmManager 触发时重新启动 MQTT 服务的广播接收器。
 * 通过定期发送闹钟（setExactAndAllowWhileIdle），在极端系统回收或杀掉服务的情况下能够自动恢复。
 */
class ServiceRestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null) return
        Log.i("ServiceRestartReceiver", "Alarm received, restarting MQTT service")
        MqttService.startService(context)
    }
}
