"""生成道路工具的规则几何图标与物品映射；Blockbench 标记点模型保持人工源文件。"""
import json
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/slcatcityfacilities"
NAMES = {
    "graphic_crosswalk_warning": ("人行横道预告菱形", "Pedestrian crossing warning diamond"),
    "graphic_distance_chevron": ("折线车距确认标记", "Chevron following-distance marker"),
    "graphic_distance_semicircle": ("半圆车距确认标记", "Semicircle following-distance marker"),
    "graphic_yield_triangle": ("减速让行倒三角", "Yield triangle"),
    "graphic_center_circle": ("圆形中心圈", "Circular center island marking"),
    "graphic_center_diamond": ("菱形中心圈", "Diamond center island marking"),
    "graphic_bicycle": ("非机动车路面图形", "Bicycle pavement symbol"),
    "graphic_shared_bicycle": ("非机共享路面图形", "Shared bicycle pavement symbol"),
    "graphic_e_bicycle": ("电动自行车路面图形", "Electric bicycle pavement symbol"),
    "graphic_pedestrian": ("行人路面图形", "Pedestrian pavement symbol"),
    "graphic_accessible": ("残疾人专用停车位图形", "Accessible parking symbol"),
    "graphic_small_arrow": ("非机动车通行方向箭头", "Bicycle direction arrow"),
    "graphic_pedestrian_arrow": ("行人分道方向箭头", "Pedestrian direction arrow"),
    "graphic_bump_large": ("大型减速丘图案", "Large speed-hump marking"),
    "graphic_bump_small": ("小型减速丘三角", "Small speed-hump triangle"),
    "graphic_bump_warning": ("减速丘预告标记", "Speed-hump advance marking"),
    "graphic_rail_cross": ("铁路道口叉形标记", "Railroad crossing pavement cross"),
    "graphic_prohibit_u_turn": ("禁止掉头路面图形", "No U-turn pavement marking"),
    "graphic_prohibit_left": ("禁止左转路面图形", "No left-turn pavement marking"),
    "graphic_prohibit_right": ("禁止右转路面图形", "No right-turn pavement marking"),
    "marker": ("标线标记点", "Road marking point"),
    "white_dashed": ("白色虚线连接器（2–4）", "White dashed connector (2–4)"),
    "white_dashed_fast": ("白色虚线连接器（6–9）", "White dashed connector (6–9)"),
    "white_dashed_fast_short": ("白色虚线连接器（3–9）", "White dashed connector (3–9)"),
    "white_solid": ("白色实线连接器", "White solid connector"),
    "white_thick_solid": ("白色粗实线连接器", "Thick white solid connector"),
    "yellow_dashed": ("黄色虚线连接器（4–6）", "Yellow dashed connector (4–6)"),
    "yellow_solid": ("黄色实线连接器", "Yellow solid connector"),
    "double_yellow": ("双黄实线连接器", "Double yellow connector"),
    "yellow_mixed": ("黄色左实右虚连接器", "Yellow solid-left dashed-right connector"),
    "yellow_mixed_reverse": ("黄色左虚右实连接器", "Yellow dashed-left solid-right connector"),
    "stop_yield": ("停车让行双实线连接器", "Stop-and-yield double solid connector"),
    "slow_yield": ("减速让行双虚线连接器", "Slow-and-yield double dashed connector"),
    "white_edge_dashed": ("白色密虚线连接器", "White edge dashed connector"),
    "yellow_edge_dashed": ("黄色密虚线连接器", "Yellow edge dashed connector"),
    "stop_200": ("停止线连接器（20 厘米）", "Stop line connector (20 cm)"),
    "stop_300": ("停止线连接器（30 厘米）", "Stop line connector (30 cm)"),
    "stop_400": ("停止线连接器（40 厘米）", "Stop line connector (40 cm)"),
    "tidal_2000": ("潮汐车道连接器（2–4）", "Tidal lane connector (2–4)"),
    "tidal_3000": ("潮汐车道连接器（3–9）", "Tidal lane connector (3–9)"),
    "tidal_6000": ("潮汐车道连接器（6–9）", "Tidal lane connector (6–9)"),
    "remover": ("标线拆除器", "Road marking remover"),
    "arrow_straight": ("直行导向箭头", "Straight arrow"),
    "arrow_left": ("左转导向箭头", "Left turn arrow"),
    "arrow_right": ("右转导向箭头", "Right turn arrow"),
    "arrow_straight_left": ("直行或左转导向箭头", "Straight or left arrow"),
    "arrow_straight_right": ("直行或右转导向箭头", "Straight or right arrow"),
    "arrow_left_right": ("左转或右转导向箭头", "Left or right arrow"),
    "arrow_u_turn": ("掉头导向箭头", "U-turn arrow"),
    "arrow_straight_u_turn": ("直行或掉头导向箭头", "Straight or U-turn arrow"),
    "arrow_left_u_turn": ("左转或掉头导向箭头", "Left or U-turn arrow"),
    "arrow_merge_left": ("向左合流导向箭头", "Merge left arrow"),
    "arrow_merge_right": ("向右合流导向箭头", "Merge right arrow"),
    "region_crosswalk": ("人行横道连接器", "Pedestrian crossing connector"),
    "region_hatch_white": ("白色斜纹导流区连接器", "White hatched area connector"),
    "region_hatch_yellow": ("黄色斜纹导流区连接器", "Yellow hatched area connector"),
    "region_grid": ("白色网状线连接器", "White box junction connector"),
    "region_grid_cross": ("白色简化网状线连接器", "White crossed box connector"),
    "region_v_hatch_white": ("白色 V 型导流区连接器", "White chevron area connector"),
    "region_v_hatch_yellow": ("黄色 V 型导流区连接器", "Yellow chevron area connector"),
    "region_parking": ("停车位连接器", "Parking bay connector"),
    "region_parking_open": ("开口停车位连接器", "Open parking bay connector"),
    "text": ("路面文字", "Road text"),
    "text_stop": ("停车让行停字", "Stop-and-yield text"),
    "text_speed_max": ("最高限速数字", "Maximum speed digits"),
    "text_speed_min": ("最低限速数字", "Minimum speed digits"),
    "text_time": ("路面时间段文字", "Road time-period text"),
    "text_parking_time": ("限时停车时间文字", "Time-limited parking text"),
    "text_speed_sign": ("椭圆限速提示标记", "Elliptical speed sign pavement marking"),
    "region_bicycle_crosswalk": ("非机动车横道连接器", "Bicycle crossing connector"),
    "region_parking_dashed": ("出租车上下客虚线车位", "Dashed taxi drop-off bay"),
    "region_parking_timed": ("限时段停车位", "Time-limited parking bay"),
    "region_parking_gap": ("停车位上下客留空填充区", "Parking clearance hatch area"),
    "left_wait": ("左弯待转区虚线", "Left-turn waiting area dashed line"),
    "lane_change": ("换道线（1–1）", "Lane-change line (1–1)"),
    "bus_bay_dashed": ("港湾引道虚线（1–1）", "Bus-bay approach dashed line (1–1)"),
    "bus_bay_solid": ("港湾外边缘粗实线", "Bus-bay outer edge solid line"),
    "dedicated_200": ("专用车道虚线（20 厘米，5–1）", "Dedicated lane dashed line (20 cm, 5–1)"),
    "dedicated_250": ("专用车道虚线（25 厘米，5–1）", "Dedicated lane dashed line (25 cm, 5–1)"),
    "exit_dashed": ("出入口粗虚线（3–3）", "Exit/entrance thick dashed line (3–3)"),
    "exit_solid": ("出入口粗实线", "Exit/entrance thick solid line"),
    "no_parking_curb": ("缘石禁止停放实线", "Curb no-parking solid line"),
    "no_long_parking_curb": ("缘石禁止长时停放虚线", "Curb no-long-parking dashed line"),
    "no_parking_road": ("路面禁止停放双线", "Road no-parking double line"),
    "no_long_parking_road": ("路面禁止长时停放单线", "Road no-long-parking single line"),
    "variable_direction_left": ("可变导向车道左齿线", "Variable-direction lane left teeth"),
    "variable_direction_right": ("可变导向车道右齿线", "Variable-direction lane right teeth"),
    "road_warning_zigzag": ("注意路面状况实折线", "Road condition warning zigzag"),
    "longitudinal_slow_left": ("纵向减速菱形（左）", "Longitudinal slowing diamonds (left)"),
    "longitudinal_slow_right": ("纵向减速菱形（右）", "Longitudinal slowing diamonds (right)"),
    "longitudinal_slow_taper_left": ("纵向减速渐变菱形（左）", "Tapered slowing diamonds (left)"),
    "longitudinal_slow_taper_right": ("纵向减速渐变菱形（右）", "Tapered slowing diamonds (right)"),
    "toll_slow": ("收费广场减速虚线", "Toll plaza slowing dashed line"),
    "transverse_slow": ("横向减速线", "Transverse slowing line"),
    "intersection_white_80": ("非机动车路口白色导向线", "Bicycle intersection white guide line"),
    "intersection_yellow_80": ("非机动车路口黄色导向线", "Bicycle intersection yellow guide line"),
    "intersection_white_150": ("路口白色导向线", "Intersection white guide line"),
    "intersection_yellow_150": ("路口黄色导向线", "Intersection yellow guide line"),
    "repeat_distance_chevron": ("成组折线车距确认标记", "Grouped chevron distance markers"),
    "repeat_distance_semicircle": ("连续半圆车距确认标记", "Repeated semicircle distance markers"),
    "repeat_shared_bicycle": ("连续非机共享路面标记", "Repeated shared bicycle markings"),
    "repeat_small_bump": ("成排小型减速丘标记", "Row of small hump triangles"),
    "repeat_transverse_general": ("一般道路成组横向减速线", "Grouped transverse slowing lines"),
    "repeat_transverse_descent": ("连续下坡成组横向减速线", "Downhill transverse slowing groups"),
    "repeat_toll": ("成组收费广场减速线", "Grouped toll plaza slowing lines"),
}
MESSAGES = {
    "error.slcatcityfacilities.road_surface_conflict": ("该处路面层不连续、缺失或未加载，请补齐路面后重试", "Road layer is disconnected, missing or unloaded; repair the surface and retry"),
    "gui.slcatcityfacilities.road_text_white": ("白色文字", "White text"),
    "gui.slcatcityfacilities.road_text_yellow": ("黄色文字", "Yellow text"),
    "gui.slcatcityfacilities.road_repeat_dimensions": ("组数 / 组间距（毫米；表格预设保持固定）", "Groups / gap (mm; table presets remain fixed)"),
    "gui.slcatcityfacilities.road_graphic_dimensions": ("外框宽 / 长（毫米）", "Overall width / length (mm)"),
    "gui.slcatcityfacilities.road_contour": ("编辑轮廓、插入点与局部平滑", "Edit outline, insert points and smooth corners"),
    "gui.slcatcityfacilities.road_corner_smooth": ("圆滑", "Smooth"),
    "gui.slcatcityfacilities.road_corner_sharp": ("尖角", "Sharp"),
    "gui.slcatcityfacilities.road_contour_remove": ("移出", "Detach"),
    "gui.slcatcityfacilities.road_segment_edit": ("编辑连接段", "Edit connecting segment"),
    "gui.slcatcityfacilities.road_mode_custom": ("自定义", "Custom"),
    "gui.slcatcityfacilities.road_mode_standard": ("国标", "Standard"),
    "gui.slcatcityfacilities.road_editor": ("编辑道路标线", "Edit road marking"),
    "gui.slcatcityfacilities.road_preview": ("更新预览", "Update preview"),
    "gui.slcatcityfacilities.road_custom_preview": ("采用自定义规格", "Use custom specification"),
    "gui.slcatcityfacilities.road_standard": ("国标规格", "Standard specification"),
    "gui.slcatcityfacilities.road_custom": ("自定义规格", "Custom specification"),
    "gui.slcatcityfacilities.road_region_dimensions": ("条纹宽 / 间隔 / 边框宽（毫米）", "Stripe / gap / border (mm)"),
    "gui.slcatcityfacilities.road_line_dimensions": ("线宽 / 节长 / 间隔（毫米）", "Width / dash / gap (mm)"),
    "gui.slcatcityfacilities.road_parking_dimensions": ("宽/长（毫米） / 角度 / 数量", "Width/length (mm) / angle / count"),
    "gui.slcatcityfacilities.road_parking_line": ("车位线宽：%s 毫米", "Bay line: %s mm"),
    "gui.slcatcityfacilities.road_text_dimensions": ("字高 / 字宽 / 纵向间距（毫米）", "Height / width / vertical gap (mm)"),
    "gui.slcatcityfacilities.road_vertical": ("竖向排列", "Vertical"),
    "gui.slcatcityfacilities.road_horizontal": ("横向排列", "Horizontal"),
    "message.slcatcityfacilities.road_point_inserted": ("已沿原曲线插入标记点", "Point inserted along the original curve"),
    "error.slcatcityfacilities.road_closed_rhythm": ("闭环长度不符合当前虚线节距，请调整路线或使用自定义规格", "Closed path does not fit the dash rhythm; adjust the path or use custom specifications"),
    "gui.slcatcityfacilities.road_segment": ("拆除连接段", "Remove connecting segment"),
    "itemGroup.slcatcityfacilities.road_markings": ("道路标线", "Road Markings"),
    "gui.slcatcityfacilities.road_title": ("道路标线草稿", "Road marking draft"),
    "gui.slcatcityfacilities.road_commit": ("完成连接", "Finish"),
    "gui.slcatcityfacilities.road_undo": ("撤回最后一点", "Undo last point"),
    "message.slcatcityfacilities.road_point_created": ("已放置标记点", "Marking point placed"),
    "message.slcatcityfacilities.road_selected": ("已选 %s 个点；潜行右键打开草稿设置", "%s points selected; sneak-use to open draft settings"),
    "message.slcatcityfacilities.road_no_point": ("请瞄准道路标记点", "Aim at a road marking point"),
    "message.slcatcityfacilities.road_ambiguous": ("此处有多个点，请调整准星后选择", "Multiple points here; adjust your aim"),
    "error.slcatcityfacilities.road_geometry": ("标线几何或点序无效，请调整草稿", "Invalid marking geometry or point order; adjust the draft"),
    "error.slcatcityfacilities.road_denied": ("无法修改此处标线：请检查权限、距离及区块加载", "Cannot edit markings here; check access, range and loaded chunks"),
}


