# 客户端开发日志说明

## 概述
为方便开发调试，已在 `ClientApp` 的关键位置添加了详细的日志记录。日志包含：
- 操作流程追踪（INFO/DEBUG 级别）
- 警告信息（WARN 级别）
- 错误信息和异常堆栈（ERROR 级别）

## 查看日志

### 实时查看客户端日志
```bash
# 查看所有客户端日志
adb logcat -s MainActivity MqttService MqttManager LocationHelper

# 查看特定标签的日志
adb logcat -s MqttService:E
adb logcat -s MqttService:W

# 查看所有错误日志
adb logcat *:E ClientApp:V | findstr "MainActivity MqttService MqttManager LocationHelper"

# 清空日志并实时监控
adb logcat -c && adb logcat -s MainActivity MqttService MqttManager LocationHelper

# 将日志保存到文件
adb logcat -s MainActivity MqttService MqttManager LocationHelper > client_debug.log
```

### 主要日志标签

| 标签 | 说明 |
|------|------|
| **MainActivity** | 主界面的所有操作日志 |
| **MqttService** | MQTT 后台服务的日志（位置上报、命令处理等） |
| **MqttManager** | MQTT 连接、发布、订阅的底层日志 |
| **LocationHelper** | GPS 定位相关的日志 |

## 日志级别说明

- **ERROR (E)**: 错误信息，包含异常类型和堆栈跟踪
- **WARN (W)**: 警告信息，表示可能的问题（如权限未授予、未连接等）
- **INFO (I)**: 重要操作（如连接成功、服务启动等）
- **DEBUG (D)**: 详细的调试信息（如位置坐标、消息内容等）

## 典型日志场景

### 1. MQTT 连接流程
```
I/MainActivity: Connecting to MQTT - Server: tcp://192.168.1.6:1883, DeviceId: device001
I/MqttManager: Starting MQTT connection: server=tcp://192.168.1.6:1883, deviceId=device001
I/MqttManager: Successfully connected to MQTT server: tcp://192.168.1.6:1883
I/MqttService: MQTT connection status: true
```

### 2. 位置上报
```
D/MqttService: Getting current location...
D/LocationHelper: Getting current location...
D/LocationHelper: Got last location: lat=39.9042, lng=116.4074, accuracy=10.0m
I/MqttService: Location sent successfully: lat=39.9042, lng=116.4074, accuracy=10.0m, battery=85%
```

### 3. 错误情况
```
E/MqttManager: MQTT connection failed: MqttException - Connection lost, reasonCode=32109
W/MqttService: MQTT not connected, skipping location send
W/MainActivity: Device ID is empty
E/LocationHelper: Failed to get location: SecurityException - Missing location permission
```

## 开发调试建议

1. **连接问题**: 关注 `MqttManager` 和 `MainActivity` 的连接日志
2. **定位问题**: 关注 `LocationHelper` 和 `MqttService` 的位置获取日志
3. **权限问题**: 关注 `MainActivity` 的权限请求日志
4. **网络问题**: 关注 `MqttManager` 的错误日志（reasonCode 可帮助诊断）

## 日志增强详情

### MqttService.kt
- ✅ `getBatteryLevel()`: 添加电池电量获取的详细日志和异常堆栈
- ✅ `startLocationReporting()`: 添加位置上报循环的错误处理日志
- ✅ `sendLocationOnce()`: 增强位置发送的日志和空值检查
- ✅ `handleCommand()`: 添加命令处理的详细日志和参数验证
- ✅ `onCreate/onStartCommand/onDestroy`: 添加服务生命周期的详细日志

### MainActivity.kt
- ✅ `onCreate()`: 添加初始化流程的错误处理日志
- ✅ `initViews()`: 添加视图初始化的异常日志
- ✅ `saveSettings()`: 添加设置保存的验证日志和错误处理
- ✅ `connectMqtt()`: 增强连接过程的详细日志和错误处理
- ✅ `disconnectMqtt()`: 添加断开连接的日志
- ✅ `sendLocation()`: 增强手动发送位置的日志和错误处理
- ✅ `onDestroy()`: 添加销毁日志

### LocationHelper.kt
- ✅ `init`: 添加初始化日志
- ✅ `getCurrentLocation()`: 增强位置获取的日志和异常堆栈
- ✅ `startLocationUpdates()`: 添加位置更新的详细日志和异常堆栈
- ✅ `stopLocationUpdates()`: 添加停止位置更新的异常处理

### MqttManager.kt
- ✅ `connect()`: 增强连接过程的详细日志和异常堆栈（含 reasonCode）
- ✅ `disconnect()`: 添加断开连接的日志和异常堆栈
- ✅ `subscribeToCommands()`: 增强订阅的日志和异常堆栈
- ✅ `publish()`: 增强发布的日志和异常堆栈
- ✅ `publishLocation()`: 添加位置发布的日志
- ✅ `publishStatus()`: 添加状态发布的日志

## 日志使用示例

### 检查连接状态
```bash
adb logcat -s MqttManager MqttService | findstr "connect"
```

### 查看所有错误
```bash
adb logcat -s MainActivity:E MqttService:E MqttManager:E LocationHelper:E
```

### 监控位置上报
```bash
adb logcat -s MqttService | findstr "Location"
```

### 查看完整的 MQTT 消息流
```bash
adb logcat -s MqttManager
```

---

**注意**: 生产发布时，可以通过 ProGuard/R8 配置移除 DEBUG 日志以减小 APK 体积和提升性能。
