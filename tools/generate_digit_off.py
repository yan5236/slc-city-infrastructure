"""从原数码素材提取全部未点亮段，生成与亮灯样式一致的熄灭数字。"""
from pathlib import Path


def generate_digit_off(textures):
    """复用零至九各图中最暗的原像素，保持灰色七段、黑底、抗锯齿及透明度不变。"""
    from PIL import Image

    sources = []
    for number in range(10):
        with Image.open(textures / f"digit_green_{number}.png") as image:
            if image.size != (32, 64):
                raise ValueError("Unexpected source digit dimensions")
            source = image.convert("RGBA")
            sources.append([source.getpixel((x, y)) for y in range(64) for x in range(32)])
    pixels = [min(samples, key=lambda pixel: sum(pixel[:3])) for samples in zip(*sources)]
    result = Image.new("RGBA", (32, 64))
    result.putdata(pixels)
    result.save(textures / "digit_off.png")


if __name__ == "__main__":
    generate_digit_off(Path(__file__).resolve().parents[1] / "src/main/resources/assets/slcatcityfacilities/textures/block")
