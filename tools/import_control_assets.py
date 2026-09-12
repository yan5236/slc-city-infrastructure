"""导入静态控制素材；生成结果随源码保存，正常构建不依赖外部素材包。"""
import copy
import json
import shutil
from import_models import ASSETS, DATA, DIRECTIONS, NAMESPACE, ROOT, write_json

SOURCE = ROOT.parent / "路口控制素材" / "assets/traffic_control"
TOOLS = ("configuration_wrench", "signal_linker")


def load_model(relative):
    """读取原模型并替换命名空间，保持手持变换和贴图引用。"""
    return json.loads((SOURCE / "models" / relative).read_text(encoding="utf-8")
                      .replace("traffic_control:", NAMESPACE + ":"))


def save_model(name, model):
    """几何元素逐行写出，保留模型可读性且避免文件超过五百行。"""
    elements = model.pop("elements")
    header = json.dumps(model, ensure_ascii=False, indent=2)[:-1].rstrip()
    path = ASSETS / "models/block" / (name + ".json")
    path.write_text(header + ',\n  "elements": [\n' + ',\n'.join(
        "    " + json.dumps(element, ensure_ascii=False) for element in elements) + "\n  ]\n}\n", encoding="utf-8")


def cabinet_half(model, lower, upper):
    """按本格高度裁切柜体，插值侧面纹理坐标并移除切口内面，保持上下纹理连续。"""
    result = copy.deepcopy(model)
    result["elements"] = []
    result.pop("groups", None)
    for source in model["elements"]:
        bottom, top = source["from"][1], source["to"][1]
        start, end = max(bottom, lower), min(top, upper)
        if start >= end:
            continue
        element = copy.deepcopy(source)
        element["from"][1], element["to"][1] = start - lower, end - lower
        if start > bottom:
            element["faces"].pop("down", None)
        if end < top:
            element["faces"].pop("up", None)
        for direction, face in element["faces"].items():
            if direction in ("up", "down"):
                continue
            assert not face.get("rotation"), "裁切暂不支持旋转的侧面贴图"
            u1, v1, u2, v2 = face["uv"]
            face["uv"] = [u1, v1 + (v2 - v1) * (top - end) / (top - bottom),
                          u2, v1 + (v2 - v1) * (top - start) / (top - bottom)]
        result["elements"].append(element)
    return result


def main():
    """接入两件纯贴图物品和双格控制柜，生成模型、掉落、方块状态及挖掘标签。"""
    for name in TOOLS + ("traffic_controller",):
        write_json(ASSETS / "models/item" / (name + ".json"), load_model("item/" + name + ".json"))
        write_json(ASSETS / "items" / (name + ".json"), {
            "model": {"type": "minecraft:model", "model": f"{NAMESPACE}:item/{name}"}})
    for texture in SOURCE.glob("textures/*/*.png"):
        dest = ASSETS / texture.relative_to(SOURCE)
        dest.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(texture, dest)
    model = load_model("block/traffic_controller.json")
    model.update({"parent": "minecraft:block/block", "render_type": "minecraft:cutout"})
    model["textures"]["particle"] = model["textures"]["0"]
    for half, bottom, top in (("lower", 0, 16), ("upper", 16, 32)):
        save_model("traffic_controller_" + half, cabinet_half(model, bottom, top))
    save_model("traffic_controller", model)
    write_json(ASSETS / "blockstates/traffic_controller.json", {"variants": {
        f"facing={facing},half={half}": {"model": f"{NAMESPACE}:block/traffic_controller_{half}", "y": rotation}
        for facing, rotation in DIRECTIONS.items() for half in ("lower", "upper")}})
    write_json(DATA / "loot_table/blocks/traffic_controller.json", {
        "type": "minecraft:block", "pools": [{"rolls": 1,
            "entries": [{"type": "minecraft:item", "name": f"{NAMESPACE}:traffic_controller"}],
            "conditions": [{"condition": "minecraft:survives_explosion"},
                           {"condition": "minecraft:block_state_property",
                            "block": f"{NAMESPACE}:traffic_controller", "properties": {"half": "lower"}}]}]})
    tag = ROOT / "src/main/resources/data/minecraft/tags/block/mineable/pickaxe.json"
    value = json.loads(tag.read_text(encoding="utf-8"))
    value["values"] = sorted(set(value["values"]) | {f"{NAMESPACE}:traffic_controller"})
    write_json(tag, value)


if __name__ == "__main__":
    main()
