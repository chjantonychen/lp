# Technology Stack

**Project:** 设备定位追踪系统
**Researched:** 2026-03-06

## Recommended Stack

### Core Framework
| Technology | Version | Purpose | Why |
|------------|---------|---------|-----|
| Android SDK | API 29+ | 基础平台 | 目标Android 10+ |
| Kotlin | 1.9.x | 开发语言 | 现代Android开发标准 |
| Gradle | 8.x | 构建工具 | AGP 8.x要求 |

### MQTT Client
| Library | Version | Purpose | Why |
|---------|---------|---------|-----|
| Eclipse Paho MQTT Android | 1.3.x | MQTT通信 | 最流行的Android MQTT库，支持Android Service后台运行 |
| Eclipse Paho MQTTv5 | 2.0.x | MQTT v5支持 | 如果服务器支持MQTT 5.0 |

### Location
| Library | Version | Purpose | Why |
|---------|---------|---------|-----|
| Android Location API | 内置 | GPS定位 | 原生API，稳定可靠 |
| Google Play Services Location | 21.x | 高精度定位 | 融合GPS和网络定位 |

### Maps
| Library | Version | Purpose | Why |
|---------|---------|---------|-----|
| 高德地图SDK | 5.x | 地图显示 | 国内生态好，免费额度充足 |
| 高德定位SDK | 8.x | 定位服务 | 与高德地图集成好 |

### Authentication
| Library | Version | Purpose | Why |
|---------|---------|---------|-----|
| Retrofit | 2.9.x | HTTP请求 | 登录API调用 |
| OkHttp | 4.12.x | HTTP客户端 | 网络层 |
| Gson | 2.10.x | JSON解析 | 数据序列化 |
| SharedPreferences | 内置 | 本地存储 | Token/用户信息存储 |

### Architecture
| Library | Version | Purpose | Why |
|---------|---------|---------|-----|
| AndroidX Core KTX | 1.12.x | Kotlin扩展 | 现代Android基础 |
| Lifecycle | 2.7.x | 生命周期 | ViewModel, LiveData |
| Coroutines | 1.7.x | 异步编程 | 简化异步逻辑 |
| Hilt | 2.48 | 依赖注入 | 简化依赖管理 |

### MQTT消息格式
| Format | Purpose | Why |
|--------|---------|-----|
| JSON | 消息载荷 | 易于解析和扩展 |

## MQTT Topic设计

```
客户端发布 (Client → Server):
  devices/{clientId}/location     - 位置信息
  devices/{clientId}/status       - 状态信息

客户端订阅 (Client ← Server):
  devices/{clientId}/command      - 控制命令
  devices/{clientId}/config       - 配置更新
```

## 消息载荷示例

**位置上报:**
```json
{
  "type": "location",
  "clientId": "device001",
  "timestamp": 1709700000000,
  "latitude": 39.9042,
  "longitude": 116.4074,
  "accuracy": 10.0,
  "battery": 85
}
```

**控制命令:**
```json
{
  "type": "command",
  "command": "get_location",
  "timestamp": 1709700000000
}
```

## Alternatives Considered

| Category | Recommended | Alternative | Why Not |
|----------|-------------|-------------|---------|
| MQTT库 | Paho Android | Emqx MQTT Android | Paho更成熟，文档更完善 |
| 地图 | 高德 | 百度地图 | 高德开发体验更好 |
| 地图 | 高德 | Google Maps | 国内使用需要VPN |
| 定位 | Android原生 | 第三方定位SDK | 原生足够，无需额外依赖 |

## Sources

- [Eclipse Paho Java Client](https://www.eclipse.org/paho/) - MQTT客户端
- [高德开放平台](https://lbs.amap.com/) - 地图和定位SDK
- [Android Location API](https://developer.android.com/guide/topics/location) - 官方定位文档
