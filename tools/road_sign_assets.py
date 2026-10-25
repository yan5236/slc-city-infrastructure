"""从指定国标生成独立图形、空白底板与可编辑模板；不写入游戏注册或现有资源。"""
import argparse
import hashlib
import json
from pathlib import Path

import numpy as np
import pypdfium2 as pdfium
from PIL import Image, ImageDraw, ImageFont, ImageOps

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "assets/road-signs"
FONT_PATH = ROOT / "src/main/resources/assets/slcatcityfacilities/font/road_sans_sc_regular.ttf"
COLORS = {"blue": "#1555a2", "green": "#168844", "brown": "#935d30", "yellow": "#ffbf42"}


def write_json(path, value):
    """将可复现的目录数据保存为 UTF-8 JSON，自动建立父目录。"""
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def save_svg(name, body, width=512, height=512):
    """保存不嵌入字体的独立 SVG 底板或覆盖层，返回相对素材目录路径。"""
    target = OUT / "boards" / (name + ".svg")
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {width} {height}">{body}</svg>\n', encoding="utf-8")
    return str(target.relative_to(OUT)).replace("\\", "/")


def boards():
    """制作空白形状、最低限速圆弧和蓝绿拼板；圆弧覆盖层保留整圆坐标，叠在蓝圆底板上不产生矩形白角。"""
    result = []
    shapes = {
        "prohibition_circle": '<circle cx="256" cy="256" r="249" fill="white"/><circle cx="256" cy="256" r="219" fill="none" stroke="#e52220" stroke-width="49"/>',
        "mandatory_circle": '<circle cx="256" cy="256" r="250" fill="#1555a2" stroke="white" stroke-width="6"/>',
        "minimum_speed_cap": '<defs><clipPath id="disc"><circle cx="256" cy="256" r="256"/></clipPath></defs><rect x="0" y="384" width="512" height="128" fill="white" clip-path="url(#disc)"/>',
        "restriction_end_circle": '<circle cx="256" cy="256" r="248" fill="white" stroke="#161616" stroke-width="12"/>',
        "warning_triangle": '<path d="M256 39 L496 467 Q502 479 488 479 H24 Q10 479 16 467 L256 39Z" fill="#ffbf42" stroke="#ffbf42" stroke-width="20" stroke-linejoin="round"/><path d="M256 55 L484 468 H28Z" fill="none" stroke="#111" stroke-width="32" stroke-linejoin="round"/>',
        "yield_triangle": '<path d="M28 38 H484 L256 462Z" fill="white" stroke="#e52220" stroke-width="42" stroke-linejoin="round"/>',
        "stop_octagon": '<path d="M154 8 H358 L504 154 V358 L358 504 H154 L8 358 V154Z" fill="#e52220" stroke="white" stroke-width="10"/>',
        "auxiliary_rectangle": '<rect x="5" y="130" width="502" height="252" rx="24" fill="white" stroke="#111" stroke-width="10"/>',
        "no_parking_circle": '<circle cx="256" cy="256" r="249" fill="#1555a2"/><circle cx="256" cy="256" r="221" fill="none" stroke="#e52220" stroke-width="48"/>',
        "warning_inverse": '<path d="M256 39 L496 479 H16Z" fill="#111" stroke="#ffbf42" stroke-width="22" stroke-linejoin="round"/>',
        "service_panel": '<rect x="5" y="5" width="502" height="502" rx="28" fill="#1555a2"/><rect x="19" y="19" width="474" height="474" rx="19" fill="none" stroke="white" stroke-width="8"/><rect x="77" y="77" width="358" height="358" fill="white"/>',
    }
    for color in ("blue", "green", "brown"):
        shapes[color + "_rectangle"] = f'<rect x="5" y="5" width="502" height="502" rx="28" fill="{COLORS[color]}"/><rect x="19" y="19" width="474" height="474" rx="19" fill="none" stroke="white" stroke-width="8"/>'
    shapes["prohibition_slash"] = '<path d="M91 91 L421 421" stroke="#e52220" stroke-width="39"/>'
    shapes["prohibition_cross"] = '<path d="M91 91 L421 421 M421 91 L91 421" stroke="#e52220" stroke-width="28"/>'
    shapes["restriction_end_stripes"] = '<path d="M88 424 L424 88 M103 439 L439 103 M118 454 L454 118 M73 409 L409 73" stroke="#111" stroke-width="9"/>'
    shapes["height_arrows"] = '<path d="M210 104H302L256 157Z M210 408H302L256 355Z" fill="#111"/>'
    for name, body in shapes.items():
        result.append({"id": name, "svg": save_svg(name, body), "kind": "overlay" if name.endswith(("slash", "cross", "stripes", "arrows", "cap")) else "board"})
    for color in ("blue", "green"):
        for row, vertical in enumerate(("top", "middle", "bottom")):
            for col, horizontal in enumerate(("left", "center", "right")):
                # shortcut: 第一批使用直角九宫格，圆角外沿作为后续独立板型追加。
                edges = []
                if row == 0:
                    edges.append("M0 16H256")
                if row == 2:
                    edges.append("M0 240H256")
                if col == 0:
                    edges.append("M16 0V256")
                if col == 2:
                    edges.append("M240 0V256")
                name = f"{color}_{vertical}_{horizontal}"
                body = f'<rect width="256" height="256" fill="{COLORS[color]}"/><path d="{" ".join(edges)}" fill="none" stroke="white" stroke-width="6"/>'
                result.append({"id": name, "kind": "tile", "grid": [col, row], "color": color, "svg": save_svg(name, body, 256, 256)})
    return result


