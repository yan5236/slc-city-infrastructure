"""运行单个真实开发客户端，按日志确认启动并在完成检查后关闭专属进程树。"""
import argparse
import json
import re
import subprocess
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def run_client(target_id, timeout):
    """启动指定目标，等待客户端入口和纹理图集创建；超时或退出均保留原始日志。"""
    target_ids = {item["id"] for item in json.loads((ROOT / "targets.json").read_text(encoding="utf-8-sig"))}
    if target_id not in target_ids:
        raise ValueError("未知目标：" + target_id)
    log_path = ROOT / ".local" / f"client-{target_id}.log"
    game_log = ROOT / "versions" / target_id / "run" / "client" / "logs" / "latest.log"
    started = time.time()
    with log_path.open("w", encoding="utf-8") as output:
        process = subprocess.Popen(
            ["powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File",
             str(ROOT / "tools" / "gradle.ps1"), f":{target_id}:runClient", "--no-daemon", "--console=plain"],
            cwd=ROOT, stdout=output, stderr=subprocess.STDOUT,
            creationflags=subprocess.CREATE_NO_WINDOW,
        )
        try:
            while time.time() - started < timeout:
                text = log_path.read_text(encoding="utf-8", errors="replace")
                if game_log.exists() and game_log.stat().st_mtime >= started:
                    text += game_log.read_text(encoding="utf-8", errors="replace")
                loaded = re.search(r"(?:- slcatcityfacilities\s+[0-9]|[0-9]\.[0-9]\.[0-9] \(slcatcityfacilities\))", text) is not None
                graphics_ready = "Created:" in text and "atlas" in text
                if loaded and graphics_ready:
                    time.sleep(8)
                    if process.poll() is None:
                        print(f"PASS {target_id}: client entry and texture atlases loaded; log={log_path}", flush=True)
                        return
                if process.poll() is not None:
                    raise RuntimeError(f"客户端提前退出（{process.returncode}），检查 {log_path}")
                time.sleep(2)
            raise TimeoutError(f"客户端未在 {timeout} 秒内准备完成，检查 {log_path}")
        finally:
            if process.poll() is None:
                close_script = (
                    "$owned = @(" + str(process.pid) + "); "
                    "$all = @(Get-CimInstance Win32_Process); "
                    "do { $more = @($all | Where-Object { $_.ParentProcessId -in $owned -and $_.ProcessId -notin $owned }); "
                    "$owned += @($more.ProcessId) } while ($more.Count -gt 0); "
                    "Get-Process -Id $owned -ErrorAction SilentlyContinue | Where-Object MainWindowHandle -ne 0 | "
                    "ForEach-Object { $_.CloseMainWindow() | Out-Null }"
                )
                subprocess.run(["powershell.exe", "-NoProfile", "-Command", close_script],
                               stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, check=False)
                try:
                    process.wait(timeout=30)
                except subprocess.TimeoutExpired:
                    subprocess.run(["taskkill", "/PID", str(process.pid), "/T", "/F"],
                                   stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, check=False)
                    process.wait(timeout=30)


def main():
    """接受目标与有界超时；仅检查真实启动，不代表交互或视觉验收。"""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("target")
    parser.add_argument("--timeout", type=int, default=900)
    args = parser.parse_args()
    run_client(args.target, args.timeout)


if __name__ == "__main__":
    main()
