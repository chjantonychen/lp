#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
MQTT 连接测试脚本（支持 TCP 与 WebSocket）

使用示例:
    python mqtt_connect_test.py \
        --host test.mosquitto.org \
        --port 1883 \
        --client-id demo_test \
        --test-topic test/demo \
        --test-payload "hello from Python"

如果 broker 只提供 WebSocket，请加上 --use-ws 并确保 --host 使用 ws:// 或 wss:// 前缀。
"""

import argparse, sys, time
import paho.mqtt.client as mqtt

# ----------------------------------------------------------------------
# 回调函数
# ----------------------------------------------------------------------
def on_connect(client, userdata, flags, rc):
    if rc == 0:
        print("[INFO] ✅ 连接成功 (rc=0)")
        client.connected_flag = True
    else:
        print(f"[ERROR] ❌ 连接失败 (rc={rc})")
        client.connected_flag = False
        err_desc = {
            1: "不被接受的协议版本",
            2: "标识符被拒绝",
            3: "服务器不可用",
            4: "用户名/密码错误",
            5: "未授权",
        }
        print("       说明:", err_desc.get(rc, "未知错误"))

def on_disconnect(client, userdata, rc):
    if rc == 0:
        print("[INFO] 🔌 正常断开连接")
    else:
        print(f"[WARN] ⚠️ 断开异常 (rc={rc})")

def on_message(client, userdata, msg):
    print(f"[MESSAGE] 主题: {msg.topic} | QoS: {msg.qos} | 负载: {msg.payload.decode(errors='ignore')}")
    client.message_received = True

# ----------------------------------------------------------------------
# 主函数
# ----------------------------------------------------------------------
def main():
    parser = argparse.ArgumentParser(description="MQTT 连接快速测试")
    parser.add_argument("--host", required=True, help="MQTT 服务器主机名或 IP")
    parser.add_argument("--port", type=int, default=1883, help="端口号 (默认 1883)" )
    parser.add_argument("--client-id", default=f"mqtt_test_{int(time.time())}", help="客户端 ID (必须唯一)")
    parser.add_argument("--username", help="用户名（如需要）")
    parser.add_argument("--password", help="密码（如需要）")
    parser.add_argument("--use-ws", action="store_true", help="使用 WebSocket 方式连接")
    parser.add_argument("--test-topic", help="若填写，将订阅并向此主题发布测试消息")
    parser.add_argument("--test-payload", default="hello from Python", help="发布到 test-topic 的消息内容")
    parser.add_argument("--keep-alive", type=int, default=60, help="心跳保活间隔（秒）")
    parser.add_argument("--timeout", type=int, default=10, help="连接等待超时（秒）")
    args = parser.parse_args()

    # 创建 client
    if args.use_ws:
        client = mqtt.Client(client_id=args.client_id, transport="websockets")
    else:
        client = mqtt.Client(client_id=args.client_id)

    if args.username:
        client.username_pw_set(args.username, args.password or "")

    client.on_connect = on_connect
    client.on_disconnect = on_disconnect
    client.on_message = on_message

    print("[INFO] 正在尝试连接 …")
    try:
        client.connect(host=args.host, port=args.port, keepalive=args.keep_alive)
    except Exception as e:
        print(f"[ERROR] 连接阶段异常: {e}")
        sys.exit(1)

    client.loop_start()
    # 等待连接完成或超时
    elapsed = 0.0
    while not getattr(client, "connected_flag", False) and elapsed < args.timeout:
        time.sleep(0.1)
        elapsed += 0.1
    if not getattr(client, "connected_flag", False):
        print("[ERROR] 连接超时或失败，退出")
        client.loop_stop()
        sys.exit(1)

    # 若提供 test-topic，则进行订阅/发布验证
    if args.test_topic:
        client.subscribe(args.test_topic, qos=1)
        print(f"[INFO] 已订阅主题: {args.test_topic}")
        time.sleep(0.3)  # 给服务器一点时间确认订阅
        client.publish(args.test_topic, payload=args.test_payload, qos=1)
        print(f"[INFO] 已向 {args.test_topic} 发布测试消息: {args.test_payload!r}")
        client.message_received = False
        wait = 0.0
        while not client.message_received and wait < 5:
            time.sleep(0.1)
            wait += 0.1
        if client.message_received:
            print("[SUCCESS] ✅ 消息收发成功！")
        else:
            print("[WARN] ⚠️ 未收到回显，可能是 broker 不回环或订阅失败")

    # 断开并清理
    client.disconnect()
    client.loop_stop()
    print("[INFO] 测试结束，已正常退出")

if __name__ == "__main__":
    main()
