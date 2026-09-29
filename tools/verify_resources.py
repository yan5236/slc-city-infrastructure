"""检查已提交资源的完整性，不需要原始模型包或第三方依赖。"""
import itertools
import json
import struct
from import_control_assets import cabinet_half
from import_models import signal_mounts, signal_translation
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/slcatcityfacilities"
NAMESPACE = "slcatcityfacilities"
BLOCKS = {"parking_card_reader", "parking_server", "license_plate_recognizer", "barrier_rod", "barrier_hinge", "straight_barrier", "folding_barrier", "double_signal_pole", "pole_base", "pole_segment", "arm_segment", "pole_top", "ped_pole", "vertical", "horizontal", "pedestrian", "countdown", "traffic_controller", "pedestrian_countdown_top", "pedestrian_countdown_bottom"}
HIDDEN_BLOCKS = {"license_plate_recognizer", "barrier_part", "straight_barrier", "folding_barrier", "pole_signal"}
TOOLS = {"parking_card", "plate_configurator", "angle_rotator", "model_transformer", "configuration_wrench", "signal_linker"}


def read(path):
    """解析 UTF-8 资源，并在损坏或缺失时直接报告对应文件。"""
    return json.loads(path.read_text(encoding="utf-8"))


def local_model(reference):
    """把模组内模型标识映射到文件，原版父模型交给游戏校验。"""
    namespace, name = reference.split(":", 1)
    if namespace == "minecraft":
        return None
    assert namespace == NAMESPACE, reference
    path = ASSETS / "models" / (name + ".json")
    assert path.is_file(), path
    return path


def verify_model(path, stack=()):
    """递归解析模型父链和材质槽，拒绝循环引用、丢失纹理及未解析槽位。"""
    assert path not in stack, path
    model = read(path)
    textures = {}
    if "parent" in model:
        parent = local_model(model["parent"])
        if parent:
            textures.update(verify_model(parent, stack + (path,)))
    textures.update(model.get("textures", {}))
    if model.get("parent") not in ("minecraft:item/handheld", "minecraft:item/generated"):
        assert "particle" in textures, (path, "particle")
    for value in textures.values():
        seen = set()
        while value.startswith("#"):
            assert value not in seen and value[1:] in textures, (path, value)
            seen.add(value)
            value = textures[value[1:]]
        namespace, name = value.split(":", 1)
        assert namespace == NAMESPACE, (path, value)
        assert (ASSETS / "textures" / (name + ".png")).is_file(), (path, value)
    for element in model.get("elements", []):
        for face in element["faces"].values():
            assert face["texture"][1:] in textures, (path, face)
    return textures


