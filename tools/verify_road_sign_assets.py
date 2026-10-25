"""验证道路标牌素材的真实引用、轮廓、几何和拼缝，并生成可目视检查的模板总览。"""
import base64
import copy
import io
import json
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageOps

from road_sign_assets import OUT, ROOT, FONT_PATH, write_json
from road_sign_components import isolate, largest_component, component_alpha


def verify_extraction():
    """回归去字、孔洞、分离细节、黄色分离及源边界检查；错误参数和截断样本必须拒绝。"""
    alpha=np.zeros((40,60),dtype='uint8')
    alpha[5:30,5:30]=255;alpha[12:22,12:22]=0
    alpha[8:12,45:49]=255
    cleaned=np.minimum(alpha,largest_component(alpha))
    assert cleaned[7,7]==255 and cleaned[17,17]==0 and cleaned[9,46]==0
    source=Image.new('RGB',(60,40),'#1555a2')
    source.paste('white',(5,5,30,30));source.paste('white',(45,8,49,12))
    output=np.asarray(isolate(source,{'mode':'white'}).getchannel('A'))
    assert np.count_nonzero(output==255)==25*25+4*4, '默认提取必须保留分离的端头等细节'
    excluded=component_alpha(source,{'mode':'white','exclude':[[.75,.20,.85,.35]]})
    assert excluded[9,46]==0 and excluded[7,7]==255, '去掉指定文字区域不能损坏其余前景'
    colors=Image.new('RGB',(60,40),'#359a4b')
    for color,box in [('yellow',(5,5,15,20)),('red',(20,5,30,20)),('white',(35,5,45,20)),('black',(50,5,55,20))]:
        colors.paste(color,box)
    yellow=component_alpha(colors,{'mode':'yellow'})
    assert yellow[10,10]==255 and not yellow[10,[0,25,40,52]].any()
    isolate(source,{'mode':'white','require_clear_edges':True,'id':'clear'})
    touching=source.copy();touching.paste('white',(0,5,10,20))
    try:isolate(touching,{'mode':'white','require_clear_edges':True,'id':'clipped'})
    except AssertionError:pass
    else:raise AssertionError('源区域截断没有被拦截')
    for image,spec,error in ((source,{'mode':'unknown'},ValueError),(Image.new('RGB',(60,40),'black'),{'mode':'white'},AssertionError)):
        try:isolate(image,spec)
        except error:pass
        else:raise AssertionError('错误输入没有拒绝')


def read(path):
    """读取 UTF-8 素材定义；损坏或缺失文件直接失败，避免跳过错误条目。"""
    return json.loads(path.read_text(encoding="utf-8"))


def render_template(template, symbols, boards):
    """按模板字号和同色描边生成预览；检查字形不碰边框，失败时抛出断言。"""
    canvas=Image.new("RGBA",tuple(template["canvas"]))
    for layer in template["layers"]:
        kind=layer["type"]
        if kind=="text":
            assert layer["font"]=="SLCat Road Sans SC"
            font=ImageFont.truetype(str(FONT_PATH),layer["size"])
            stroke=layer.get("stroke_width",0)
            assert isinstance(stroke,int) and 0<=stroke<=round(layer["size"]*.05)
            mask=Image.new("L",canvas.size)
            ImageDraw.Draw(mask).text((layer["x"],layer["y"]),layer["text"],font=font,fill=255,anchor=layer["anchor"],stroke_width=stroke,stroke_fill=255)
            background=np.asarray(canvas)
            assert np.all(background[np.asarray(mask)>128]==background[layer["y"],layer["x"]]), (template["id"],"文字碰到边框或图案")
            ImageDraw.Draw(canvas).text((layer["x"],layer["y"]),layer["text"],font=font,fill=layer["color"],anchor=layer["anchor"],stroke_width=stroke,stroke_fill=layer["color"])
            continue
        if kind=="board":
            assert layer["asset"] in boards, layer
            im=Image.open(OUT/"boards"/(layer["asset"]+".png")).convert("RGBA")
        else:
            assert layer["asset"] in symbols, layer
            src=Image.open(OUT/symbols[layer["asset"]]["png"]).convert("RGBA")
            im=Image.new("RGBA",src.size,layer["color"]);im.putalpha(src.getchannel("A"))
        size=(layer.get("width",512),layer.get("height",512))
        canvas.alpha_composite(im.resize(size,Image.Resampling.LANCZOS),(layer.get("x",0),layer.get("y",0)))
    return canvas