def geometry_icon(paints):
    """使用已导出的生产凸片生成缩略图；含孔及多色图案保持，八倍采样减少细线锯齿。"""
    points = [point for paint in paints for point in paint["vertices"]]
    low_x, high_x = min(p["x"] for p in points), max(p["x"] for p in points)
    low_z, high_z = min(p["z"] for p in points), max(p["z"] for p in points)
    scale = min(112 / (high_x - low_x), 112 / (high_z - low_z))
    result = Image.new("RGBA", (128, 128))
    draw = ImageDraw.Draw(result)
    for paint in paints:
        color = paint["color"]
        draw.polygon([(64 + (p["x"] - (low_x + high_x) / 2) * scale,
                       64 + (p["z"] - (low_z + high_z) / 2) * scale) for p in paint["vertices"]],
                     fill=(color >> 16, color >> 8 & 255, color & 255, 255))
    return result.resize((16, 16), Image.Resampling.LANCZOS)
for dash, rhythm in [(2000, "2–4"), (3000, "3–9"), (6000, "6–9")]:
    NAMES["white_mixed_" + str(dash)] = (f"白色左实右虚连接器（{rhythm}）", f"White solid-left dashed-right ({rhythm})")
    NAMES["white_mixed_reverse_" + str(dash)] = (f"白色左虚右实连接器（{rhythm}）", f"White dashed-left solid-right ({rhythm})")


