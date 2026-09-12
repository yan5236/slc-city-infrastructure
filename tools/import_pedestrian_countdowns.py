"""导入上下两款倒计时人行灯；只生成静态灯面，动态秒数由现有实体渲染器负责。"""
import json
from import_models import ASSETS, DATA, SOURCE, NAMESPACE, DIRECTIONS, ROOT, signal_mounts, signal_translation, write_json

KINDS = {"pedestrian_countdown_top": "pedestrian", "pedestrian_countdown_bottom": "pedestrian_countdown_bottom"}


def main():
    """保留原款资源，为新款生成三色灯态、安装变体、物品和掉落表。"""
    for name, source in KINDS.items():
        model = json.loads((SOURCE / "models/block" / (source + ".json")).read_text(encoding="utf-8-sig")
                           .replace("cntraffic:", NAMESPACE + ":"))
        model["parent"] = "minecraft:block/block"
        model["render_type"] = "minecraft:cutout"
        model["loader"] = NAMESPACE + ":signal"
        model["textures"].update(lamp0=f"{NAMESPACE}:block/off", digit0=f"{NAMESPACE}:block/digit_off", digit1=f"{NAMESPACE}:block/digit_off")
        elements = model.pop("elements")
        header = json.dumps(model, ensure_ascii=False, indent=2).rstrip()[:-1].rstrip()
        (ASSETS / "models/block" / (name + ".json")).write_text(header + ',\n  "elements": [\n' + ',\n'.join(
            "    " + json.dumps(element, ensure_ascii=False, separators=(",", ":")) for element in elements) + "\n  ]\n}\n", encoding="utf-8")
        variants = {}
        for phase, lamp in (("off", "off"), ("red", "stop_red"), ("green", "walk_green")):
            base = f"{name}_{phase}"
            write_json(ASSETS / "models/block" / (base + ".json"), {
                "parent": f"{NAMESPACE}:block/{name}", "textures": {"lamp0": f"{NAMESPACE}:block/{lamp}"}})
            for mount, offset in signal_mounts().items():
                variant = base if mount == "none" else base + "_mount_" + mount
                if mount != "none":
                    write_json(ASSETS / "models/block" / (variant + ".json"), {
                        "parent": f"{NAMESPACE}:block/{base}", "transform": {"translation": signal_translation(mount, offset)}})
                for facing, rotation in DIRECTIONS.items():
                    variants[f"facing={facing},mount={mount},phase={phase}"] = {"model": f"{NAMESPACE}:block/{variant}", "y": rotation}
        write_json(ASSETS / "blockstates" / (name + ".json"), {"variants": variants})
        write_json(ASSETS / "models/item" / (name + ".json"), {"parent": f"{NAMESPACE}:block/{name}_off"})
        write_json(ASSETS / "items" / (name + ".json"), {"model": {"type": "minecraft:model", "model": f"{NAMESPACE}:item/{name}"}})
        write_json(DATA / "loot_table/blocks" / (name + ".json"), {
            "type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{NAMESPACE}:{name}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    tag = ROOT / "src/main/resources/data/minecraft/tags/block/mineable/pickaxe.json"
    value = json.loads(tag.read_text(encoding="utf-8"))
    value["values"] = list(dict.fromkeys(value["values"] + [f"{NAMESPACE}:{name}" for name in KINDS]))
    write_json(tag, value)


if __name__ == "__main__":
    main()
