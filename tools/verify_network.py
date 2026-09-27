"""在本机隔离目录运行真实客户端与独立服务端，核对长方案上传和重新下载。"""
import argparse
import copy
import re
import json
import os
import socket
import subprocess
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def prepare(target, port):
    """由官方 Gradle 任务准备两端启动参数，避免长驻服务器占用 Gradle 项目锁。"""
    log = ROOT / ".local" / f"network-{target}-prepare.log"
    with log.open("w", encoding="utf-8") as output:
        process = subprocess.run([
            "powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File",
            str(ROOT / "tools/gradle.ps1"), f":{target}:prepareNetworkLaunches",
            "-PsignalNetworkTests", f"-PsignalNetworkPort={port}", "--no-daemon", "--console=plain",
        ], cwd=ROOT, stdout=output, stderr=subprocess.STDOUT, creationflags=subprocess.CREATE_NO_WINDOW)
    if process.returncode != 0:
        raise RuntimeError(f"联机启动准备失败：{log}")
    return json.loads((ROOT / ".local" / f"network-launch-{target}.json").read_text(encoding="utf-8"))


def launch(target, side, config, output):
    """使用官方任务生成的 Java 参数启动专属进程，参数文件避免 Windows 命令长度上限。"""
    command = config[side]["command"]
    arguments = ROOT / ".local" / f"network-{target}-{side}.args"
    parts = []
    for argument in command[1:]:
        if argument.startswith("@"):
            parts.append(Path(argument[1:]).read_text(encoding="utf-8-sig"))
        else:
            parts.append('"' + argument.replace("\\", "\\\\").replace('"', '\\"') + '"')
    text = "\n".join(parts)
    if side == "observer":
        # 第二客户端使用独立离线账号和目录，避免抢占主客户端身份及文件锁。
        pattern = r'("?--username"?\s+)("[^"\r\n]*"|[^\s]+)'
        text, count = re.subn(pattern, lambda m: m.group(1) + '"ParkingObserver"', text)
        if not count:
            text += '\n"--username"\n"ParkingObserver"\n'
        text = re.sub(r'("?--gameDir"?\s+)("[^"\r\n]*"|[^\s]+)', lambda m: m.group(1) + '"' + Path(config[side]["directory"]).as_posix() + '"', text)
    arguments.write_text(text, encoding="utf-8")
    environment = os.environ.copy()
    environment.update(config[side]["environment"])
    return subprocess.Popen([command[0], "@" + str(arguments)], cwd=config[side]["directory"],
                            env=environment, stdin=subprocess.PIPE, stdout=output, stderr=subprocess.STDOUT,
                            creationflags=subprocess.CREATE_NO_WINDOW)


def close(process):
    """先请求正常保存退出；仅在有界等待失败后结束本脚本拥有的进程树。"""
    if process is None or process.poll() is not None:
        return
    try:
        process.stdin.write(b"stop\n")
        process.stdin.flush()
        process.wait(timeout=45)
    except (OSError, subprocess.TimeoutExpired):
        subprocess.run(["taskkill", "/PID", str(process.pid), "/T", "/F"],
                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, check=False)
        process.wait(timeout=15)


def result(path):
    """读取本轮独立结果；没有结果与失败不能当作通过。"""
    return path.read_text(encoding="utf-8").strip() if path.exists() else ""


