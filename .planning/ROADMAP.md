# Roadmap: 设备定位追踪系统

**Created:** 2026-03-06
**Depth:** Comprehensive

## Phase Overview

| # | Phase | Goal | Requirements | Success Criteria |
|---|-------|------|--------------|------------------|
| 1 | MQTT基础通信 | 搭建MQTT通信框架，实现消息收发 | MQTT-01, MQTT-02, MQTT-03, MQTT-04, MQTT-05, CMQ-01, CMQ-02, CMQ-03, CMQ-04 | 9 |
| 2 | 客户端定位 | 实现GPS获取和定时上报 | LOCA-01, LOCA-02, LOCA-03, TASK-01, TASK-02, TASK-03 | 6 |
| 3 | 控制端地图 | 地图显示设备位置 | MAP-01, MAP-02, MAP-03, MAP-04 | 4 |
| 4 | 用户系统 | 登录注册和设备管理 | AUTH-01, AUTH-02, AUTH-03, AUTH-04, DEV-01, DEV-02, DEV-03, DEV-04 | 8 |

**Total:** 4 phases | 27 requirements | All v1 requirements covered ✓

---

## Phase 1: MQTT基础通信

**Goal:** 搭建MQTT通信框架，实现客户端和控制端之间的消息收发

**Requirements:**
- MQTT-01: 客户端可以连接到MQTT服务器
- MQTT-02: 客户端可以在连接断开后自动重连
- MQTT-03: 客户端可以订阅主题接收控制命令
- MQTT-04: 客户端可以发布位置消息到指定主题
- MQTT-05: 客户端可以发布状态消息（在线/离线）
- CMQ-01: 控制端可以连接MQTT服务器
- CMQ-02: 控制端可以订阅所有设备的位置主题
- CMQ-03: 控制端可以接收并解析位置消息
- CMQ-04: 控制端可以向指定设备下发获取位置命令

**Success Criteria:**
1. 客户端能够连接到MQTT服务器并保持连接
2. 控制端能够订阅所有设备位置主题
3. 客户端发布的位置消息能被控制端接收
4. 控制端下发的命令能被客户端接收
5. 断线后能够自动重连
6. 消息使用JSON格式，包含必要字段
7. Topic命名规范：`devices/{deviceId}/location` 和 `devices/{deviceId}/command`
8. 实现设备状态消息（在线/离线）
9. 实现命令消息（立即上报位置）

---

## Phase 2: 客户端定位

**Goal:** 实现GPS获取和定时上报功能

**Requirements:**
- LOCA-01: 客户端可以获取当前GPS位置（经纬度）
- LOCA-02: 客户端可以获取位置精度信息
- LOCA-03: 客户端可以获取电池电量信息
- TASK-01: 客户端可以定时（1分钟间隔）自动上报位置
- TASK-02: 客户端使用Foreground Service保证后台运行
- TASK-03: 客户端在收到控制命令时可以立即上报位置

**Success Criteria:**
1. 应用能够请求位置权限
2. 能够获取当前GPS位置（经纬度）
3. 位置信息包含精度和电池电量
4. 定时上报间隔可配置（默认1分钟）
5. 使用Foreground Service在后台持续运行
6. 收到控制命令时立即触发一次上报
7. 应用进入后台时仍然能够上报位置
8. 优化电量消耗，避免频繁唤醒

---

## Phase 3: 控制端地图

**Goal:** 地图显示设备位置

**Requirements:**
- MAP-01: 控制端可以显示地图（高德地图）
- MAP-02: 控制端可以在地图上显示所有客户端位置
- MAP-03: 控制端可以点击设备标记查看详情
- MAP-04: 控制端可以刷新设备位置

**Success Criteria:**
1. 集成高德地图SDK并显示地图
2. 能够正确配置API Key
3. 在地图上显示所有在线设备的位置标记
4. 设备位置更新时标记自动移动
5. 点击标记显示设备详情（ID、最后更新时间、电池）
6. 支持手动刷新按钮
7. 显示设备在线/离线状态
8. 首次打开自动定位到设备位置

---

## Phase 4: 用户系统

**Goal:** 登录注册和设备管理

**Requirements:**
- AUTH-01: 用户可以注册账号（设置用户名和密码）
- AUTH-02: 用户可以登录账号
- AUTH-03: 用户登录后Token保存在本地
- AUTH-04: 用户可以退出登录
- DEV-01: 控制端可以显示已绑定设备列表
- DEV-02: 控制端可以添加新设备（输入设备ID）
- DEV-03: 控制端可以移除设备
- DEV-04: 控制端可以查看设备在线状态

**Success Criteria:**
1. 用户注册界面（用户名、密码、确认密码）
2. 用户登录界面
3. 登录成功后保存Token到SharedPreferences
4. 退出登录清除Token
5. 未登录时跳转到登录页
6. 设备列表显示所有已添加设备
7. 添加设备（输入设备ID）
8. 删除设备（长按或滑动删除）
9. 显示设备在线状态（绿色/灰色标记）

---

## Phase Dependencies

```
Phase 1 (MQTT基础)
    ↓
Phase 2 (客户端定位) - 依赖Phase 1的MQTT框架
    ↓
Phase 3 (控制端地图) - 独立，可与Phase 2并行
    ↓
Phase 4 (用户系统) - 独立，但需要确保MQTT连接使用用户Token
```

---

## Notes

- MVP阶段用户系统使用本地存储，不需要后端服务器
- MQTT服务器可以使用公共测试服务器（如iot.eclipse.org）或自建EMQX
- 所有阶段都需要考虑电量优化
- 测试需要在真实设备上进行，特别是后台运行
