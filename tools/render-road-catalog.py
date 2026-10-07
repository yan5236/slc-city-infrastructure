"""从经过断言的生产几何制作静态验收图，不替代原生客户端截图。"""
import json
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
FONT = ImageFont.truetype("C:/Windows/Fonts/msyh.ttc", 15)


def panel(draw, paints, rect, label, scale=None):
    """按米制比例绘制每个凸片，孔洞保留；可选统一比例用于比较四档箭头。"""
    x, y, width, height = rect
    draw.rectangle((x, y, x + width - 4, y + height - 4), fill="#292d31")
    points = [p for paint in paints for p in paint["vertices"]]
    low_x, high_x = min(p["x"] for p in points), max(p["x"] for p in points)
    low_z, high_z = min(p["z"] for p in points), max(p["z"] for p in points)
    scale = scale or min((width - 30) / (high_x - low_x), (height - 55) / (high_z - low_z))
    for paint in paints:
        rgb = paint["color"]
        draw.polygon([(x + width / 2 + (p["x"] - (low_x + high_x) / 2) * scale,
                       y + (height - 36) / 2 + (p["z"] - (low_z + high_z) / 2) * scale) for p in paint["vertices"]],
                     fill=(rgb >> 16, rgb >> 8 & 255, rgb & 255))
    draw.text((x + 8, y + height - 31), label, fill="white", font=FONT)


def render():
    """输出四档箭头统一比例图及全部独立图形近景图，文件保存在隔离制作目录。"""
    data = json.loads((ROOT / ".local/road-geometries.json").read_text(encoding="utf8"))
    directory = ROOT / ".local/road-markings-reference"
    kinds = list(dict.fromkeys(key.split("/")[0] for key in data["arrows"]))
    sizes = ["THREE", "SIX", "NINE", "URBAN_FOUR_HALF"]
    image = Image.new("RGB", (len(kinds) * 170, 4 * 340), "#181b1e"); draw = ImageDraw.Draw(image)
    for row, size in enumerate(sizes):
        for column, kind in enumerate(kinds):
            panel(draw, [{"vertices": data["arrows"][kind + "/" + size], "color": 0xffffff}],
                  (column * 170, row * 340, 170, 340), kind.replace("STRAIGHT", "ST") + " " + ["3m", "6m", "9m", "4.5m"][row], 30)
    image.save(directory / "arrows-all-sizes.png")
    image = Image.new("RGB", (4 * 300, 5 * 360), "#181b1e"); draw = ImageDraw.Draw(image)
    for index, (name, paints) in enumerate(data["graphics"].items()):
        panel(draw, paints, (index % 4 * 300, index // 4 * 360, 300, 360), name.removeprefix("graphic_"))
    image.save(directory / "graphics-all.png")
    print("Production geometry catalog rendered")


if __name__ == "__main__":
    render()
