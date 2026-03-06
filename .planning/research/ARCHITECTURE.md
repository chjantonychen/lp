# Architecture Patterns

**Domain:** Android MQTT 定位追踪应用
**Researched:** 2026-03-06

## Recommended Architecture

### 整体架构

```
┌─────────────────┐      MQTT       ┌─────────────────┐
│   客户端APP     │ ◄──────────────► │   MQTT服务器    │
│                 │                 │   (EMQX等)     │
│  - GPS定位      │                 └────────┬────────┘
│  - MQTT发布     │                          │
│  - MQTT订阅     │      HTTP (可选)         │
│                 │ ◄──────────────► ┌────────┴────────┐
└─────────────────┘                 │   控制端APP     │
                                    │                 │
                                    │  - 地图显示      │
                                    │  - 设备列表     │
                                    │  - MQTT接收     │
                                    └─────────────────┘
```

**说明：**
- 客户端和控制端通过MQTT服务器中转
- HTTP仅用于用户登录/注册（如果需要后端）
- 可以用公开MQTT测试服务器进行开发

### 客户端架构

```
┌─────────────────────────────────────────┐
│              ClientApp                   │
├─────────────────────────────────────────┤
│  UI Layer                               │
│  - MainActivity (主界面)                │
│  - SettingsActivity (设置)               │
├─────────────────────────────────────────┤
│  Business Layer                         │
│  - LocationManager (位置管理)            │
│  - MqttService (MQTT服务，后台运行)     │
│  - MessageHandler (消息处理)             │
├─────────────────────────────────────────┤
│  Data Layer                             │
│  - LocationRepository (位置数据)         │
│  - PreferencesManager (本地存储)        │
└─────────────────────────────────────────┘
```

### 控制端架构

```
┌─────────────────────────────────────────┐
│              ControlApp                   │
├─────────────────────────────────────────┤
│  UI Layer                               │
│  - MainActivity (地图主界面)            │
│  - DevicesActivity (设备列表)            │
│  - LoginActivity (登录)                 │
├─────────────────────────────────────────┤
│  Business Layer                         │
│  - MapManager (地图管理)                │
│  - MqttService (MQTT服务)               │
│  - DeviceManager (设备管理)              │
├─────────────────────────────────────────┤
│  Data Layer                             │
│  - LocationCache (位置缓存)              │
│  - PreferencesManager (本地存储)         │
└─────────────────────────────────────────┘
```

## Component Boundaries

| Component | Responsibility | Communicates With |
|-----------|---------------|-------------------|
| MqttService | MQTT连接、发布、订阅 | LocationManager, UI |
| LocationManager | GPS定位、位置更新 | MqttService |
| MapManager | 地图显示、标记 | MqttService |
| DeviceManager | 设备列表、状态 | MqttService |
| PreferencesManager | 本地存储 | 各个组件 |

## Data Flow

### 客户端位置上报流程

```
1. LocationManager 获取GPS位置
       ↓
2. 构造JSON消息 (lat, lng, timestamp, battery)
       ↓
3. MqttService.publish("devices/{id}/location", payload)
       ↓
4. MQTT服务器转发给控制端
```

### 控制端接收位置流程

```
1. MqttService 订阅 "devices/+/location"
       ↓
2. 收到消息，解析JSON
       ↓
3. 更新 DeviceManager 中的设备位置
       ↓
4. MapManager 更新地图标记
```

## Patterns to Follow

### 1. Android Service后台运行

**What:** 使用Foreground Service保证MQTT连接在后台存活

**When:** 客户端需要持续上报位置

**Example:**
```kotlin
class MqttService : Service() {
    override fun onStartCommand(): Int {
        val notification = createNotification()
        startForeground(NOTIFICATION_ID, notification)
        // 启动MQTT连接
        return START_STICKY
    }
}
```

### 2. MQTT消息QoS设置

**What:** 根据消息类型选择不同的QoS

**When:** 发布位置消息 vs 控制命令

**Example:**
```kotlin
// 位置消息 - QoS 0 (最多一次，可能丢失)
client.publish(topic, payload, 0, false)

// 控制命令 - QoS 1 (至少一次)
client.publish(topic, payload, 1, false)
```

### 3. 位置缓存防抖动

**What:** 相同位置不重复上报

**When:** GPS精度变化时

**Example:**
```kotlin
fun shouldReport(newLocation: Location): Boolean {
    val last = lastReportedLocation ?: return true
    val distance = last.distanceTo(newLocation)
    return distance > MIN_DISTANCE_THRESHOLD // 例如10米
}
```

## Anti-Patterns to Avoid

### 1. 在主线程做网络操作

**What:** 在UI线程调用MQTT或HTTP

**Why bad:** 阻塞UI，导致ANR

**Instead:** 使用Kotlin Coroutines或RxJava

### 2. 不处理MQTT断连

**What:** 连接断开后不重连

**Why bad:** 应用重启后无法恢复连接

**Instead:** 实现MqttCallback.connectionLost()并自动重连

### 3. 频繁定位请求

**What:** 每次都启动GPS定位

**Why bad:** 耗电，用户体验差

**Instead:** 使用位置更新请求，设置合理的时间/距离间隔

## Scalability Considerations

| Concern | At 100 users | At 10K users | At 1M users |
|---------|--------------|--------------|-------------|
| MQTT负载 | 单服务器足够 | 需要MQTT集群 | 需要分布式MQTT |
| 数据存储 | 本地SQLite | 云数据库 | 分片存储 |
| 地图渲染 | 本地缓存 | CDN加速 | CDN+负载均衡 |

## Sources

- [Android Service文档](https://developer.android.com/guide/components/services)
- [高德地图开发指南](https://lbs.amap.com/api/android-location-sdk/summary)
- [MQTT协议文档](https://mqtt.org/)