def write_json(path, value):
    """以 UTF-8 写出确定格式的资源，创建所需目录而不改动其他资源。"""
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf8", newline="\n")


def generate():
    """箭头与图形直接使用生产几何，其余工具按类型绘制一次；写出模型与双语键，重复运行保持一致。"""
    geometries = json.loads((ROOT / ".local/road-geometries.json").read_text(encoding="utf8"))
    textures = ASSETS / "textures/item"
    Image.new("RGBA", (16, 16), "white").save(textures / "road_paint.png")
    for name in NAMES:
        item = "road_" + name
        if name != "marker":
            icon = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
            draw = ImageDraw.Draw(icon)
            color = "#ffd52a" if "yellow" in name or "tidal" in name else "#ffffff"
            if name.startswith("graphic_"):
                icon = geometry_icon(geometries["graphics"][name])
            elif name.startswith("arrow_"):
                icon = geometry_icon([{"vertices": geometries["arrows"][name[6:].upper() + "/THREE"], "color": 0xffffff}])
            elif name.startswith("repeat_"):
                for y in (3, 7, 11):
                    if "distance" in name or "bicycle" in name or "bump" in name:
                        draw.line((3, y + 2, 8, y, 13, y + 2), fill=color, width=1)
                    else:
                        draw.line((2, y, 13, y), fill=color, width=1)
            elif name.startswith("region_"):
                if name.startswith("region_parking"):
                    draw.line((3, 3, 3, 13, 12, 13, 12, 3), fill=color, width=2)
                    if name == "region_parking":
                        draw.line((3, 3, 12, 3), fill=color, width=2)
                elif name == "region_crosswalk":
                    for x in [2, 6, 10]:
                        draw.rectangle((x, 3, x+1, 12), fill=color)
                else:
                    draw.rectangle((1, 2, 14, 13), outline=color)
                    for x in range(-8, 10, 4):
                        draw.line((max(2, x+2), min(12, 12+x), min(13, x+13), max(3, 3+x)), fill=color)
            elif name.startswith("text"):
                draw.text((3, 2), "60" if "speed" in name else "T", fill=color)
            elif name == "remover":
                draw.line((3, 3, 12, 12), fill="#ff7465", width=3)
                draw.line((12, 3, 3, 12), fill="#ff7465", width=3)
            else:
                paired = any(part in name for part in ["tidal", "mixed", "double", "yield"])
                for x in ([5, 10] if paired else [7]):
                    dashed = "dashed" in name or "tidal" in name or name == "slow_yield"
                    if "mixed" in name:
                        dashed = x == (5 if "reverse" in name else 10)
                    if dashed:
                        for y in [2, 7, 12]:
                            draw.rectangle((x, y, x+1, min(y+2, 14)), fill=color)
                    else:
                        draw.rectangle((x, 2, x+(3 if "thick" in name or "stop" in name else 1), 14), fill=color)
            icon.save(textures / (item + ".png"))
            write_json(ASSETS / "models/item" / (item + ".json"), {
                "parent": "minecraft:item/generated", "textures": {"layer0": "slcatcityfacilities:item/" + item}})
        write_json(ASSETS / "items" / (item + ".json"), {"model": {"type": "minecraft:model", "model": "slcatcityfacilities:item/" + item}})
    marker_path = ASSETS / "models/item/road_marker.json"
    marker = json.loads(marker_path.read_text(encoding="utf8"))
    marker["textures"] = {"0": "slcatcityfacilities:item/road_marker", "particle": "slcatcityfacilities:item/road_marker"}
    marker["display"] = {"gui": {"rotation": [35, 45, 0], "translation": [0, 4, 0], "scale": [1.5, 1.5, 1.5]}}
    write_json(marker_path, marker)
    for column, locale in enumerate(["zh_cn", "en_us"]):
        path = ASSETS / "lang" / (locale + ".json")
        data = json.loads(path.read_text(encoding="utf8"))
        for name, pair in NAMES.items():
            data["item.slcatcityfacilities.road_" + name] = pair[column]
        for key, pair in MESSAGES.items():
            data[key] = pair[column]
        write_json(path, data)


if __name__ == "__main__":
    generate()
