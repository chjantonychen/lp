#!/usr/bin/env python3
# -*- coding: utf-8 -*-

"""
MQTT 连接测试 - GUI 版（Tkinter）

功能：
  • 支持 TCP 与 WebSocket 两种连接方式
  • 输入服务器、端口、客户端 ID、用户名/密码
  • 可选订阅主题并在连接成功后自动发布测试消息
  • 实时日志窗口显示连接状态、错误、收到的消息等
  • 通过按钮手动断开 / 发布

使用示例（直接双击运行后在窗口填写）：
  host: test.mosquitto.org
  port: 1883
  client id: demo_gui
  (不勾选 WebSocket)
  → 点击 “连接”

如果要使用 WebSocket（假设 broker 已开启 ws://localhost:8080/mqtt）:
  host: ws://localhost
  port: 8080
  勾选 “使用 WebSocket”
"""

import argparse
import sys
import time
import threading
import tkinter as tk
from tkinter import ttk, scrolledtext, messagebox

try:
    import paho.mqtt.client as mqtt
except ImportError:
    import tkinter.messagebox as mb
    mb.showerror("Missing Dependency", "paho-mqtt library is not installed. Please run 'pip install paho-mqtt' and restart the application.")
    import sys
    sys.exit(1)


# ----------------------------------------------------------------------
# GUI 主体
# ----------------------------------------------------------------------
class MqttGui(tk.Tk):
    def __init__(self):
        super().__init__()
        self.title("MQTT 连接测试 (Tkinter GUI)")
        self.geometry("620x560")
        self.resizable(False, False)

        # ---------- 变量 ----------
        self.var_host = tk.StringVar(value="test.mosquitto.org")
        self.var_port = tk.IntVar(value=1883)
        self.var_client_id = tk.StringVar(value=f"gui_test_{int(time.time())}")
        self.var_username = tk.StringVar()
        self.var_password = tk.StringVar()
        self.var_use_ws = tk.BooleanVar(value=False)
        self.var_sub_topic = tk.StringVar()
        self.var_pub_topic = tk.StringVar()
        self.var_pub_payload = tk.StringVar(value="hello from GUI")

        # ---------- UI ----------
        self._build_form()
        self._build_log()

        # ---------- MQTT 客户端 ----------
        self.client = None
        self._stop_loop = threading.Event()

    # ------------------------------------------------------------------
    # UI 构建
    # ------------------------------------------------------------------
    def _build_form(self):
        frm = ttk.LabelFrame(self, text="连接参数", padding=10)
        frm.pack(fill="x", padx=10, pady=5)

        # 第 1 行：host / port
        ttk.Label(frm, text="服务器地址:").grid(row=0, column=0, sticky="e")
        ttk.Entry(frm, textvariable=self.var_host, width=30).grid(row=0, column=1, sticky="w")
        ttk.Label(frm, text="端口:").grid(row=0, column=2, sticky="e")
        ttk.Entry(frm, textvariable=self.var_port, width=7).grid(row=0, column=3, sticky="w")

        # 第 2 行：clientId
        ttk.Label(frm, text="客户端 ID:").grid(row=1, column=0, sticky="e")
        ttk.Entry(frm, textvariable=self.var_client_id, width=30).grid(row=1, column=1, sticky="w")

        # 第 3 行：用户名 / 密码
        ttk.Label(frm, text="用户名:").grid(row=2, column=0, sticky="e")
        ttk.Entry(frm, textvariable=self.var_username, width=15).grid(row=2, column=1, sticky="w")
        ttk.Label(frm, text="密码:").grid(row=2, column=2, sticky="e")
        ttk.Entry(frm, textvariable=self.var_password, show="*", width=15).grid(row=2, column=3, sticky="w")

        # 第 4 行：WebSocket 复选框
        ttk.Checkbutton(
            frm, text="使用 WebSocket (ws:// 或 wss://)", variable=self.var_use_ws
        ).grid(row=3, column=0, columnspan=4, sticky="w", pady=4)

        # 第 5 行：订阅主题 / 发布主题 / 消息
        ttk.Label(frm, text="订阅主题:").grid(row=4, column=0, sticky="e")
        ttk.Entry(frm, textvariable=self.var_sub_topic, width=30).grid(row=4, column=1, columnspan=3, sticky="w")
        ttk.Label(frm, text="发布主题:").grid(row=5, column=0, sticky="e")
        ttk.Entry(frm, textvariable=self.var_pub_topic, width=30).grid(row=5, column=1, sticky="w")
        ttk.Label(frm, text="发布内容:").grid(row=5, column=2, sticky="e")
        ttk.Entry(frm, textvariable=self.var_pub_payload, width=20).grid(row=5, column=3, sticky="w")

        # 第 6 行：按钮区
        btn_frame = ttk.Frame(self)
        btn_frame.pack(fill="x", padx=10, pady=5)

        self.btn_connect = ttk.Button(btn_frame, text="连接", command=self.start_connect)
        self.btn_connect.pack(side="left", padx=5)

        self.btn_disconnect = ttk.Button(
            btn_frame, text="断开连接", command=self.disconnect, state="disabled"
        )
        self.btn_disconnect.pack(side="left", padx=5)

        self.btn_publish = ttk.Button(
            btn_frame, text="发布消息", command=self.publish_message, state="disabled"
        )
        self.btn_publish.pack(side="left", padx=5)

    def _build_log(self):
        log_frame = ttk.LabelFrame(self, text="日志/状态", padding=5)
        log_frame.pack(fill="both", expand=True, padx=10, pady=5)

        self.log = scrolledtext.ScrolledText(
            log_frame, height=18, state="disabled", wrap="word"
        )
        self.log.pack(fill="both", expand=True)

    # ------------------------------------------------------------------
    # 日志输出
    # ------------------------------------------------------------------
    def log_msg(self, text, level="info"):
        """在日志框中追加一行，线程安全。"""
        timestamp = time.strftime("%H:%M:%S")
        prefix = {
            "info": f"[{timestamp}] ",
            "warn": f"[{timestamp}] ⚠️ ",
            "error": f"[{timestamp}] ❌ ",
            "msg": f"[{timestamp}] 📩 ",
        }.get(level, f"[{timestamp}] ")

        self.log.configure(state="normal")
        self.log.insert(tk.END, prefix + text + "\n")
        self.log.see(tk.END)
        self.log.configure(state="disabled")

    # ------------------------------------------------------------------
    # MQTT 回调
    # ------------------------------------------------------------------
    def on_connect(self, client, userdata, flags, rc):
        if rc == 0:
            self.log_msg("✅ 连接成功 (rc=0)", "info")
            self.btn_connect.configure(state="disabled")
            self.btn_disconnect.configure(state="normal")
            self.btn_publish.configure(state="normal")
            sub = self.var_sub_topic.get().strip()
            if sub:
                client.subscribe(sub, qos=1)
                self.log_msg(f"🔔 已订阅主题: {sub}", "info")
        else:
            err_desc = {1: "不被接受的协议版本", 2: "标识符被拒绝", 3: "服务器不可用", 4: "用户名/密码错误", 5: "未授权"}
            self.log_msg(
                f"❌ 连接失败 (rc={rc}) - {err_desc.get(rc, '未知错误')}", "error"
            )
            self.btn_connect.configure(state="normal")

    def on_disconnect(self, client, userdata, rc):
        if rc == 0:
            self.log_msg("🔌 正常断开连接", "info")
        else:
            self.log_msg(f"⚠️ 非正常断开 (rc={rc})", "warn")
        self.btn_connect.configure(state="normal")
        self.btn_disconnect.configure(state="disabled")
        self.btn_publish.configure(state="disabled")

    def on_message(self, client, userdata, msg):
        payload = msg.payload.decode(errors="ignore")
        self.log_msg(f"📩 收到主题 [{msg.topic}] (QoS={msg.qos}) => {payload}", "msg")
        client.message_received = True

    # ------------------------------------------------------------------
    # 业务逻辑：连接 / 断开 / 发布
    # ------------------------------------------------------------------
    def start_connect(self):
        """在新线程中创建并连接 MQTT 客户端"""
        if self.client is not None:
            self.log_msg("已经有一个连接实例，先断开后再连接", "warn")
            return

        host = self.var_host.get().strip()
        port = self.var_port.get()
        client_id = self.var_client_id.get().strip() or f"gui_{int(time.time())}"
        username = self.var_username.get().strip() or None
        password = self.var_password.get() or None
        use_ws = self.var_use_ws.get()

        transport = "websockets" if use_ws else "tcp"
        try:
            self.client = mqtt.Client(client_id=client_id, transport=transport)
        except Exception as e:
            self.log_msg(f"创建客户端失败: {e}", "error")
            self.client = None
            return

        if username:
            self.client.username_pw_set(username, password or "")

        self.client.on_connect = self.on_connect
        self.client.on_disconnect = self.on_disconnect
        self.client.on_message = self.on_message

        self._stop_loop.clear()
        threading.Thread(target=self._network_loop, daemon=True).start()

        try:
            self.log_msg(f"尝试连接到 {host}:{port} (transport={transport}) …", "info")
            self.client.connect(host, port, keepalive=60)
        except Exception as e:
            self.log_msg(f"连接阶段异常: {e}", "error")
            self.client = None

    def _network_loop(self):
        """Run the MQTT network loop in a background thread.
        Gracefully exits if the client is not initialized or when the stop flag is set.
        """
        while not self._stop_loop.is_set():
            if not self.client:
                # No client created; exit the loop to avoid AttributeError
                break
            try:
                self.client.loop(timeout=1.0)
            except Exception as e:
                self.log_msg(f"网络循环异常: {e}", "error")
                break

    def disconnect(self):
        if self.client:
            self.log_msg("正在断开…", "info")
            self._stop_loop.set()
            try:
                self.client.disconnect()
            except Exception as e:
                self.log_msg(f"断开异常: {e}", "error")
            finally:
                self.client = None
        else:
            self.log_msg("当前没有连接实例", "warn")

    def publish_message(self):
        if not self.client or not self.client.is_connected():
            self.log_msg("未连接，无法发布", "warn")
            return
        topic = self.var_pub_topic.get().strip()
        payload = self.var_pub_payload.get()
        if not topic:
            self.log_msg("发布主题不能为空", "warn")
            return
        try:
            self.client.publish(topic, payload=payload, qos=1)
            self.log_msg(f"📤 已发布到 [{topic}] => {payload}", "info")
        except Exception as e:
            self.log_msg(f"发布异常: {e}", "error")

    # ------------------------------------------------------------------
    # 窗口关闭时的清理
    # ------------------------------------------------------------------
    def on_closing(self):
        if messagebox.askokcancel("退出", "确认退出并断开 MQTT 连接？"):
            self.disconnect()
            self.destroy()


# ----------------------------------------------------------------------
# 脚本入口
# ----------------------------------------------------------------------
if __name__ == "__main__":
    app = MqttGui()
    app.protocol("WM_DELETE_WINDOW", app.on_closing)
    app.mainloop()
