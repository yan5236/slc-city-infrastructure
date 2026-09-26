"""按已获授权的 EULA 运行独立测试服务端，验证世界启动后正常发送 stop。"""
import argparse
import json
import re
import subprocess
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def run_server(target_id, timeout):
    """在目标独立目录初始化本机测试配置，验证入口、世界启动与正常退出。"""
    targets = {item["id"] for item in json.loads((ROOT / "targets.json").read_text(encoding="utf-8-sig"))}
    if target_id not in targets:
        raise ValueError("未知目标：" + target_id)
    run_dir = ROOT / "versions" / target_id / "run" / "server"
    run_dir.mkdir(parents=True, exist_ok=True)
    eula = run_dir / "eula.txt"
    if not eula.exists() or "eula=true" not in eula.read_text(encoding="utf-8").splitlines():
        raise RuntimeError("请先确认 Minecraft EULA，并在独立运行目录的 eula.txt 中记录同意。")
    properties = run_dir / "server.properties"
    settings = properties.read_text(encoding="utf-8").splitlines() if properties.exists() else []
    overrides = {"server-ip": "127.0.0.1", "server-port": "0", "level-name": "skeleton-smoke",
                 "view-distance": "2", "simulation-distance": "2", "max-players": "1",
                 "level-type": "minecraft:normal", "generate-structures": "false", "online-mode": "true"}
    settings = [line for line in settings if line.split("=", 1)[0] not in overrides]
    settings.extend(f"{key}={value}" for key, value in overrides.items())
    properties.write_text("\n".join(settings) + "\n", encoding="utf-8")
    log_path = ROOT / ".local" / f"server-{target_id}.log"
    started = time.time()
    with log_path.open("w", encoding="utf-8") as output:
        process = subprocess.Popen(
            ["powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File",
             str(ROOT / "tools" / "gradle.ps1"), f":{target_id}:runServer", "--no-daemon", "--console=plain"],
            cwd=ROOT, stdin=subprocess.PIPE, stdout=output, stderr=subprocess.STDOUT,
            creationflags=subprocess.CREATE_NO_WINDOW,
        )
        try:
            while time.time() - started < timeout:
                text = log_path.read_text(encoding="utf-8", errors="replace")
                if re.search(r"(?:- slcatcityfacilities\s+[0-9]|[0-9]\.[0-9]\.[0-9] \(slcatcityfacilities\))", text) and "Done (" in text:
                    assert "environment=client" not in text, "独立服务端错误加载了客户端入口"
                    process.stdin.write(b"stop\n")
                    process.stdin.flush()
                    process.wait(timeout=60)
                    text = log_path.read_text(encoding="utf-8", errors="replace")
                    if process.returncode != 0 or "BUILD SUCCESSFUL" not in text:
                        raise RuntimeError(f"服务端退出失败，检查 {log_path}")
                    print(f"PASS {target_id}: common entry, world ready, clean stop; log={log_path}", flush=True)
                    return
                if process.poll() is not None:
                    raise RuntimeError(f"服务端提前退出（{process.returncode}），检查 {log_path}")
                time.sleep(2)
            raise TimeoutError(f"服务端未在 {timeout} 秒内准备完成，检查 {log_path}")
        finally:
            if process.poll() is None:
                subprocess.run(["taskkill", "/PID", str(process.pid), "/T", "/F"],
                               stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, check=False)
                process.wait(timeout=30)


def main():
    """接受单目标与超时；命令只用于用户已同意的隔离服务端启动验证。"""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("target")
    parser.add_argument("--timeout", type=int, default=600)
    args = parser.parse_args()
    run_server(args.target, args.timeout)


if __name__ == "__main__":
    main()
