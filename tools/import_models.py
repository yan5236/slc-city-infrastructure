"""把工作区模型包中的首版资源接入模组；输出文件纳入 Git，构建不依赖源模型包。"""
import json
import re
import shutil
from pathlib import Path
from generate_digit_off import generate_digit_off
from generate_embedded_digits import generate_embedded_digits

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT.parent / "中国交通信号设施" / "assets" / "cntraffic"
ASSETS = ROOT / "src/main/resources/assets/slcatcityfacilities"
DATA = ROOT / "src/main/resources/data/slcatcityfacilities"
NAMESPACE = "slcatcityfacilities"
STRUCTURES = ("pole_base", "pole_segment", "arm_segment", "pole_top", "ped_pole")
SIGNALS = ("vertical", "horizontal")
EXTRA_SIGNALS = ("pedestrian", "countdown")
PATTERNS = ("circle", "left", "straight", "right", "uturn")
PHASES = ("off", "red", "yellow", "green")
DIRECTIONS = {"north": 0, "east": 90, "south": 180, "west": 270}


def write_json(path, value):
    """以 UTF-8 写出稳定缩进的资源，保证中文名称可读。"""
    path.parent.mkdir(parents=True, exist_ok=True)
    if "variants" in value and len(value["variants"]) > 100:
        # 自动生成的状态映射每行两项，控制文件长度，仍保留可阅读的属性键。
        entries = [json.dumps(key) + ": " + json.dumps(model) for key, model in value["variants"].items()]
        per_line = max(2, (len(entries) + 449) // 450)
        rows = ["    " + ", ".join(entries[i:i + per_line]) for i in range(0, len(entries), per_line)]
        path.write_text('{\n  "variants": {\n' + ",\n".join(rows) + "\n  }\n}\n", encoding="utf-8")
    else:
        path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def signal_mounts():
    """读取安装枚举中的模型单位偏移，使模型与碰撞体共用同一组常量。"""
    source = ROOT / "src/main/java/top/nanhaiblog/slcatcityfacilities/block/SignalMount.java"
    return {name.lower(): float(value) for name, value in re.findall(
        r"^    ([A-Z_]+)\(([-0-9.]+)(?:, [-0-9.]+)?\)", source.read_text(encoding="utf-8"), re.MULTILINE)}


def signal_translation(mount, offset):
    """从同一安装枚举读取横向偏移，保持资源与运行时几何一致。"""
    source = ROOT / "src/main/java/top/nanhaiblog/slcatcityfacilities/block/SignalMount.java"
    match = re.search(r"^    " + mount.upper() + r"\([-0-9.]+, ([-0-9.]+)\)",
                      source.read_text(encoding="utf-8"), re.MULTILINE)
    return [float(match.group(1)) / 16 if match else 0, 0, offset / 16]


def import_model(name):
    """复制指定模型并统一内部命名空间，只复制实际引用的纹理。"""
    # 素材包的 pedestrian 已改为上置款，原款继续使用模组内已保存的双人形模型。
    if name in ("pedestrian", "pedestrian_off", "pedestrian_red", "pedestrian_green"):
        if not (ASSETS / "models/block" / (name + ".json")).is_file():
            raise FileNotFoundError("Missing preserved legacy pedestrian model: " + name)
        return
    model = json.loads((SOURCE / "models/block" / (name + ".json")).read_text(encoding="utf-8")
                       .replace("cntraffic:", NAMESPACE + ":"))
    if "elements" in model:
        model["textures"].setdefault("particle", model["textures"]["0"])
        model["parent"] = "minecraft:block/block"
        model["render_type"] = "minecraft:cutout"
    if name in SIGNALS + EXTRA_SIGNALS:
        model["loader"] = NAMESPACE + ":signal"
    target = ASSETS / "models/block" / (name + ".json")
    if "elements" in model:
        # 每个几何元素保持一行，避免自动生成的模型文件膨胀为上万行。
        elements = model.pop("elements")
        header = json.dumps(model, ensure_ascii=False, indent=2).rstrip()[:-1].rstrip()
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(header + ',\n  "elements": [\n' + ',\n'.join(
            "    " + json.dumps(element, ensure_ascii=False, separators=(",", ":"))
            for element in elements) + "\n  ]\n}\n", encoding="utf-8")
    else:
        write_json(target, model)
    for texture in model.get("textures", {}).values():
        if texture.startswith(NAMESPACE + ":"):
            relative = texture.split(":", 1)[1] + ".png"
            dest = ASSETS / "textures" / relative
            dest.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(SOURCE / "textures" / relative, dest)


def main():
    """接入九种设施及其灯态、数字、物品和掉落表，保留已有资源约定。"""
    for name in STRUCTURES + SIGNALS + EXTRA_SIGNALS:
        import_model(name)
        variants = {}
        for facing, rotation in DIRECTIONS.items():
            if name in SIGNALS:
                for pattern in PATTERNS:
                    for phase in PHASES:
                        for mount in signal_mounts():
                            model = f"{name}_{pattern}_{phase}"
                            if mount != "none":
                                model += "_mount_" + mount
                            variants[f"facing={facing},mount={mount},pattern={pattern},phase={phase}"] = {
                                "model": f"{NAMESPACE}:block/{model}", "y": rotation}
            elif name in EXTRA_SIGNALS:
                phases = ("off", "red", "green") if name == "pedestrian" else PHASES
                for phase in phases:
                    for number in (range(100) if name == "countdown" else (None,)):
                        for mount in signal_mounts():
                            model = f"{name}_{phase}"
                            if number is not None and phase != "off":
                                model += f"_{number:02}"
                            if mount != "none":
                                model += "_mount_" + mount
                            key = f"facing={facing},mount={mount},"
                            if number is not None:
                                key += f"number={number},"
                            variants[key + f"phase={phase}"] = {
                                "model": f"{NAMESPACE}:block/{model}", "y": rotation}
            else:
                variants[f"facing={facing}"] = {"model": f"{NAMESPACE}:block/{name}", "y": rotation}
        write_json(ASSETS / "blockstates" / (name + ".json"), {"variants": variants})
        item_model = name + "_circle_off" if name in SIGNALS else name + "_off" if name in EXTRA_SIGNALS else name
        write_json(ASSETS / "models/item" / (name + ".json"), {"parent": f"{NAMESPACE}:block/{item_model}"})
        write_json(ASSETS / "items" / (name + ".json"), {
            "model": {"type": "minecraft:model", "model": f"{NAMESPACE}:item/{name}"}})
        write_json(DATA / "loot_table/blocks" / (name + ".json"), {
            "type": "minecraft:block", "pools": [{"rolls": 1,
                "entries": [{"type": "minecraft:item", "name": f"{NAMESPACE}:{name}"}],
                "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    for name in SIGNALS:
        for pattern in PATTERNS:
            for phase in PHASES:
                model = f"{name}_{pattern}_{phase}"
                import_model(model)
                for mount, offset in signal_mounts().items():
                    if mount != "none":
                        write_json(ASSETS / "models/block" / (model + "_mount_" + mount + ".json"), {
                            "parent": f"{NAMESPACE}:block/{model}",
                            "transform": {"translation": signal_translation(mount, offset)}})
    for name in EXTRA_SIGNALS:
        models = ["pedestrian_off", "pedestrian_red", "pedestrian_green"] if name == "pedestrian" else [
            f"countdown_{phase}_{number:02}" for phase in PHASES if phase != "off" for number in range(100)]
        for model in models:
            import_model(model)
        if name == "countdown":
            write_json(ASSETS / "models/block/countdown_off.json", {
                "parent": f"{NAMESPACE}:block/countdown",
                "textures": {"digit0": f"{NAMESPACE}:block/digit_off", "digit1": f"{NAMESPACE}:block/digit_off"}})
            models.append("countdown_off")
        for model in models:
            for mount, offset in signal_mounts().items():
                if mount != "none":
                    write_json(ASSETS / "models/block" / (model + "_mount_" + mount + ".json"), {
                        "parent": f"{NAMESPACE}:block/{model}",
                        "transform": {"translation": signal_translation(mount, offset)}})
    generate_digit_off(ASSETS / "textures/block")
    generate_embedded_digits(ASSETS / "textures/block")
    write_json(ROOT / "src/main/resources/data/minecraft/tags/block/mineable/pickaxe.json",
               {"replace": False, "values": [f"{NAMESPACE}:{name}" for name in STRUCTURES + SIGNALS + EXTRA_SIGNALS + ("traffic_controller",)]})

    from import_pedestrian_countdowns import main as import_pedestrian_countdowns
    import_pedestrian_countdowns()
    from import_double_pole import main as import_double_pole
    import_double_pole()


if __name__ == "__main__":
    main()
