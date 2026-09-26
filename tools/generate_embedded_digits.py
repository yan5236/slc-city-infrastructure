"""从已有七段数字确定性派生透明内嵌素材，保留原数字形状、颜色及尺寸。"""
import argparse
from pathlib import Path


def generate_embedded_digits(textures, check=False):
    """生成或逐像素校验红绿两套零至九；仅保留彩色笔画，灰段与黑底完全透明。"""
    from PIL import Image

    for color in ("red", "green"):
        for number in range(10):
            source = textures / f"digit_{color}_{number}.png"
            target = textures / f"embedded_digit_{color}_{number}.png"
            with Image.open(source) as image:
                original = image.convert("RGBA")
                if original.size != (32, 64):
                    raise ValueError(f"Unexpected digit dimensions: {source.name}")
                # 原素材背景为中性灰或蓝灰色，红／绿笔画的对应通道高于蓝通道。
                pixels = [original.getpixel((x, y)) for y in range(64) for x in range(32)]
                transparent = [(r, g, b, a) if a and max(r, g) > b else (0, 0, 0, 0)
                               for r, g, b, a in pixels]
            visible = sum(pixel[3] != 0 for pixel in transparent)
            if not 0 < visible < len(transparent):
                raise ValueError(f"Digit must contain strokes and transparent space: {source.name}")
            if check:
                with Image.open(target) as image:
                    actual = image.convert("RGBA")
                    if actual.size != (32, 64):
                        raise ValueError(f"Unexpected output dimensions: {target.name}")
                    if any(actual.getpixel((x, y)) != transparent[y * 32 + x]
                           for y in range(64) for x in range(32)):
                        raise ValueError(f"Embedded digit pixels differ: {target.name}")
            else:
                result = Image.new("RGBA", (32, 64))
                result.putdata(transparent)
                result.save(target)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="只校验现有输出，不写文件")
    args = parser.parse_args()
    generate_embedded_digits(Path(__file__).resolve().parents[1]
                             / "src/main/resources/assets/slcatcityfacilities/textures/block", args.check)
    print("Verified 20 transparent embedded digits" if args.check else "Generated 20 transparent embedded digits")
