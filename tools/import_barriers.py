"""将修色后的 Blockbench 道闸转换为原生运行资源，不依赖 GeckoLib。"""
import base64
import json
import shutil
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT.parent / "道闸模型"
ASSETS = ROOT / "src/main/resources/assets/slcatcityfacilities"


def write(path, value):
    """以 UTF-8 写入确定性的 JSON，自动创建父目录。"""
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")


def convert(name, filename):
    """保留源模型面 UV、关节和动画曲线，生成运行时几何、机箱及物品模型。"""
    source = SOURCE / filename
    model = json.loads(source.read_text(encoding="utf-8"))
    elements = {e["uuid"]: e for e in model["elements"]}
    assert all(not any(e.get("rotation", [0, 0, 0])[:2]) for e in elements.values()), "Only source Z-axis cube rotations are supported"
    bones = []

    def visit(group):
        """按源骨骼递归收集立方体，保持每个关节的独立旋转原点。"""
        cubes = [elements[c] for c in group["children"] if isinstance(c, str)]
        if cubes:
            bones.append({"name": group["name"], "pivot": group["origin"], "cubes": [
                {"from": c["from"], "to": c["to"], "pivot": c.get("origin", c["from"]), "rotation": c.get("rotation", [0, 0, 0]), "faces": {f: v["uv"] for f, v in c["faces"].items()}}
                for c in cubes]})
        for child in group["children"]:
            if isinstance(child, dict):
                visit(child)

    visit(model["outliner"][0])
    animation = next(a for a in model["animations"] if a["name"].endswith(".raise"))
    arm = next(a for a in animation["animators"].values() if a["name"] == "arm")
    keys = sorted((k["time"] * 20, float(k["data_points"][0]["z"])) for k in arm["keyframes"])
    angles = []
    for tick in range(41):
        left, right = next((a, b) for a, b in zip(keys, keys[1:]) if a[0] <= tick <= b[0])
        angles.append(left[1] + (right[1] - left[1]) * (tick - left[0]) / (right[0] - left[0]))
    write(ASSETS / "barriers" / (name + ".json"), {"angles": angles, "bones": bones})
    texture = base64.b64decode(model["textures"][0]["source"].split(",", 1)[1])
    (ASSETS / "textures/block" / (name + ".png")).write_bytes(texture)
    (SOURCE / "assets/barriergates/textures/block" / (name + ".png")).write_bytes(texture)
    destination = ROOT / "models/barriers" / filename
    destination.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy2(source, destination)
    for folder in ("geo", "animations"):
        for path in (SOURCE / "assets/barriergates" / folder).glob(name + ".*.json"):
            target = ASSETS / folder / path.name
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(path, target)
    tex = {"particle": f"slcatcityfacilities:block/{name}", "0": f"slcatcityfacilities:block/{name}"}
    cabinet = next(b for b in bones if b["name"] == "cabinet")

    def vanilla(cube, scale=1):
        """平移至方块中心，并将 512 像素 UV 换算到原生 16 单位坐标。"""
        # ponytail: 小物品图标使用轴对齐斜撑，世界杆件保留精确旋转；需放大展示图标时再增加专用物品渲染。
        return {"from": [cube["from"][i] * scale + (8 if i != 1 else 0) for i in range(3)],
                "to": [cube["to"][i] * scale + (8 if i != 1 else 0) for i in range(3)],
                "faces": {f: {"uv": [x / 32 for x in uv], "texture": "#0"} for f, uv in cube["faces"].items()}}

    write(ASSETS / "models/block" / (name + ".json"), {"textures": tex, "elements": [vanilla(c) for c in cabinet["cubes"]]})
    write(ASSETS / "models/item" / (name + ".json"), {"parent": "minecraft:block/block", "textures": tex,
          "elements": [vanilla(c, .7) for c in cabinet["cubes"]],
          "display": {"gui": {"rotation": [25, -35, 0], "translation": [-4, 0, 0], "scale": [1.5, 1.5, 1.5]}}})
    write(ASSETS / "items" / (name + ".json"), {"model": {"type": "minecraft:model", "model": f"slcatcityfacilities:item/{name}"}})
    write(ASSETS / "blockstates" / (name + ".json"), {"variants": {"facing=" + d: {"model": f"slcatcityfacilities:block/{name}", "y": i * 90}
          for i, d in enumerate(("north", "east", "south", "west"))}})
    write(ROOT / "src/main/resources/data/slcatcityfacilities/loot_table/blocks" / (name + ".json"),
          {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"slcatcityfacilities:{'straight_barrier' if name == 'folding_barrier' else name}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def rod_segments(geometry):
    """按原比例裁切红白周期，机构外移 0.5 单位避免内侧支撑穿入机箱；第四相位兼容旧存档。"""
    arm = next(b for b in geometry["bones"] if b["name"] == "arm")
    beam = max(arm["cubes"], key=lambda c: c["to"][0] - c["from"][0])
    width = beam["to"][0] - beam["from"][0]
    bones = []
    for name, start, length in [("connector", 0, 8)] + [(f"rod_{i}", 8 + 16*i, 16) for i in range(4)]:
        cubes, offset = [], 0
        while offset < length:
            phase = (start + offset) % 12
            size = min(length-offset, 12-phase)
            faces = {}
            for face, source_uv in beam["faces"].items():
                u, v, U, V = source_uv
                if face in ("north", "south", "up", "down"):
                    a, b = (4+phase)/width, (4+phase+size)/width
                    if face == "north": a, b = 1-b, 1-a
                    faces[face] = [u+(U-u)*a, v, u+(U-u)*b, V]
                else: faces[face] = list(source_uv)
            cubes.append({"from": [offset, 17, -7], "to": [offset+size, 19, -5],
                          "pivot": [0,18,-5.5], "rotation": [0,0,0], "faces": faces})
            offset += size
        bones.append({"name": name, "pivot": [0,18,-5.5], "cubes": cubes})
    write(ASSETS / "barriers/modular_rod.json", {"angles": geometry["angles"], "bones": bones})
    return bones


def mirror_model(name):
    """围绕本格中线反射 Z 深度并交换南北面；与反向方块朝向组合后轴座保持在原来一面。"""
    data = json.loads((ASSETS / "models/block" / (name+".json")).read_text(encoding="utf-8"))
    for cube in data["elements"]:
        cube["from"][2], cube["to"][2] = 16-cube["to"][2], 16-cube["from"][2]
        faces = cube["faces"]
        north, south = faces.pop("north", None), faces.pop("south", None)
        if north is not None: faces["south"] = north
        if south is not None: faces["north"] = south
        for face in faces.values():
            if face.get("cullface") in ("north", "south"):
                face["cullface"] = "south" if face["cullface"] == "north" else "north"
    write(ASSETS / "models/block" / (name+"_mirrored.json"), data)


def modular_models(geometry):
    """生成静态杆及外移 0.5 单位的支撑，保持与运动碰撞一致；折臂五金由实体渲染。"""
    segments = rod_segments(geometry)
    folded = json.loads((ASSETS / "barriers/folding_barrier.json").read_text(encoding="utf-8"))
    rails = next(b for b in folded["bones"] if b["name"] == "linkage")["cubes"]
    for name in ("barrier_rod", "barrier_hinge"):
        variants = {}
        for phase in range(4):
            for braced in (False, True):
                elements = []
                for cube in segments[phase+1]["cubes"]:
                    faces = {f: {"uv": [x/32 for x in uv], "texture": "#0"} for f, uv in cube["faces"].items()}
                    # 内部分片不重复绘制端面；方块外端交给相邻杆的 skipRendering 决定。
                    if cube["from"][0] > 0: faces.pop("west")
                    else: faces["west"]["cullface"] = "west"
                    if cube["to"][0] < 16: faces.pop("east")
                    else: faces["east"]["cullface"] = "east"
                    elements.append({"from": [cube["from"][0],1,1], "to": [cube["to"][0],3,3], "faces": faces})
                if braced:
                    for rail in rails:
                        elements.append({"from": [0,rail["from"][1]-16,rail["from"][2]+8],
                                         "to": [16,rail["to"][1]-16,rail["to"][2]+8],
                                         "faces": {f: {"uv": [x/32 for x in uv], "texture": "#metal",
                                              **({"cullface": f} if f in ("east","west") else {})} for f,uv in rail["faces"].items()}})
                model_name = f"{name}_{phase}_{int(braced)}"
                write(ASSETS / "models/block" / (model_name+".json"), {"textures": {
                      "particle": "slcatcityfacilities:block/straight_barrier", "0": "slcatcityfacilities:block/straight_barrier",
                      "metal": "slcatcityfacilities:block/folding_barrier"}, "elements": elements})
                mirror_model(model_name)
                for mirrored in (False,True):
                    for i,d in enumerate(("north","east","south","west")):
                        variants[f"facing={d},phase={phase},braced={str(braced).lower()},mirrored={str(mirrored).lower()}"] = {
                            "model": "slcatcityfacilities:block/"+model_name+("_mirrored" if mirrored else ""),"y":i*90}
        write(ASSETS / "models/block" / (name+".json"), {"parent": f"slcatcityfacilities:block/{name}_0_0"})
        write(ASSETS / "models/item" / (name+".json"), {"parent": "slcatcityfacilities:block/"+name})
        write(ASSETS / "items" / (name+".json"), {"model": {"type":"minecraft:model","model":"slcatcityfacilities:item/"+name}})
        write(ASSETS / "blockstates" / (name+".json"), {"variants":variants})
        write(ROOT / "src/main/resources/data/slcatcityfacilities/loot_table/blocks" / (name+".json"),
              {"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"slcatcityfacilities:"+name}],
                "conditions":[{"condition":"minecraft:survives_explosion"}]}]})

