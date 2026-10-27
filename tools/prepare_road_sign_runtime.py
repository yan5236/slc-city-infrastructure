"""将本地制作源转换为可提交、随模组打包的运行资源；不打包工程和验收预览。"""
import json
import shutil
import copy
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "assets/road-signs"
MODELS = ROOT / "models/road_signs"
OUT = ROOT / "src/main/resources"
ASSETS = OUT / "assets/slcatcityfacilities"


def write(path, value):
    """以 UTF-8 保存确定性的 JSON，创建必要父目录。"""
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")


def mesh(path):
    """读取米制 OBJ 并保留材质、UV、法线；悬臂另保留刚性部件角色，便于改变高度时维持圆管直径。"""
    positions, uvs, normals, groups = [], [], [], {}
    materials = {}
    name = None
    for line in path.with_suffix(".mtl").read_text(encoding="utf-8").splitlines():
        if line.startswith("newmtl "):
            name = line[7:]
        elif line.startswith("map_Kd "):
            materials[name] = Path(line[7:]).name
    material = "none"
    part, part_index = "", 0
    articulated = path.stem.startswith("cantilever_")
    for line in path.read_text(encoding="utf-8").splitlines():
        fields = line.split()
        if not fields:
            continue
        if fields[0] == "o":
            part, part_index = " ".join(fields[1:]), part_index + 1
        elif fields[0] == "v":
            positions.append(list(map(float, fields[1:4])))
        elif fields[0] == "vt":
            uvs.append(list(map(float, fields[1:3])))
        elif fields[0] == "vn":
            normals.append(list(map(float, fields[1:4])))
        elif fields[0] == "usemtl":
            material = fields[1]
        elif fields[0] == "f":
            texture = materials.get(material)
            if texture is None:
                raise ValueError(f"Untextured face: {path} / {material}")
            vertices = []
            for item in fields[1:]:
                p, t, n = map(int, item.split("/"))
                vertices.append(positions[p-1] + [uvs[t-1][0], 1-uvs[t-1][1]] + normals[n-1])
            target = groups.setdefault((texture, part, part_index) if articulated else (texture, "", 0), [])
            for index in range(1, len(vertices)-1):
                for vertex in [vertices[0], vertices[index], vertices[index+1], vertices[index+1]]:
                    target.extend(round(v, 7) for v in vertex)
    result = []
    for (texture, name, _), values in groups.items():
        group = {"texture": texture, "vertices": values}
        if articulated:
            center = (min(values[1::8]) + max(values[1::8])) / 2
            group["part"] = "shaft" if name == "立柱段" else "brace" if name == "斜撑" else "upper" if center > .5 else "lower"
        result.append(group)
    return result, positions


def icon(groups, target):
    """按真实网格生成等轴测物品图标，深度排序与法线明暗让杆架可辨认。"""
    polygons = []
    for group in groups:
        texture = Image.open(MODELS / group["texture"]).convert("RGB")
        values = group["vertices"]
        for index in range(0, len(values), 32):
            vertices = [values[index+i:index+i+8] for i in (0, 8, 16)]
            points = [(v[0]*.866-v[2]*.866, -v[1]+(v[0]+v[2])*.35) for v in vertices]
            u, v = vertices[0][3:5]
            color = texture.getpixel((min(texture.width-1, max(0, int(u*texture.width))), min(texture.height-1, max(0, int(v*texture.height)))))
            normal = vertices[0][5:8]
            light = .6 + .4 * abs(normal[0]*.4+normal[1]*.8+normal[2]*.4)
            polygons.append((sum(v[0]+v[2]+v[1]*.3 for v in vertices), points, tuple(int(c*light) for c in color)))
    points = [point for _, polygon, _ in polygons for point in polygon]
    x0, y0 = min(p[0] for p in points), min(p[1] for p in points)
    x1, y1 = max(p[0] for p in points), max(p[1] for p in points)
    scale = 112 / max(x1-x0, y1-y0)
    result = Image.new("RGBA", (128, 128))
    draw = ImageDraw.Draw(result)
    for _, polygon, color in sorted(polygons, reverse=True):
        draw.polygon([(64+(x-(x0+x1)/2)*scale, 64+(y-(y0+y1)/2)*scale) for x, y in polygon], fill=color+(255,))
    target.parent.mkdir(parents=True, exist_ok=True)
    result.save(target)


