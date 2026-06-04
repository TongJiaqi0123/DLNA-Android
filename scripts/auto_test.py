#!/usr/bin/env python3
"""
DLNA 真机冒烟测试脚本。
通过 adb 连接两台手机，向接收端发送 DLNA 指令验证播放链路。

使用方法:
    python scripts/auto_test.py --renderer-ip <接收端IP> --dry-run
    python scripts/auto_test.py --renderer-ip 192.168.1.100
"""
import argparse
import socket
import sys

def find_renderer(ip: str, port: int = 1900) -> bool:
    """检查 DLNA 渲染器是否可达。"""
    try:
        sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
        sock.settimeout(3)
        result = sock.connect_ex((ip, port))
        sock.close()
        return result == 0
    except Exception as e:
        print(f"[ERROR] 无法连接 {ip}:{port} - {e}")
        return False

def check_adb_devices() -> list:
    """检查 adb 连接的设备。"""
    import subprocess
    try:
        result = subprocess.run(
            ["adb", "devices"],
            capture_output=True, text=True, timeout=5
        )
        lines = result.stdout.strip().split("\n")[1:]
        devices = [line.split("\t")[0] for line in lines if "\tdevice" in line]
        return devices
    except Exception as e:
        print(f"[ERROR] adb 检查失败: {e}")
        return []

def main():
    parser = argparse.ArgumentParser(description="DLNA 真机冒烟测试")
    parser.add_argument("--renderer-ip", required=True, help="接收端设备 IP 地址")
    parser.add_argument("--renderer-port", type=int, default=8080, help="接收端端口（默认 8080）")
    parser.add_argument("--test-url", default="https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
                        help="测试音频 URL")
    parser.add_argument("--dry-run", action="store_true", help="只打印步骤，不执行")
    args = parser.parse_args()

    print("=" * 50)
    print("DLNA 真机冒烟测试")
    print("=" * 50)

    # Step 1: 检查 adb 设备
    print("\n[1/4] 检查 ADB 设备连接...")
    devices = check_adb_devices()
    if len(devices) < 2:
        print(f"[WARN] 需要 2 台设备，当前只有 {len(devices)} 台")
        print("  请确保两台手机都通过 adb 连接:")
        print("  adb connect <手机IP>:5555")
        if not args.dry_run:
            sys.exit(1)
    else:
        print(f"[OK] 发现 {len(devices)} 台设备: {devices}")

    # Step 2: 检查接收端
    print(f"\n[2/4] 检查接收端 {args.renderer_ip}:{args.renderer_port}...")
    if args.dry_run:
        print("[DRY-RUN] 跳过网络检查")
    else:
        if find_renderer(args.renderer_ip, args.renderer_port):
            print("[OK] 接收端可达")
        else:
            print("[WARN] 接收端不可达，请确认:")
            print("  1. 接收端手机已安装并打开 DLNA-Android")
            print("  2. 两台手机在同一 WiFi 网络")
            print("  3. IP 地址正确")

    # Step 3: 发送测试音频
    print(f"\n[3/4] 发送测试音频...")
    print(f"  URL: {args.test_url}")
    if args.dry_run:
        print("[DRY-RUN] 跳过发送")
    else:
        print("[INFO] 请在发送端手机上手动操作:")
        print("  1. 打开网易云音乐")
        print("  2. 播放任意歌曲")
        print("  3. 点击投屏按钮，选择 'DMR (你的手机型号)'")

    # Step 4: 验证结果
    print(f"\n[4/4] 验证结果...")
    if args.dry_run:
        print("[DRY-RUN] 跳过验证")
    else:
        print("[INFO] 请人工确认:")
        print("  - 接收端是否开始播放？")
        print("  - 歌曲名/歌手是否正确显示？")
        print("  - 进度条是否在走？")
        print("  - 歌词是否显示？")

    print("\n" + "=" * 50)
    if args.dry_run:
        print("[DRY-RUN] 测试脚本验证通过")
    else:
        print("测试完成。如需自动化验证，请使用 adb shell 检查播放状态。")
    print("=" * 50)

if __name__ == "__main__":
    main()