def connector_models(geometry):
    """生成静止连接段；复用修正后的折臂支撑和轴座，仅直杆源主轴额外外移，保持区块光照。"""
    data = json.loads((ASSETS / "barriers/modular_rod.json").read_text(encoding="utf-8"))
    shaft = next(b for b in geometry["bones"] if b["name"] == "arm")["cubes"][0]
    folded = json.loads((ASSETS / "barriers/folding_barrier.json").read_text(encoding="utf-8"))
    rails = next(b for b in folded["bones"] if b["name"] == "linkage")["cubes"]
    mounts = next(b for b in folded["bones"] if b["name"] == "linkage_mount")["cubes"]
    variants = {"connected=false": {"model":"slcatcityfacilities:block/barrier_part"}}
    for braced in (False,True):
        elements = []
        for cube in data["bones"][0]["cubes"] + [shaft] + (rails + mounts if braced else []):
            is_rail = cube in rails
            shift = .5 if cube is shaft else 0
            end = [8,cube["to"][1],cube["to"][2]] if is_rail else cube["to"]
            elements.append({"from":[cube["from"][0]+8,cube["from"][1]-16,cube["from"][2]+8-shift],
                             "to":[end[0]+8,end[1]-16,end[2]+8-shift],
                             "faces":{f:{"uv":[x/32 for x in uv],"texture":"#metal" if is_rail or cube in mounts else "#0",
                                       **({"cullface":"east"} if f=="east" and end[0]==8 else {})} for f,uv in cube["faces"].items()}})
        name = "barrier_connector_"+str(int(braced))
        write(ASSETS / "models/block" / (name+".json"), {"textures":{"particle":"slcatcityfacilities:block/straight_barrier",
              "0":"slcatcityfacilities:block/straight_barrier","metal":"slcatcityfacilities:block/folding_barrier"},"elements":elements})
        mirror_model(name)
        for mirrored in (False,True):
            for i,d in enumerate(("north","east","south","west")):
                variants[f"connected=true,facing={d},braced={str(braced).lower()},mirrored={str(mirrored).lower()}"]={
                    "model":"slcatcityfacilities:block/"+name+("_mirrored" if mirrored else ""),"y":i*90}
    write(ASSETS / "blockstates/barrier_part.json", {"variants":variants})