def feedback_parts(catalog, models, runtime):
    """补齐蓝黄小牌、出口编号及两公里出口预告；复用既有素材，编号、文字、白椭圆和箭头保持独立可编辑。"""
    small = next(model for model in models if model["id"] == "board_auxiliary_rectangle")
    for color, title in (("blue", "蓝底白框小矩形牌"), ("yellow", "黄底黑框小矩形牌")):
        if color == "yellow":
            shutil.copyfile(runtime / "boards/panel_yellow.png", runtime / "boards/yellow_rectangle.png")
            catalog["boards"].append({"id": "yellow_rectangle", "name": title, "kind": "board", "png": "boards/yellow_rectangle.png"})
        model = copy.deepcopy(small)
        model.update(id="board_" + color + "_rectangle", name=title)
        models.append(model)
    for suffix, title, number in (("number", "高速出口编号（普通出口）", "119"), ("split", "高速出口编号（A-B 出口）", "180A-B"), ("left", "高速出口编号（左出口）", "272")):
        split = suffix == "split"
        layers = [{"type": "board", "asset": "green_rectangle", "width": 1024, "height": 512},
                  {"type": "ellipse", "x": 340 if split else 390, "y": 62, "width": 630 if split else 580, "height": 388, "color": "#ffffff"}]
        if suffix == "left":
            layers.append({"type": "text", "text": "左", "x": 200, "y": 166, "width": 100, "size": 100, "color": "#ffffff"})
        layers.extend([{"type": "text", "text": "出口", "x": 180 if split else 200, "y": 316 if suffix == "left" else 256, "width": 220, "size": 112, "color": "#ffffff"},
                       {"type": "text", "text": number, "x": 655 if split else 680, "y": 256, "width": 520 if split else 400, "size": 148 if split else 240, "color": "#168844"}])
        template = {"id": "expressway_exit_" + suffix, "name": title, "canvas": [1024, 512], "layers": layers}
        path = "templates/" + template["id"] + ".json"
        write(runtime / path, template)
        catalog["templates"].append({"id": template["id"], "name": title, "path": path})
    advance = {"id": "expressway_exit_advance", "name": "高速出口预告（2 km）", "canvas": [1536, 1536], "layers": [
        {"type": "board", "asset": "green_rectangle", "width": 1536, "height": 1536},
        {"type": "board", "asset": "route_red", "x": 465, "y": 150, "width": 606, "height": 350},
        {"type": "text", "text": "G204", "x": 768, "y": 325, "width": 490, "size": 220, "color": "#ffffff"},
        {"type": "text", "text": "如皋  海安", "x": 768, "y": 820, "width": 1240, "size": 240, "color": "#ffffff"},
        {"type": "text", "text": "2", "x": 350, "y": 1210, "width": 220, "size": 350, "color": "#ffffff"},
        {"type": "text", "text": "km", "x": 620, "y": 1270, "width": 260, "size": 160, "color": "#ffffff"},
        {"type": "path", "x": 1080, "y": 1040, "width": 230, "height": 230, "stroke": 0.19, "arrow": True, "points": [[0, 1], [1, 0]], "color": "#ffffff"}]}
    path = "templates/expressway_exit_advance.json"
    write(runtime / path, advance)
    catalog["templates"].append({"id": advance["id"], "name": advance["name"], "path": path})