def verify(target, timeout, reload_only=False, damaged=False, observer_enabled=False):
    """使用已授权 EULA 的本机专用服务端，验证真实 TCP 连接与生产配置协议。"""
    target_root = ROOT / "versions" / target
    eula = target_root / "run/server/eula.txt"
    if not eula.exists() or "eula=true" not in eula.read_text(encoding="utf-8-sig").splitlines():
        raise RuntimeError(f"{target}: 独立服务端尚无 EULA 同意记录")
    server_dir, client_dir = (target_root / "build" / ("network-" + side) for side in ["server", "client"])
    for folder in [server_dir, client_dir]:
        folder.mkdir(parents=True, exist_ok=True)
    server_result = server_dir / "server-network-result.txt"
    client_result = client_dir / "client-network-result.txt"
    for path in [server_result, client_result]:
        path.unlink(missing_ok=True)
    with socket.socket() as probe:
        probe.bind(("127.0.0.1", 0))
        port = probe.getsockname()[1]
    (server_dir / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    (server_dir / "server.properties").write_text(
        f"server-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\nspawn-protection=0\n"
        "level-name=network-check\nview-distance=2\nsimulation-distance=2\nmax-players=2\n"
        "generate-structures=false\nmax-tick-time=120000\n", encoding="utf-8")
    # 专用测试目录跳过首次无障碍引导，让官方 Quick Play 入口继续建立连接。
    (client_dir / "options.txt").write_text("onboardAccessibility:false\n", encoding="utf-8")
    log_root = ROOT / ".local"
    server_log = log_root / f"network-{target}-server.log"
    client_log = log_root / f"network-{target}-client.log"
    config = prepare(target, port)
    observer_dir = target_root / "build/network-observer"
    observer_result = observer_dir / "observer-network-result.txt"
    if observer_enabled:
        config["server"]["command"].insert(1, "-DparkingNetworkObserverRequired=true")
        observer_dir.mkdir(parents=True, exist_ok=True)
        observer_result.unlink(missing_ok=True)
        (observer_dir / "options.txt").write_text("onboardAccessibility:false\n", encoding="utf-8")
        config["observer"] = copy.deepcopy(config["client"])
        config["observer"]["directory"] = str(observer_dir)
        config["observer"]["command"].insert(1, "-DparkingNetworkObserver=true")
    started = time.monotonic()
    server = client = observer = None
    with server_log.open("w", encoding="utf-8") as sout, client_log.open("w", encoding="utf-8") as cout, (log_root / f"network-{target}-observer.log").open("w", encoding="utf-8") as oout:
        try:
            if reload_only:
                config["server"]["command"].insert(1, "-DsignalNetworkReload=true")
                if damaged:
                    config["server"]["command"].insert(1, "-DsignalNetworkDamagedCatalog=true")
            server = launch(target, "server", config, sout)
            while time.monotonic() - started < timeout:
                if reload_only:
                    restored = result(server_result)
                    if restored.startswith("FAIL"):
                        raise AssertionError(restored)
                    if restored.startswith("PASS"):
                        close(server)
                        if server.returncode != 0:
                            raise RuntimeError(f"重载服务器未正常退出：{server_log}")
                        print(f"PASS {target}: {'damaged catalog rejected' if damaged else 'existing test world disk reload'}, clean shutdown", flush=True)
                        return
                    if server.poll() is not None:
                        raise RuntimeError(f"重载服务器提前退出：{server_log}")
                    time.sleep(1)
                    continue
                if server.poll() is not None:
                    raise RuntimeError(f"服务端提前退出：{server_log}")
                if client is None and "Done (" in server_log.read_text(encoding="utf-8", errors="replace"):
                    client = launch(target, "client", config, cout)
                if observer_enabled and observer is None and "joined the game" in server_log.read_text(encoding="utf-8", errors="replace"):
                    observer = launch(target, "observer", config, oout)
                sr, cr = result(server_result), result(client_result)
                if sr.startswith("FAIL") or cr.startswith("FAIL"):
                    raise AssertionError(f"{target}: {sr}; {cr}")
                observed = result(observer_result) if observer_enabled else "PASS"
                if observed.startswith("FAIL"):
                    raise AssertionError(observed)
                if sr.startswith("PASS") and cr.startswith("PASS") and observed.startswith("PASS"):
                    if observer is not None:
                        observer.wait(timeout=45)
                        if observer.returncode != 0:
                            raise RuntimeError("Observer exited abnormally")
                    client.wait(timeout=45)
                    if client.returncode != 0:
                        raise RuntimeError(f"客户端退出异常：{client_log}")
                    close(server)
                    if server.returncode != 0:
                        raise RuntimeError(f"服务端保存退出异常：{server_log}")
                    server_result.unlink()
                    config["server"]["command"].insert(1, "-DsignalNetworkReload=true")
                    server = launch(target, "server", config, sout)
                    deadline = time.monotonic() + 120
                    while time.monotonic() < deadline:
                        restored = result(server_result)
                        if restored.startswith("FAIL"):
                            raise AssertionError(restored)
                        if restored.startswith("PASS"):
                            close(server)
                            if server.returncode != 0:
                                raise RuntimeError(f"重载服务器未正常退出：{server_log}")
                            print(f"PASS {target}: real TCP upload/download, 384 stages, parking round trips, disk reload, clean shutdown, observer={observer_enabled}", flush=True)
                            return
                        if server.poll() is not None:
                            raise RuntimeError(f"重载服务器提前退出：{server_log}")
                        time.sleep(1)
                    raise TimeoutError(f"存档重载未完成：{server_log}")
                if client is not None and client.poll() is not None and not cr.startswith("PASS"):
                    raise RuntimeError(f"客户端未完成协议回归：{client_log}")
                time.sleep(2)
            raise TimeoutError(f"{target}: 联机回归超时，检查 {server_log} 与 {client_log}")
        finally:
            close(observer)
            close(client)
            close(server)


def verify_damaged(target, timeout):
    """仅暂时损坏本工具创建的测试目录文件；停止服务器后无条件恢复原始字节。"""
    folder = ROOT / "versions" / target / "build/network-server/network-check"
    data = "dimensions/minecraft/overworld/data/minecraft" if target.startswith("26.1-") else "data"
    catalog = folder / data / "slcatcityfacilities_groups.dat"
    original = catalog.read_bytes()
    damaged = b"signal-network-corruption-check"
    try:
        catalog.write_bytes(damaged)
        verify(target, timeout, reload_only=True, damaged=True)
        if catalog.read_bytes() != damaged:
            raise AssertionError("Damaged catalog was overwritten")
    finally:
        catalog.write_bytes(original)


def main():
    """显式选择目标；同一条业务流程按目标复用，不复制多套断言。"""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("targets", nargs="+")
    parser.add_argument("--timeout", type=int, default=600)
    parser.add_argument("--reload-only", action="store_true", help="仅检查既有专用测试世界，不重新创建设备")
    parser.add_argument("--damaged-catalog", action="store_true", help="验证测试目录损坏保护并恢复原文件")
    parser.add_argument("--parking-observer", action="store_true", help="启动第二个真实客户端验证识别器原生同步")
    args = parser.parse_args()
    allowed = {item["id"] for item in json.loads((ROOT / "targets.json").read_text(encoding="utf-8-sig"))}
    if not set(args.targets) <= allowed:
        parser.error("未知构建目标")
    for target in args.targets:
        if args.damaged_catalog:
            verify_damaged(target, args.timeout)
        else:
            verify(target, args.timeout, args.reload_only, observer_enabled=args.parking_observer)


if __name__ == "__main__":
    main()
