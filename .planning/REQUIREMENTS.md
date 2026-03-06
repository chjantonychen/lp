# Requirements: 设备定位追踪系统

**Defined:** 2026-03-06
**Core Value:** 让控制端用户能够实时追踪多个客户端设备的位置

## v1 Requirements

### 客户端 - Location

- [ ] **LOCA-01**: 客户端可以获取当前GPS位置（经纬度）
- [ ] **LOCA-02**: 客户端可以获取位置精度信息
- [ ] **LOCA-03**: 客户端可以获取电池电量信息

### 客户端 - MQTT通信

- [ ] **MQTT-01**: 客户端可以连接到MQTT服务器
- [ ] **MQTT-02**: 客户端可以在连接断开后自动重连
- [ ] **MQTT-03**: 客户端可以订阅主题接收控制命令
- [ ] **MQTT-04**: 客户端可以发布位置消息到指定主题
- [ ] **MQTT-05**: 客户端可以发布状态消息（在线/离线）

### 客户端 - 定时任务

- [ ] **TASK-01**: 客户端可以定时（1分钟间隔）自动上报位置
- [ ] **TASK-02**: 客户端使用Foreground Service保证后台运行
- [ ] **TASK-03**: 客户端在收到控制命令时可以立即上报位置

### 控制端 - 用户认证

- [ ] **AUTH-01**: 用户可以注册账号（设置用户名和密码）
- [ ] **AUTH-02**: 用户可以登录账号
- [ ] **AUTH-03**: 用户登录后Token保存在本地
- [ ] **AUTH-04**: 用户可以退出登录

### 控制端 - 设备管理

- [ ] **DEV-01**: 控制端可以显示已绑定设备列表
- [ ] **DEV-02**: 控制端可以添加新设备（输入设备ID）
- [ ] **DEV-03**: 控制端可以移除设备
- [ ] **DEV-04**: 控制端可以查看设备在线状态

### 控制端 - 地图显示

- [ ] **MAP-01**: 控制端可以显示地图（高德地图）
- [ ] **MAP-02**: 控制端可以在地图上显示所有客户端位置
- [ ] **MAP-03**: 控制端可以点击设备标记查看详情
- [ ] **MAP-04**: 控制端可以刷新设备位置

### 控制端 - MQTT通信

- [ ] **CMQ-01**: 控制端可以连接MQTT服务器
- [ ] **CMQ-02**: 控制端可以订阅所有设备的位置主题
- [ ] **CMQ-03**: 控制端可以接收并解析位置消息
- [ ] **CMQ-04**: 控制端可以向指定设备下发获取位置命令

## v2 Requirements

### 增强功能

- **HIST-01**: 保存设备历史轨迹
- **HIST-02**: 在地图上显示设备移动轨迹
- **FENCE-01**: 设置电子围栏
- **FENCE-02**: 设备进入/离开围栏时提醒

### 离线消息

- **OFFL-01**: 设备离线时消息不丢失
- **OFFL-02**: 设备重新上线后补发离线期间消息

### 消息加密

- **ENCR-01**: MQTT消息加密传输

## Out of Scope

| Feature | Reason |
|---------|--------|
| 历史轨迹 | MVP阶段只做实时位置，需要后端存储 |
| 电子围栏 | 复杂度高，V2考虑 |
| 离线消息 | MVP阶段不需要，MQTT持久化配置复杂 |
| 消息加密 | MVP阶段增加不必要的复杂度 |
| Web/iOS控制端 | 先专注Android平台 |

## Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| LOCA-01 | Phase 2 | Pending |
| LOCA-02 | Phase 2 | Pending |
| LOCA-03 | Phase 2 | Pending |
| MQTT-01 | Phase 1 | Pending |
| MQTT-02 | Phase 1 | Pending |
| MQTT-03 | Phase 1 | Pending |
| MQTT-04 | Phase 1 | Pending |
| MQTT-05 | Phase 1 | Pending |
| TASK-01 | Phase 2 | Pending |
| TASK-02 | Phase 2 | Pending |
| TASK-03 | Phase 2 | Pending |
| AUTH-01 | Phase 4 | Pending |
| AUTH-02 | Phase 4 | Pending |
| AUTH-03 | Phase 4 | Pending |
| AUTH-04 | Phase 4 | Pending |
| DEV-01 | Phase 4 | Pending |
| DEV-02 | Phase 4 | Pending |
| DEV-03 | Phase 4 | Pending |
| DEV-04 | Phase 4 | Pending |
| MAP-01 | Phase 3 | Pending |
| MAP-02 | Phase 3 | Pending |
| MAP-03 | Phase 3 | Pending |
| MAP-04 | Phase 3 | Pending |
| CMQ-01 | Phase 1 | Pending |
| CMQ-02 | Phase 1 | Pending |
| CMQ-03 | Phase 1 | Pending |
| CMQ-04 | Phase 1 | Pending |

**Coverage:**
- v1 requirements: 27 total
- Mapped to phases: 27
- Unmapped: 0 ✓

---
*Requirements defined: 2026-03-06*
*Last updated: 2026-03-06 after roadmap creation*