def main():
    """生成随包部件与模板；白色拼板及蓝黄小牌复用既有金属网格，旧部件身份全部保留。"""
    catalog = json.loads((SOURCE / "catalog.json").read_text(encoding="utf-8"))
    models = json.loads((MODELS / "catalog.json").read_text(encoding="utf-8"))["models"]
    runtime = ASSETS / "road_signs"
    runtime.mkdir(parents=True, exist_ok=True)
    for folder in ("symbols", "boards", "overlays", "templates"):
        if (SOURCE / folder).exists():
            shutil.copytree(SOURCE / folder, runtime / folder, dirs_exist_ok=True, ignore=shutil.ignore_patterns("*.svg"))
    # 白板不另建金属结构，仅复用同尺寸中间板块和现有白色底板资源。
    white = copy.deepcopy(next(model for model in models if model["id"] == "board_blue_middle_center"))
    white.update(id="board_white_middle_center", name="白色大牌通用板块")
    models.append(white)
    for name, kind in (("white_rectangle", "board"), ("white_middle_center", "tile")):
        shutil.copyfile(runtime / "boards/panel_white.png", runtime / "boards" / (name + ".png"))
        catalog["boards"].append({"id": name, "name": "白色矩形底板" if kind == "board" else "白色大牌通用板块", "kind": kind, "png": "boards/" + name + ".png"})
    for template in (
        {"id": "no_stopping", "name": "禁止停车（红圈蓝底红叉）", "canvas": [512, 512], "layers": [{"type": "board", "asset": "no_parking_circle"}, {"type": "board", "asset": "prohibition_cross"}]},
        {"id": "green_road_name", "name": "绿底道路名称小牌", "canvas": [512, 256], "layers": [{"type": "board", "asset": "green_rectangle", "width": 512, "height": 256}, {"type": "text", "text": "示例路名", "x": 256, "y": 98, "size": 68, "color": "#ffffff"}, {"type": "text", "text": "EXAMPLE ROAD", "x": 256, "y": 185, "size": 24, "color": "#ffffff"}]},
    ):
        path = "templates/" + template["id"] + ".json"
        write(runtime / path, template)
        catalog["templates"].append({"id": template["id"], "name": template["name"], "path": path})
    feedback_parts(catalog, models, runtime)
    entries = []
    for model in models:
        name = model["id"]
        if name == "assembly_showcase":
            continue
        groups, positions = mesh(MODELS / model["obj"])
        if name == "board_white_middle_center":
            for group in groups:
                if group["texture"] == "blue_middle_center.png":
                    group["texture"] = "white_middle_center.png"
        if name in ("board_blue_rectangle", "board_yellow_rectangle"):
            for group in groups:
                if group["texture"] == "auxiliary_rectangle.png":
                    group["texture"] = name[6:] + ".png"
        bounds = [min(v[i] for v in positions) for i in range(3)] + [max(v[i] for v in positions) for i in range(3)]
        entry = dict(model, bounds=bounds)
        entries.append(entry)
        write(runtime / "meshes" / (name + ".json"), groups)
        for group in groups:
            target = ASSETS / "textures/road_signs" / group["texture"]
            target.parent.mkdir(parents=True, exist_ok=True)
            source = runtime / "boards" / group["texture"] if name in ("board_blue_rectangle", "board_yellow_rectangle", "board_white_middle_center") and group["texture"] == name[6:] + ".png" else MODELS / group["texture"]
            shutil.copyfile(source, target)
        block = "sign_" + name
        write(ASSETS / "blockstates" / (block + ".json"), {"variants": {"": {"model": "slcatcityfacilities:block/sign_empty"}}})
        icon_path = "item/road_signs/" + name
        if name.startswith("board_"):
            target = ASSETS / "textures" / (icon_path + ".png")
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(runtime / "boards" / (name[6:] + ".png"), target)
        else:
            icon(groups, ASSETS / "textures" / (icon_path + ".png"))
        write(ASSETS / "models/item" / (block + ".json"), {"parent": "minecraft:item/generated", "textures": {"layer0": "slcatcityfacilities:" + icon_path}})
        write(ASSETS / "items" / (block + ".json"), {"model": {"type": "minecraft:model", "model": "slcatcityfacilities:item/" + block}})
        write(OUT / "data/slcatcityfacilities/loot_table/blocks" / (block + ".json"), {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "slcatcityfacilities:" + block}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    # 物品图必须位于原生 item 图集扫描范围；粒子复用已有金属工具纹理。
    write(ASSETS / "models/block/sign_empty.json", {"textures": {"particle": "slcatcityfacilities:item/configuration_wrench"}, "elements": []})
    catalog["models"] = entries
    catalog["runtime_integrated"] = True
    catalog["stage"] = "runtime"
    write(runtime / "catalog.json", catalog)
    print(json.dumps({"models": len(entries), "symbols": len(catalog["symbols"]), "output": str(OUT)}))


if __name__ == "__main__":
    main()
