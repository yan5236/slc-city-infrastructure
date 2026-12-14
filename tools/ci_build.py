"""为构建矩阵准备校验过的 JLayer，并仅对依赖仓库限流做有限次重试。"""
import argparse
import hashlib
from pathlib import Path
import random
import subprocess
import sys
import time
from urllib.error import URLError
from urllib.request import urlopen


ROOT = Path(__file__).resolve().parents[1]
MODULE = "javazoom/jlayer/1.0.1/jlayer-1.0.1.jar"
JAR = ROOT / ".local/ci-jlayer" / MODULE
SHA256 = "850508c837454a1b06017c32a36876fae516de1e89a829f725fee1e6dcc52000"
SOURCES = (
    "https://maven-central.storage-download.googleapis.com/maven2/",
    "https://repo.maven.apache.org/maven2/",
)


def prepare_jlayer():
    """校验缓存或从两个仓库获取同一份解码器。只在摘要匹配后落盘，全部失败则阻止构建。"""
    if JAR.is_file() and hashlib.sha256(JAR.read_bytes()).hexdigest() == SHA256:
        print("JLayer 1.0.1 cache verified", flush=True)
        return
    for delay in (0, 15, 45):
        if delay:
            time.sleep(delay + random.randrange(10))
        for source in SOURCES:
            try:
                with urlopen(source + MODULE, timeout=30) as response:
                    data = response.read()
            except (URLError, OSError) as exc:
                print(f"JLayer download from {source} failed: {exc}", flush=True)
                continue
            if hashlib.sha256(data).hexdigest() != SHA256:
                print(f"JLayer checksum mismatch from {source}", flush=True)
                continue
            JAR.parent.mkdir(parents=True, exist_ok=True)
            JAR.write_bytes(data)
            print(f"Verified JLayer 1.0.1 from {source}", flush=True)
            return
    raise SystemExit("Unable to obtain verified JLayer 1.0.1")


def build(target):
    """只配置当前目标并实时转发日志。仓库返回 429 时退避，其他失败直接保留 Gradle 退出码。"""
    command = ["bash", "gradlew", f":{target}:build", "--configure-on-demand",
               "-PciJlayer", "--no-daemon", "--console=plain"]
    for delay in (0, 30, 90):
        if delay:
            pause = delay + random.randrange(15)
            print(f"HTTP 429, retrying {target} in {pause}s", flush=True)
            time.sleep(pause)
        limited = False
        with subprocess.Popen(command, cwd=ROOT, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                              text=True, encoding="utf-8", errors="replace") as process:
            for line in process.stdout:
                print(line, end="", flush=True)
                if "Received status code 429" in line or "HTTP 429 Too Many Requests" in line:
                    limited = True
        if process.returncode == 0 or not limited:
            break
    return process.returncode


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("target", nargs="?", help="省略时只预热依赖缓存")
    args = parser.parse_args()
    prepare_jlayer()
    if args.target:
        sys.exit(build(args.target))
