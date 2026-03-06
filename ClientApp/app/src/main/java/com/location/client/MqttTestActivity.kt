package com.location.client

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.location.client.util.LogManager

class MqttTestActivity : AppCompatActivity() {
    private lateinit var etServer: EditText
    private lateinit var etDeviceId: EditText
    private lateinit var btnTest: Button
    private lateinit var mqttManager: MqttManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_mqtt_test)

        etServer = findViewById(R.id.etServer)
        etDeviceId = findViewById(R.id.etDeviceId)
        btnTest = findViewById(R.id.btnTest)

        // 使用默认用户名/密码（可自行修改）
        mqttManager = MqttManager.getInstance(this)

        btnTest.setOnClickListener {
            val server = etServer.text.toString().trim()
            val deviceId = etDeviceId.text.toString().trim()
            if (server.isEmpty() || deviceId.isEmpty()) {
                Toast.makeText(this, "请填写服务器和设备ID", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            // 配置
            mqttManager.configure(
                serverUri = server,
                deviceId = deviceId,
                username = "ca",
                password = "ca8671671"
            )
            // 设置回调
            mqttManager.onConnectionStatusChanged = { connected ->
                runOnUiThread {
                    if (connected) {
                        Toast.makeText(this, "MQTT 连接成功", Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(this, "MQTT 连接失败", Toast.LENGTH_LONG).show()
                    }
                }
            }
            // 发起连接
            LogManager.i(TAG, "Testing MQTT connection to $server with ID $deviceId")
            mqttManager.connect()
        }
    }

    companion object {
        private const val TAG = "MqttTestActivity"
    }
}