def main():
    """更新机箱、按原比例裁切的杆节、折臂材质及双语名称，制作源必须已保存。"""
    for name, filename in (("straight_barrier", "直杆道闸.bbmodel"), ("folding_barrier", "90度折臂道闸.bbmodel")):
        convert(name, filename)
    write(ASSETS / "models/block/barrier_part.json", {"textures": {"particle": "slcatcityfacilities:block/straight_barrier"}, "elements": []})
    write(ASSETS / "blockstates/barrier_part.json", {"variants": {"": {"model": "slcatcityfacilities:block/barrier_part"}}})
    write(ROOT / "src/main/resources/data/slcatcityfacilities/loot_table/blocks/barrier_part.json", {"type": "minecraft:block", "pools": []})
    geometry = json.loads((ASSETS / "barriers/straight_barrier.json").read_text(encoding="utf-8"))
    modular_models(geometry)
    connector_models(geometry)
    for lang, labels in (("zh_cn", ["道闸主机", "道闸主机", "道闸运动空间", "闸杆方块", "90°折臂关节"]),
                         ("en_us", ["Barrier Motor", "Barrier Motor", "Barrier Motion Space", "Barrier Rod", "90 Degree Folding Joint"])):
        path = ASSETS / "lang" / (lang + ".json")
        data = json.loads(path.read_text(encoding="utf-8"))
        for name, label in zip(("straight_barrier", "folding_barrier", "barrier_part", "barrier_rod", "barrier_hinge"), labels):
            data["block.slcatcityfacilities." + name] = label
        write(path, data)



if __name__ == "__main__":
    main()
