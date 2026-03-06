# 设备定位追踪系统

## What This Is

一款基于MQTT的安卓定位追踪应用。客户端定期上传本机位置到MQTT服务器，控制端可以实时查看所有客户端在地图上的位置，并可下发指令主动获取指定客户端的位置。

## Core Value

让控制端用户能够实时追踪多个客户端设备的位置。

## Requirements

### Validated

(None yet — ship to validate)

### Active

- [ ] 客户端：获取本机GPS位置
- [ ] 客户端：MQTT连接并上传位置信息
- [ ] 客户端：定时上报位置（1分钟间隔）
- [ ] 控制端：用户注册/登录
- [ ] 控制端：地图显示客户端位置
- [ ] 控制端：接收MQTT位置信息
- [ ] 控制端：下发指令获取指定客户端位置

### Out of Scope

- 历史轨迹存储和查看
- 离线消息（MQTT持久化）
- 消息加密

## Context

- 纯安卓项目，客户端和控制端都是Android APP
- 使用MQTT协议进行双向通信
- 地图使用高德地图SDK（国内适配好）

## Constraints

- **MQTT服务器**: 用户自备或使用公共MQTT测试服务器
- **地图SDK**: 高德地图（免费额度足够）
- **目标SDK**: Android 10+ (API 29+)

## Key Decisions

| Decision | Rationale | Outcome |
|----------|-----------|---------|
| MQTT协议 | 轻量级双向通信，适合IoT场景 | — Pending |
| 高德地图 | 国内生态好，免费额度充足 | — Pending |
| 简单登录 | MVP阶段账号密码即可 | — Pending |
| MQTT服务器 | 192.168.1.6:1883, 用户: antony | — Pending |
| Topic前缀 | devices/ | — Pending |

---
*Last updated: 2026-03-06 after initialization*