def main():
    """验证物品、方块资源链、停车设施独立外观、掉落表及品牌名称，并输出计数。"""
    assert {p.stem for p in (ASSETS / "items").glob("*.json")} == BLOCKS | TOOLS
    assert {p.stem for p in (ASSETS / "blockstates").glob("*.json")} == BLOCKS | HIDDEN_BLOCKS
    for path in ASSETS.rglob("*.json"):
        read(path)
    models = list((ASSETS / "models").rglob("*.json"))
    for path in models:
        verify_model(path)
    combinations = itertools.product(("north", "east", "south", "west"), signal_mounts(),
                                     ("circle", "left", "straight", "right", "uturn"),
                                     ("off", "red", "yellow", "green"))
    expected = {f"facing={f},mount={m},pattern={p},phase={s}" for f, m, p, s in combinations}
    for name in BLOCKS | HIDDEN_BLOCKS:
        variants = read(ASSETS / "blockstates" / (name + ".json"))["variants"]
        if name in ("vertical", "horizontal", "pole_signal"):
            assert set(variants) == expected, name
        elif name in ("pedestrian", "countdown", "pedestrian_countdown_top", "pedestrian_countdown_bottom"):
            phases = ("off", "red", "green") if name.startswith("pedestrian") else ("off", "red", "yellow", "green")
            extra = set()
            for facing, mount, phase in itertools.product(("north", "east", "south", "west"), signal_mounts(), phases):
                for number in (range(100) if name == "countdown" else (None,)):
                    key = f"facing={facing},mount={mount},"
                    if number is not None:
                        key += f"number={number},"
                    extra.add(key + f"phase={phase}")
            assert set(variants) == extra, name
        elif name == "barrier_part":
            assert set(variants) == {"connected=false"} | {f"connected=true,facing={d},braced={b},mirrored={m}" for d in ("north","east","south","west") for b in ("true","false") for m in ("true","false")}, name
        elif name in ("barrier_rod","barrier_hinge"):
            assert set(variants) == {f"facing={d},phase={p},braced={b},mirrored={m}" for d in ("north","east","south","west") for p in range(4) for b in ("true","false") for m in ("true","false")}, name
        elif name in ("traffic_controller", "license_plate_recognizer", "parking_server", "parking_card_reader"):
            assert set(variants) == {f"facing={d},half={h}" for d in ("north", "east", "south", "west")
                                     for h in ("lower", "upper")}
        else:
            assert set(variants) == {"facing=" + d for d in ("north", "east", "south", "west")}, name
        for value in variants.values():
            model_path = local_model(value["model"])
            if "_mount_" in model_path.stem:
                mount = model_path.stem.rsplit("_mount_", 1)[1]
                assert read(model_path)["transform"]["translation"] == signal_translation(mount, signal_mounts()[mount])
        if name not in HIDDEN_BLOCKS:
            item = read(ASSETS / "items" / (name + ".json"))["model"]
            assert item["type"] == "minecraft:model"
            local_model(item["model"])
        loot = read(ROOT / "src/main/resources/data/slcatcityfacilities/loot_table/blocks" / (name + ".json"))
        if name == "barrier_part":
            assert loot["pools"] == []
            continue
        assert loot["pools"][0]["entries"][0]["name"] == NAMESPACE + ":" + ({"pole_signal":"vertical", "folding_barrier":"straight_barrier"}.get(name,name))
    for phase, number in itertools.product(("red", "yellow", "green"), range(100)):
        model = read(ASSETS / "models/block" / f"countdown_{phase}_{number:02}.json")
        assert model["textures"]["digit0"] == f"{NAMESPACE}:block/digit_{phase}_{number // 10}"
        assert model["textures"]["digit1"] == f"{NAMESPACE}:block/digit_{phase}_{number % 10}"
    # 动态内嵌材质不在静态模型引用链里，单独检查红绿两套透明数字是否齐全。
    for color, number in itertools.product(("red", "green"), range(10)):
        texture = ASSETS / "textures/block" / f"embedded_digit_{color}_{number}.png"
        assert texture.is_file(), texture
    off = read(ASSETS / "models/block/countdown_off.json")["textures"]
    assert off == {"digit0": f"{NAMESPACE}:block/digit_off", "digit1": f"{NAMESPACE}:block/digit_off"}
    for name, height in (("pedestrian_countdown_top", 10.55), ("pedestrian_countdown_bottom", 5.45)):
        base = read(ASSETS / "models/block" / (name + ".json"))
        lenses = [e for e in base["elements"] if e["name"] == "pedestrian_lens"]
        assert len(lenses) == 1, name
        for index, center_x in ((0, 9.025), (1, 6.975)):
            digit = next(e for e in base["elements"] if e["name"] == f"digit_{index}")
            assert abs((digit["from"][0] + digit["to"][0]) / 2 - center_x) < 0.00001
            assert abs((digit["from"][1] + digit["to"][1]) / 2 - height) < 0.00001
            assert digit["faces"]["north"]["texture"] == f"#digit{index}"
            assert base["textures"][f"digit{index}"] == f"{NAMESPACE}:block/digit_off"
        for phase, texture in (("red", "stop_red"), ("green", "walk_green"), ("off", "off")):
            state = read(ASSETS / "models/block" / f"{name}_{phase}.json")
            assert state["textures"] == {"lamp0": f"{NAMESPACE}:block/{texture}"}
    for name in TOOLS:
        item = read(ASSETS / "items" / (name + ".json"))["model"]
        assert item["type"] == "minecraft:model"
        local_model(item["model"])
    for half, height in (("lower", 16), ("upper", 11.4)):
        elements = read(ASSETS / "models/block" / f"traffic_controller_{half}.json")["elements"]
        assert all(0 <= e["from"][1] < e["to"][1] <= height + 0.00001 for e in elements)
    server = read(ASSETS / "models/block/parking_server.json")
    assert set(server["textures"].values()) == {f"{NAMESPACE}:block/parking_server"}
    assert read(ASSETS / "models/item/parking_server.json")["parent"] == f"{NAMESPACE}:block/parking_server"
    assert read(ASSETS / "models/item/plate_configurator.json")["textures"]["layer0"] == f"{NAMESPACE}:item/plate_configurator"
    for half, bottom, top in (("lower", 0, 16), ("upper", 16, 32)):
        part = read(ASSETS / "models/block" / f"parking_server_{half}.json")
        assert part["elements"] == cabinet_half(server, bottom, top)["elements"]
        assert all(0 <= e["from"][1] < e["to"][1] <= (16 if half == "lower" else 11.4) + 0.00001 for e in part["elements"])
        for facing, rotation in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            assert read(ASSETS / "blockstates/parking_server.json")["variants"][f"facing={facing},half={half}"] == {
                "model": f"{NAMESPACE}:block/parking_server_{half}", "y": rotation}
    for texture, size in (("block/parking_server", 64), ("item/plate_configurator", 32)):
        png = (ASSETS / "textures" / (texture + ".png")).read_bytes()
        assert png[:8] == b"\x89PNG\r\n\x1a\n" and struct.unpack(">II", png[16:24]) == (size, size)
    # 新物品只包含原杆和两道横撑，原杆几何与纹理保持不变。
    pole = read(ASSETS / "models/block/double_signal_pole.json")
    original = read(ASSETS / "models/block/pole_segment.json")
    assert len(pole["elements"]) == 5
    for before, after in zip(original["elements"], pole["elements"][:3]):
        assert before["from"] == after["from"] and before["to"] == after["to"]
        assert before["faces"] == after["faces"]
    assert all(0 <= e["from"][0] < e["to"][0] <= 16 for e in pole["elements"])
    for rail in pole["elements"][3:]:
        assert abs(rail["from"][0] + rail["to"][0] - 16) < 0.00001
    assert not (ASSETS / "items/pole_signal.json").exists()
    for language in ("zh_cn", "en_us"):
        labels = read(ASSETS / "lang" / (language + ".json"))
        assert labels["itemGroup.slcatcityfacilities"] == ("slcat的城市设施" if language == "zh_cn" else "SLCat City Facilities")
        assert all("block.slcatcityfacilities." + name in labels for name in BLOCKS)
        assert all("item.slcatcityfacilities." + name in labels for name in TOOLS)
    print(f"Verified {len(BLOCKS | HIDDEN_BLOCKS)} blocks / {len(BLOCKS | TOOLS)} items, {sum(len(read(p)["variants"]) for p in (ASSETS / "blockstates").glob("*.json"))} block variants, {len(models)} models and their textures.")


if __name__ == "__main__":
    main()
