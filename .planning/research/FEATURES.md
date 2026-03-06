# Feature Landscape

**Domain:** Android MQTT 定位追踪应用
**Researched:** 2026-03-06

## Table Stakes

基础功能，用户期望的核心功能，缺失则产品不完整。

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| 客户端GPS定位 | 应用核心功能 | Medium | 需要处理权限和精度 |
| MQTT连接管理 | 通信基础 | Medium | 断线重连、心跳保活 |
| 位置定时上报 | 核心功能 | Low | 1分钟间隔 |
| 控制端地图显示 | 核心功能 | Medium | 高德地图集成 |
| 用户注册/登录 | 身份验证 | Low | 简单账号密码 |
| 设备列表管理 | 多设备支持 | Low | 显示所有绑定设备 |

## Differentiators

差异化功能，不是必需的但有竞争力。

| Feature | Value Proposition | Complexity | Notes |
|---------|-------------------|------------|-------|
| 历史轨迹 | 查看设备移动历史 | High | 需要数据存储 |
| 电子围栏 | 进入/离开区域提醒 | High | 复杂几何计算 |
| 离线消息 | 设备离线时消息不丢失 | Medium | MQTT持久化 |
| 设备主动请求 | 客户端可主动上报位置 | Low | 扩展功能 |
| 批量指令 | 一次性下发命令给多个设备 | Low | 提高效率 |

## Anti-Features

明确不构建的功能。

| Anti-Feature | Why Avoid | What to Do Instead |
|--------------|-----------|-------------------|
| 实时视频监控 | 超出定位应用范围，复杂度极高 | 单独应用 |
| 语音通话 | 不是定位追踪的核心需求 | 保持专注 |
| 消息加密 | MVP阶段增加不必要的复杂度 | 后期考虑 |
| 多平台控制端 | Web/iOS增加开发量 | 先做Android |

## Feature Dependencies

```
用户登录
  ↓
设备绑定 ← 设备列表
  ↓
地图显示 ← 位置接收
  ↓
位置更新 ← MQTT消息
```

## MVP Recommendation

优先级排序：

1. **客户端定位 + MQTT上报** - 核心中的核心
2. **控制端地图显示** - 展示位置
3. **用户登录** - 身份验证
4. **设备管理** - 多设备支持

延迟：
- 历史轨迹 - 需要后端存储，MVP只做实时
- 电子围栏 - 复杂，V2考虑

## Sources

- [高德地图SDK文档](https://lbs.amap.com/)
- [Eclipse Paho MQTT](https://www.eclipse.org/paho/)
- 竞品分析：各种定位追踪APP