def extract_symbol(crop, spec):
    """按人工核对的区域剥离底色和边框，保留平滑透明度；拒绝空图而非输出假素材。"""
    rgb = np.asarray(crop.convert("RGB"), dtype=float)
    h, w, _ = rgb.shape
    mode = spec["mode"]
    mask = Image.new("L", (w, h))
    draw = ImageDraw.Draw(mask)
    if mode == "warning":
        draw.polygon([(w*.5, h*.155), (w*.12, h*.895), (w*.88, h*.895)], fill=255)
        alpha = np.clip(1-rgb[:, :, 0]/180, 0, 1)
    elif mode == "inverse_warning":
        draw.polygon([(w*.5, h*.17), (w*.13, h*.89), (w*.87, h*.89)], fill=255)
        alpha = np.clip((rgb[:, :, 0]-30)/190, 0, 1)
    else:
        box = spec.get("region", [.08, .08, .92, .92])
        if mode == "white" and spec["page"] < 68 and spec["id"] != "bus_side":
            draw.ellipse((w*.04,h*.04,w*.96,h*.96),fill=255)
        else:
            draw.rectangle((int(w*box[0]), int(h*box[1]), int(w*box[2])-1, int(h*box[3])-1), fill=255)
        if mode == "white":
            alpha = np.clip((np.min(rgb, axis=2)-120)/120, 0, 1)
        else:
            alpha = np.clip((180-np.max(rgb, axis=2))/110, 0, 1)
    alpha = (alpha * np.asarray(mask)).astype("uint8")
    assert np.count_nonzero(alpha > 128) > 50, spec["id"]
    output = Image.new("RGBA", (w, h), (255, 255, 255, 0))
    output.putalpha(Image.fromarray(alpha))
    if spec["id"]=="bus_side":
        output=output.crop(output.getbbox())
        output.thumbnail((340,340),Image.Resampling.LANCZOS)
    # 保持原图中的相对尺寸，模板可将同一透明图层原位叠在空白底板上。
    canvas = Image.new("RGBA", (512, 512))
    output.thumbnail((500, 500), Image.Resampling.LANCZOS)
    canvas.alpha_composite(output, ((512-output.width)//2, (512-output.height)//2))
    return canvas


def symbol_layer(symbol, color="#111111"):
    """创建可独立移动和染色的图标图层；透明 PNG 仅携带轮廓，不携带底板。"""
    return {"type": "symbol", "asset": symbol, "x": 0, "y": 0, "width": 512, "height": 512, "color": color}


def templates(symbols):
    """按类别保存分层模板；最低限速的蓝圆、白色下圆弧和数字分别独立，文字以字号 2% 同色描边加重。"""
    result = []
    for item in symbols:
        category = item["category"]
        board = "warning_triangle" if category == "warning" else ("brown_rectangle" if category == "tourism" else "mandatory_circle")
        if category in ("service","guide"):
            board = "blue_rectangle"
        if category == "vehicle":
            board = "prohibition_circle"
        entry = {"id": item["id"], "name": item["name"], "canvas": [512, 512], "layers": [{"type": "board", "asset": board}, symbol_layer(item["id"], "#111111" if category == "warning" else "#ffffff")], "status": "reference_composition"}
        if item["id"] in ("snow","rain","lightning","queue"):
            entry["layers"][0]["asset"]="warning_inverse";entry["layers"][1]["color"]="#ffbf42"
        if item["id"] in ("fuel","charging","railway_station"):
            entry["layers"][0]["asset"]="service_panel";entry["layers"][1]["color"]="#111111"
        if category == "vehicle":
            entry["layers"][1]["color"]="#111111"
            entry["layers"][1].update(x=56,y=56,width=400,height=400)
            entry["layers"].insert(1,{"type":"board","asset":"prohibition_slash"})
        if category == "auxiliary":
            entry["layers"][0]["asset"]="auxiliary_rectangle"
            entry["layers"][1].update(color="#111111",x=128,y=128,width=256,height=256)
        result.append(entry)
    for value in (5, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100, 110, 120):
        result.append({"id": f"speed_{value}", "name": f"限速 {value}", "canvas": [512, 512], "layers": [{"type": "board", "asset": "prohibition_circle"}, {"type": "text", "text": str(value), "x": 256, "y": 256, "size": 220 if value < 100 else 175, "anchor": "mm", "font": "SLCat Road Sans SC", "color": "#111111"}]})
    for value in (60, 70):
        bounds=ImageFont.truetype(str(FONT_PATH),220).getbbox(str(value))
        width=round(220*(bounds[2]-bounds[0])/(bounds[3]-bounds[1]),3)
        result.append({"id": f"minimum_speed_{value}", "name": f"最低限速 {value}（底部白色圆弧）", "canvas": [512, 512], "layers": [{"type": "board", "asset": "mandatory_circle"}, {"type": "board", "asset": "minimum_speed_cap"}, {"type": "text", "text": str(value), "x": 256, "y": 220, "size": 220, "width":width, "color": "#ffffff"}]})
    for name, board, text in (("stop", "stop_octagon", "停"), ("yield", "yield_triangle", "让"), ("height", "prohibition_circle", "3.5m"), ("weight", "prohibition_circle", "10t"), ("parking", "blue_rectangle", "P"), ("hours", "auxiliary_rectangle", "7:00—9:00")):
        size={"yield":145,"hours":78,"height":125}.get(name,220)
        entry={"id": name, "name": text, "canvas": [512, 512], "layers": [{"type": "board", "asset": board}, {"type": "text", "text": text, "x": 256, "y": 193 if name == "yield" else 256, "anchor": "mm", "size":size, "font": "SLCat Road Sans SC", "color": "#ffffff" if name in ("stop", "parking") else "#111111"}], "status": "editable_demo"}
        if name=="height":entry["layers"].append({"type":"board","asset":"height_arrows"})
        result.append(entry)
    ids = {s["id"] for s in symbols}
    for name in ("car_front", "bicycle", "pedestrian", "bus_side"):
        if name in ids:
            result.append({"id": "no_"+name, "name": "禁止通行组合 / "+name, "canvas": [512,512], "layers": [{"type":"board", "asset":"prohibition_circle"}, symbol_layer(name), {"type":"board", "asset":"prohibition_slash"}], "status":"editable_demo"})
    for color in ("blue", "green"):
        result.append({"id": color+"_direction", "name": "可编辑指路牌 / "+color, "canvas": [1536, 768], "layers": [{"type": "board", "asset": color+"_rectangle", "width": 1536, "height": 768}, {"type": "text", "text": "示例路名", "x": 600, "y": 215, "size": 145, "anchor": "mm", "color": "#ffffff", "font": "SLCat Road Sans SC"}, {"type": "text", "text": "EXAMPLE ROAD", "x": 600, "y": 360, "size": 65, "anchor": "mm", "color": "#ffffff", "font": "SLCat Road Sans SC"}, dict(symbol_layer("arrow_straight", "#ffffff"), x=1130, y=110, width=350, height=550), {"type": "text", "text": "2 km", "x": 600, "y": 570, "size": 120, "anchor": "mm", "color": "#ffffff", "font": "SLCat Road Sans SC"}], "status": "editable_demo"})
    for entry in result:
        for layer in entry["layers"]:
            if layer["type"] == "text":
                # 同色描边加重现有字体，保留共用 Regular 字库及其余用途的字重。
                layer["stroke_width"] = max(1, round(layer["size"] * .02))
        write_json(OUT / "templates" / (entry["id"]+".json"), entry)
    return result


def contact_sheet(symbols):
    """用项目已许可字体渲染全部独立轮廓，便于逐项检查裁切、残边与中文命名。"""
    font = ImageFont.truetype(str(FONT_PATH), 18)
    paths = []
    for offset in range(0, len(symbols), 48):
        group = symbols[offset:offset+48]
        sheet = Image.new("RGB", (1440, 220*((len(group)+7)//8)+70), "#e9edf0")
        draw = ImageDraw.Draw(sheet)
        draw.text((20, 18), f"道路标牌 · 独立图形 {offset+1}–{offset+len(group)} / GB 5768.2—2022", font=font, fill="#17232d")
        for i, item in enumerate(group):
            x, y = (i%8)*180, 65+(i//8)*220
            draw.rounded_rectangle((x+5,y,x+175,y+211), 8, fill="white")
            icon = Image.open(OUT/item["png"]).convert("RGBA").resize((165,165),Image.Resampling.LANCZOS)
            ink = Image.new("RGBA",icon.size,"#111111"); ink.putalpha(icon.getchannel("A"))
            sheet.paste(ink,(x+8,y+1),ink)
            draw.text((x+9,y+167),item["name"][:9],font=font,fill="#17232d")
            draw.text((x+9,y+188),f'PDF {item["page"]}',font=font,fill="#61717d")
        path = OUT/"preview"/f"symbols-{offset//48+1}.jpg"
        path.parent.mkdir(parents=True,exist_ok=True); sheet.save(path,quality=94)
        paths.append(str(path.relative_to(OUT)).replace("\\","/"))
    return paths


def build(source):
    """校验国标文件身份，逐页重建图标和模板并写覆盖清单；源 PDF 保持只读。"""
    specs = json.loads((OUT/"source-crops.json").read_text(encoding="utf-8"))
    digest = hashlib.sha256(source.read_bytes()).hexdigest()
    if digest != specs["sha256"]:
        raise ValueError("国标 PDF 与已核对裁切坐标不符，请重新核对，禁止错位批量输出")
    doc = pdfium.PdfDocument(source)
    symbols = []
    current_page, rendered = None, None
    (OUT/"symbols").mkdir(parents=True,exist_ok=True)
    for spec in sorted(specs["symbols"],key=lambda s:s["page"]):
        if current_page != spec["page"]:
            current_page=spec["page"]
            page=doc[current_page-1]; bitmap=page.render(scale=5)
            rendered=bitmap.to_pil().copy(); bitmap.close(); page.close()
        crop=rendered.crop(spec["px"])
        output=extract_symbol(crop,spec)
        path="symbols/"+spec["id"]+".png"; output.save(OUT/path)
        symbols.append({k:spec[k] for k in ("id","name","category","page")} | {"png":path,"tintable":True,"size":[512,512],"source_crop":spec["px"],"source_scale":5})
    doc.close()
    board_list=boards(); template_list=templates(symbols)
    previews=contact_sheet(symbols)
    write_json(OUT/"catalog.json", {"schema":1,"stage":"asset_batch_1","standard":"GB 5768.2-2022","source_sha256":digest,"font_resource":"slcatcityfacilities:font/road_sans_sc_regular.ttf","symbols":symbols,"boards":board_list,"templates":[{"id":e["id"],"path":"templates/"+e["id"]+".json"} for e in template_list],"previews":previews,"runtime_integrated":False})
    print(json.dumps({"symbols":len(symbols),"boards_and_overlays":len(board_list),"templates":len(template_list)},ensure_ascii=False))


if __name__ == "__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--pdf",type=Path,default=Path(r"E:\国标\GB+5768.2-2022.pdf"))
    build(parser.parse_args().pdf)