def font_comparison(symbols, boards):
    """用相同版式对照 Regular 原始效果和当前同色描边，保存可复现的中文验收图。"""
    sheet=Image.new("RGB",(1440,1060),"#dfe5e9")
    draw=ImageDraw.Draw(sheet)
    font=ImageFont.truetype(str(FONT_PATH),24)
    for row,old in enumerate((True,False)):
        top=20+row*310
        draw.text((24,top),"修改前 · Regular 原始字重" if old else "修改后 · 同色描边加粗",font=font,fill="#17232d")
        for col,name in enumerate(("speed_60","speed_100","stop","yield","hours")):
            template=copy.deepcopy(read(OUT/"templates"/(name+".json")))
            if old:
                for layer in template["layers"]:
                    if layer["type"]=="text":layer["stroke_width"]=0
            im=render_template(template,symbols,boards).resize((256,256),Image.Resampling.LANCZOS)
            sheet.paste(im,(col*288+16,top+38),im)
        direction=copy.deepcopy(read(OUT/"templates/blue_direction.json"))
        if old:
            for layer in direction["layers"]:
                if layer["type"]=="text":layer["stroke_width"]=0
        im=render_template(direction,symbols,boards).resize((696,348),Image.Resampling.LANCZOS)
        draw.text((row*720+24,660),"指路牌 · 修改前" if old else "指路牌 · 修改后",font=font,fill="#17232d")
        sheet.paste(im,(row*720+12,700),im)
    sheet.save(OUT/"preview/font-weight-comparison.png")


def verify_symbols(symbols):
    """检查透明度、非空轮廓、平滑边缘和圆牌残角；原图中心留白不能被误报为空图。"""
    for symbol in symbols.values():
        im=Image.open(OUT/symbol["png"])
        assert im.mode=="RGBA" and im.size==(512,512),symbol["id"]
        a=np.asarray(im)[:,:,3]
        assert 300 < np.count_nonzero(a>128) < 150000,symbol["id"]
        if not symbol.get('vector'):
            assert np.count_nonzero((a>0)&(a<255))>50,symbol["id"]
        assert not a[:5].any() and not a[-5:].any(),symbol["id"]
        assert not a[:,:5].any() and not a[:,-5:].any(),symbol["id"]
        if symbol["category"]=="mandatory" and symbol["page"]<68 and not symbol.get("component"):
            assert max(a[30:75,30:75].max(),a[30:75,437:482].max())==0,symbol["id"]


def verify_tiles(boards):
    """拼成 4×3 大牌并断言内部接缝保持底色、外边框存在，输出拼装结果。"""
    for color in ("blue","green"):
        canvas=Image.new("RGBA",(2048,1536))
        for row in range(3):
            for col in range(4):
                name=f'{color}_{["top","middle","bottom"][row]}_{"left" if col==0 else "right" if col==3 else "center"}'
                assert name in boards
                canvas.alpha_composite(Image.open(OUT/"boards"/(name+".png")).convert("RGBA"),(col*512,row*512))
        p=np.asarray(canvas)
        for x in (512,1024,1536):
            assert np.all(p[120:-120,x-1,:3]==p[120:-120,x,:3]),(color,x)
            assert not np.all(p[700,x,:3]>240),(color,x)
        assert np.all(p[32,1000,:3]>240),color
        canvas.resize((1024,768),Image.Resampling.LANCZOS).save(OUT/"preview"/(color+"-4x3.png"))


def model_vertices(element):
    """返回模型局部顶点；本批几何已在 Blockbench 中展开，禁止潜藏未验证的旋转。"""
    assert element.get("rotation",[0,0,0])==[0,0,0]
    if element["type"]=="mesh":
        return list(element["vertices"].values())
    return [element["from"],element["to"]]


