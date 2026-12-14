"""读取 BeamChecks 的原始截图。固定机位下比较同一像素开关灯、障碍物出现和移走时的变化。"""
from pathlib import Path
import sys

import numpy as np
from PIL import Image


def green(folder, name):
    """提取指定实机截图的绿色通道作为亮度近似。使用有符号数防止减法溢出，拒绝缩放后的截图。"""
    with Image.open(folder / (name + ".png")) as image:
        if image.size != (1280, 720):
            raise ValueError(f"{name} 需要 1280×720 的游戏原图")
        return np.asarray(image.getchannel("G"), dtype=np.int16)


def check(folder):
    """核对关窗、两盏灯各自投影、遮挡物移动及移除。收集失败场景，最后一并报告。"""
    failures = []

    def require(ok, message):
        """保存未满足的画面条件，使同一次回放能报告多种退化。"""
        if not ok:
            failures.append(message)

    closed = green(folder, "closed")
    require(closed[188:208, 520:760].mean() < 60, "升窗后窗顶逆光处仍有亮缝")
    for name in ("half", "open"):
        change = green(folder, name) - closed
        require(change[289:310, 520:760].mean() > 20, f"{name} 时窗洞未露出天空")

    clear = green(folder, "clear")
    road = np.s_[215:340, 440:840]  # 接收影子的区域在障碍物之后，避开主体自身
    require((clear - green(folder, "dark"))[315, 640] > 80, "远光没有照亮道路")
    centers = []
    for name, minimum in (("enter", 500), ("cross", 2000), ("leave", 500), ("cow", 4000),
                          ("column", 8000), ("slab", 2000), ("fence", 1000)):
        diff = clear - green(folder, name)
        x = np.nonzero(diff[road] > 15)[1]
        require(x.size > minimum, f"{name} 后方暗下来的像素过少，实际 {x.size}")
        if name in ("enter", "cross", "leave"):
            centers.append(float(x.mean()) if x.size else -1)
        if name == "fence":
            require(min(diff[315, 610], diff[315, 670]) > 25 and abs(diff[315, 640]) < 5,
                    "细栅栏投影未分成两道，中间本应继续受光")
    require(centers[0] > centers[1] + 40 and centers[1] > centers[2] + 40, f"人影未跟随横穿移动 {centers}")
    wall = green(folder, "wall")
    require(wall[280, 640] < 25 and wall[530, 645] > 50, "整墙后面漏光或墙前也被熄灭")
    require(np.abs((clear - green(folder, "restored"))[road]).max() < 4, "移开遮挡后仍有残影")
    low = green(folder, "low")
    require(20 < low[315, 640] < clear[315, 640] - 20, "近光与远光强度异常")
    require((low - green(folder, "low-block"))[315, 640] > 25, "近光穿过石块")
    require(np.abs((low - green(folder, "glass"))[road]).max() < 4, "普通玻璃挡住近光")
    turned = green(folder, "turned") - green(folder, "turned-block")
    require(turned[421:430, 510:590].mean() > 50, "转过 90° 后影子没有随车改变方向")
    for name, patch in (("整砖", clear[288:420, 540:735]), ("半砖", green(folder, "paving")[300:490, 550:730])):
        delta = np.abs(np.diff(patch.mean(axis=1))).max()
        require(delta < 8, f"{name}路面有明暗条纹，相邻行平均亮度差 {delta:.1f}")
    if failures:
        raise AssertionError("\n".join(failures))
    print(f"PASS {folder} | 窗顶、双灯、移动玩家、牛、柱、半砖、栅栏、整墙、普通玻璃、移除、转向与平路")
    print("玩家投影重心在采样区的横坐标", [round(x, 1) for x in centers])


if __name__ == "__main__":
    check(Path(sys.argv[1]))
