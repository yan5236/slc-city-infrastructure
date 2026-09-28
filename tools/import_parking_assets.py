"""从 Blockbench 原稿导出停车设施资源；复用现有双格柜体裁切逻辑。"""
import base64
import copy
import json
from import_control_assets import cabinet_half, save_model
from import_models import ASSETS, ROOT, write_json

SOURCE = ROOT / "models/parking"


def main():
    """提取原稿内嵌 PNG，并写出服务器上下半模型及配置器引用；不改注册或业务逻辑。"""
    for name, folder in (("parking_server", "block"), ("plate_configurator", "item")):
        project = json.loads((SOURCE / (name + ".bbmodel")).read_text(encoding="utf-8"))
        source = project["textures"][0]["source"]
        assert source.startswith("data:image/png;base64,"), name
        (ASSETS / "textures" / folder / (name + ".png")).write_bytes(
            base64.b64decode(source.split(",", 1)[1], validate=True))
    model = json.loads((SOURCE / "parking_server.json").read_text(encoding="utf-8"))
    model["parent"] = "minecraft:block/block"
    model["display"] = {
        "gui": {"rotation": [30, 225, 0], "translation": [0, -2.5, 0], "scale": [0.45] * 3},
        "ground": {"translation": [0, 3, 0], "scale": [0.25] * 3},
        "fixed": {"rotation": [0, 180, 0], "translation": [0, -2.5, 0], "scale": [0.45] * 3},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 1.5, 0], "scale": [0.35] * 3},
        "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, -1, 0], "scale": [0.35] * 3},
        "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, -1, 0], "scale": [0.35] * 3},
    }
    for half, bottom, top in (("lower", 0, 16), ("upper", 16, 32)):
        save_model("parking_server_" + half, cabinet_half(model, bottom, top))
    save_model("parking_server", copy.deepcopy(model))
    state_path = ASSETS / "blockstates/parking_server.json"
    states = json.loads(state_path.read_text(encoding="utf-8"))
    for variant, entry in states["variants"].items():
        half = variant.rsplit("half=", 1)[1]
        entry["model"] = "slcatcityfacilities:block/parking_server_" + half
    write_json(state_path, states)
    write_json(ASSETS / "models/item/parking_server.json", {"parent": "slcatcityfacilities:block/parking_server"})
    write_json(ASSETS / "models/item/plate_configurator.json", {
        "parent": "minecraft:item/handheld",
        "textures": {"layer0": "slcatcityfacilities:item/plate_configurator"}})


if __name__ == "__main__":
    main()
