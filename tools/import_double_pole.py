"""导入单格对称双灯杆及其安装态，两个灯具继续分别保存原生实体。"""
import copy
import json
from import_models import ASSETS, DATA, DIRECTIONS, NAMESPACE, ROOT, PATTERNS, PHASES, signal_mounts, signal_translation, write_json

NAME = "double_signal_pole"


def read(path):
    """读取仓库中的 UTF-8 模型，不依赖外部素材包。"""
    return json.loads(path.read_text(encoding="utf-8"))


def write_model(path, model):
    """每个元素使用一行，避免同一几何资源因面描述重复膨胀到数百行。"""
    value = copy.deepcopy(model)
    elements = value.pop("elements")
    header = json.dumps(value, ensure_ascii=False, indent=2).rstrip()[:-1].rstrip()
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(header + ',\n  "elements": [\n' + ',\n'.join(
        "    " + json.dumps(e, ensure_ascii=False, separators=(",", ":")) for e in elements) + "\n  ]\n}\n", encoding="utf-8")


def import_mounts():
    """根据统一枚举补齐安装位移，不改旧状态的身份和控制属性。"""
    for path in (ASSETS / "blockstates").glob("*.json"):
        if path.stem == "pole_signal":
            continue
        resource = read(path)
        variants = resource.get("variants", {})
        free = [(key, value) for key, value in variants.items() if "mount=none" in key]
        if not free:
            continue
        for key, value in free:
            for mount, depth in signal_mounts().items():
                if mount == "none":
                    continue
                model = value["model"]
                variant = model + "_mount_" + mount
                variants[key.replace("mount=none", "mount=" + mount)] = dict(value, model=variant)
                write_json(ASSETS / "models" / (variant.split(":")[1] + ".json"), {
                    "parent": model, "transform": {"translation": signal_translation(mount, depth)}})
        write_json(path, resource)


def import_pole_signal(pole):
    """生成杆格中竖灯的内部安装模型，杆不平移，只有该盏灯按枚举移动；不注册新物品。"""
    vertical = read(ASSETS / "models/block/vertical.json")
    pole_elements = copy.deepcopy(pole["elements"])
    for element in pole_elements:
        for face in element["faces"].values():
            face["texture"] = "#pole"
    variants = {}
    for pattern in PATTERNS:
        for phase in PHASES:
            for mount, depth in signal_mounts().items():
                translation = signal_translation(mount, depth)
                lights = copy.deepcopy(vertical["elements"])
                for element in lights:
                    for corner in ("from", "to"):
                        element[corner] = [value + translation[i] * 16 for i, value in enumerate(element[corner])]
                    if "rotation" in element:
                        element["rotation"]["origin"] = [value + translation[i] * 16
                            for i, value in enumerate(element["rotation"]["origin"])]
                name = f"pole_signal_{pattern}_{phase}_{mount}"
                write_model(ASSETS / "models/block" / (name + ".json"), {
                    "parent": f"{NAMESPACE}:block/vertical_{pattern}_{phase}", "loader": f"{NAMESPACE}:signal",
                    "textures": {"pole": f"{NAMESPACE}:block/signals"}, "elements": pole_elements + lights})
                for facing, rotation in DIRECTIONS.items():
                    variants[f"facing={facing},mount={mount},pattern={pattern},phase={phase}"] = {
                        "model": f"{NAMESPACE}:block/{name}", "y": rotation}
    write_json(ASSETS / "blockstates/pole_signal.json", {"variants": variants})
    write_json(DATA / "loot_table/blocks/pole_signal.json", {
        "type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{NAMESPACE}:vertical"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def main():
    """保留对称空杆模型，生成唯一杆物品及两个安装位所需资源。"""
    model = read(ROOT / "models" / (NAME + ".json"))
    model["textures"] = {key: value.replace("cntraffic:", NAMESPACE + ":") for key, value in model["textures"].items()}
    model["textures"]["particle"] = f"{NAMESPACE}:block/signals"
    model.update(parent="minecraft:block/block", render_type="minecraft:cutout")
    write_model(ASSETS / "models/block" / (NAME + ".json"), model)
    write_json(ASSETS / "models/item" / (NAME + ".json"), {"parent": f"{NAMESPACE}:block/{NAME}"})
    write_json(ASSETS / "blockstates" / (NAME + ".json"), {"variants": {
        f"facing={facing}": {"model": f"{NAMESPACE}:block/{NAME}", "y": rotation} for facing, rotation in DIRECTIONS.items()}})
    write_json(ASSETS / "items" / (NAME + ".json"), {"model": {"type": "minecraft:model", "model": f"{NAMESPACE}:item/{NAME}"}})
    write_json(DATA / "loot_table/blocks" / (NAME + ".json"), {
        "type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{NAMESPACE}:{NAME}"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    for language, name in (("zh_cn", "双灯安装竖杆"), ("en_us", "Dual Signal Pole")):
        path = ASSETS / "lang" / (language + ".json")
        translations = read(path)
        translations[f"block.{NAMESPACE}.{NAME}"] = name
        translations[f"block.{NAMESPACE}.pole_signal"] = translations[f"block.{NAMESPACE}.vertical"]
        write_json(path, translations)
    tag = ROOT / "src/main/resources/data/minecraft/tags/block/mineable/pickaxe.json"
    value = read(tag)
    value["values"] = list(dict.fromkeys(value["values"] + [f"{NAMESPACE}:{NAME}", f"{NAMESPACE}:pole_signal"]))
    write_json(tag, value)
    import_mounts()
    import_pole_signal(model)


if __name__ == "__main__":
    main()