def verify_models():
    """逐件检查嵌入材质、UV 范围、非退化网格、OBJ 材质链和真实杆径与接长尺寸。"""
    folder=ROOT/"models/road_signs"
    entries=read(folder/"catalog.json")["models"]
    face_count=0
    for entry in entries:
        model=read(folder/entry["bbmodel"])
        textures=model["textures"]
        assert model["elements"] and textures,entry["id"]
        for tex in textures:
            Image.open(io.BytesIO(base64.b64decode(tex["source"].split(",")[1]))).verify()
        verts=[]
        for e in model["elements"]:
            verts.extend(model_vertices(e))
            for f in e["faces"].values():
                face_count+=1
                assert isinstance(f["texture"],int) and 0<=f["texture"]<len(textures),(entry["id"],e["name"])
                tex=textures[f["texture"]]
                uv=f["uv"]
                pairs=list(uv.values()) if isinstance(uv,dict) else [uv[:2],uv[2:]]
                assert all(-.01<=p[0]<=tex["uv_width"]+.01 and -.01<=p[1]<=tex["uv_height"]+.01 for p in pairs),(entry["id"],e["name"],tex["name"])
                if e["type"]=="mesh":
                    pts=np.array([e["vertices"][key] for key in f["vertices"]])
                    assert len(set(f["vertices"]))>=3
                    assert np.linalg.norm(np.cross(pts[1]-pts[0],pts[2]-pts[0]))>1e-9,(entry["id"],e["name"])
        assert all(math.isfinite(v) for p in verts for v in p)
        obj=(folder/entry["obj"]).read_text(encoding="utf-8")
        mtl_name=next(line.split(' ',1)[1] for line in obj.splitlines() if line.startswith('mtllib '))
        mtl=(folder/mtl_name).read_text(encoding="utf-8")
        defined={line.split(' ',1)[1] for line in mtl.splitlines() if line.startswith('newmtl ')}
        used={line.split(' ',1)[1] for line in obj.splitlines() if line.startswith('usemtl ')}
        assert used<=defined,entry["id"]
        for line in mtl.splitlines():
            if line.startswith('map_Kd '):Image.open(folder/line[7:]).verify()
        if entry["id"].startswith('post_'):
            arr=np.asarray(verts);span=arr.max(axis=0)-arr.min(axis=0)
            assert abs(span[1]-16)<1e-9
            assert abs(span[0]/16*1000-entry["diameter_mm"])<1e-7
            assert entry["ports_m"]==[[0,0,0],[0,1,0]]
        if entry["id"].startswith('base_'):
            arr=np.asarray(verts)
            assert abs(arr[:,1].min())<1e-9 and abs(arr[:,1].max()-16)<1e-9
            assert entry["ports_m"]==[[0,1,0]]
        if entry["id"].startswith('truss_'):
            assert entry["ports_m"]==[[0,0,0],[2,0,0]]
            arr=np.asarray(verts)
            # 圆形斜腹杆在焊接端有半径方向的搭接，拼装步长由弦杆端口确定。
            assert 2<=arr[:,0].max()/16<=2.035 and arr[:,0].min()/16>=-.035
            chords=[e for e in model["elements"] if e["name"]=="弦杆"]
            assert len(chords)==4
            for chord in chords:
                points=np.asarray(model_vertices(chord))
                assert abs(points[:,0].min())<1e-8 and abs(points[:,0].max()-32)<1e-8
    return len(entries),face_count


def verify():
    """执行与本批资产有关的离线验收并生成总览；不将这些结果写成游戏运行通过。"""
    catalog=read(OUT/"catalog.json")
    symbols={s["id"]:s for s in catalog["symbols"]}
    boards={b["id"]:b for b in catalog["boards"]}
    assert len(symbols)==len(catalog["symbols"]) and len(boards)==len(catalog["boards"])
    verify_extraction();verify_symbols(symbols);verify_tiles(boards)
    font=ImageFont.truetype(str(FONT_PATH),18)
    for offset in range(0,len(catalog["templates"]),48):
        group=catalog["templates"][offset:offset+48]
        sheet=Image.new("RGB",(1440,220*((len(group)+7)//8)+65),"#dfe5e9")
        draw=ImageDraw.Draw(sheet);draw.text((20,16),f'道路标牌 · 分层模板 {offset+1}–{offset+len(group)}',font=font,fill='#17232d')
        for i,entry in enumerate(group):
            template=read(OUT/entry["path"])
            assert len(template["layers"])>=2 and template["layers"][0]["type"]=="board"
            im=render_template(template,symbols,boards)
            image=ImageOps.contain(im,(165,165),Image.Resampling.LANCZOS)
            x,y=i%8*180,65+i//8*220
            sheet.paste(image,(x+8,y+4),image)
            draw.text((x+8,y+172),template["name"][:10],font=font,fill='#17232d')
        sheet.save(OUT/"preview"/f'templates-{offset//48+1}.jpg',quality=94)
    font_comparison(symbols,boards)
    models,faces=verify_models()
    result={"symbols":len(symbols),"boards_and_overlays":len(boards),"templates":len(catalog["templates"]),"models_including_showcase":models,"textured_faces_checked":faces,"tile_4x3_seams":"passed","resource_checks":"passed","minecraft_client":"not_run","eight_targets":"not_run","whole_standard_coverage":"incomplete"}
    write_json(OUT/"verification.json",result);print(json.dumps(result,ensure_ascii=False))


if __name__=="__main__":
    verify()
