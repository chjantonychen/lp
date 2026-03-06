# Domain Pitfalls

**Domain:** Android MQTT 定位追踪应用
**Researched:** 2026-03-06

## Critical Pitfalls

致命错误，导致重写或重大问题。

### 1. 后台位置更新被系统限制

**What goes wrong:** Android 8+后台位置更新被严格限制，应用进入后台后GPS停止更新

**Why it happens:** Google为了省电和隐私，限制了后台应用的位置获取能力

**Consequences:** 客户端在后台时不再上报位置，控制端看不到移动

**Prevention:**
- 使用Foreground Service并显示持续通知
- 使用WorkManager进行周期性任务
- 在AndroidManifest声明FOREGROUND_SERVICE_LOCATION权限

**Detection:**
- 检查应用在后台时是否还收到位置更新
- 测试多品牌手机的兼容性（华为、小米的省电策略更严格）

### 2. MQTT连接在后台被杀死

**What goes wrong:** 系统杀死后台MQTT连接，导致消息丢失

**Why it happens:** 内存不足时系统优先杀死后台进程

**Consequences:**
- 控制端收不到位置更新
- 客户端收不到控制命令

**Prevention:**
- 使用Foreground Service保持进程存活
- 实现断线重连机制
- 设置合理的keepAlive间隔

**Detection:**
- 监控MQTT连接状态
- 记录连接断开时间

### 3. GPS定位精度不足

**What goes wrong:** 定位误差几十米甚至几百米

**Why it happens:**
- 室内无法获取GPS
- 首次定位需要较长时间（TTFF）
- 低精度传感器

**Consequences:** 地图上显示的位置与实际位置偏差大

**Prevention:**
- 融合WiFi定位和基站定位
- 等待GPS稳定后再上报
- 使用高德定位SDK的混合定位

**Detection:**
- 记录location.getAccuracy()
- 过滤精度>100米的数据

## Moderate Pitfalls

中等错误，影响功能但可以修复。

### 4. 电量消耗过快

**What goes wrong:** 应用导致手机电量快速下降

**Why it happens:**
- 频繁获取GPS位置
- 频繁建立MQTT连接
- CPU唤醒过于频繁

**Consequences:** 用户卸载应用

**Prevention:**
- 设置合理的定位间隔（1分钟）
- 使用被动位置更新
- 优化MQTT心跳间隔

### 5. 地图标记不刷新

**What goes wrong:** 控制端地图上的设备位置不更新

**Why it happens:**
- MQTT消息未正确接收
- 地图标记对象未更新
- 坐标系转换错误

**Prevention:**
- 检查MQTT订阅主题是否正确
- 使用Marker.setPosition()更新位置
- 确认使用相同的坐标系（WGS84）

### 6. 应用崩溃无日志

**What goes wrong:** 生产环境崩溃但无法复现

**Prevention:**
- 集成Crashlytics或类似工具
- 记录关键操作日志
- MQTT连接状态变化时记录

## Minor Pitfalls

小问题，影响开发效率。

### 7. MQTT主题设计混乱

**What goes wrong:** 消息不知道发给谁或从谁接收

**Prevention:**
- 统一Topic命名规范：`devices/{clientId}/xxx`
- 客户端使用动态clientId

### 8. 地图不显示

**What goes wrong:** 高德地图显示空白

**Prevention:**
- 确认API Key正确配置
- 检查Manifest中的权限声明
- 确认使用的是发布版Key还是调试版Key

### 9. 中文乱码

**What goes wrong:** MQTT消息中文显示乱码

**Prevention:**
- 统一使用UTF-8编码
- 避免使用本地编码

## Phase-Specific Warnings

| Phase Topic | Likely Pitfall | Mitigation |
|-------------|---------------|------------|
| 客户端开发 | 后台位置更新被限制 | 使用Foreground Service |
| 控制端开发 | 地图不显示 | 检查API Key和权限 |
| MQTT集成 | 连接不稳定 | 实现断线重连 |
| 测试 | 兼容性 | 测试多品牌手机 |

## Sources

- [Android后台位置限制](https://developer.android.com/about/versions/oreo/background-location-limits)
- [高德地图错误排查](https://lbs.amap.com/faq/common/error-code)
- [MQTT最佳实践](https://www.hivemq.com/blog/mqtt-essentials/)
