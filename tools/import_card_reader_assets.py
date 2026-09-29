"""从仓库内制作源生成三款读卡器顶点与原生物品资源，并转换严格 32×32 卡片贴图。"""
import base64
import io
import json
from pathlib import Path
from PIL import Image
from import_recognizers import write, rotate

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / 'models/card_readers'
ASSETS = ROOT / 'src/main/resources/assets/slcatcityfacilities'
NAMES = ('parking_card_reader', 'parking_card_reader_silver', 'parking_card_reader_orange')


def convert(name):
    """展开制作源骨骼并保持原比例；指示灯单独生成可染色顶点，机身纹理不重采样。"""
    model = json.loads((SOURCE / (name + '.bbmodel')).read_text(encoding='utf-8'))
    elements = {cube['uuid']: cube for cube in model['elements']}
    image = Image.open(io.BytesIO(base64.b64decode(model['textures'][0]['source'].split(',')[1]))).convert('RGBA')
    sample = max(((x, y) for y in range(image.height) for x in range(image.width)), key=lambda p: min(image.getpixel(p)[:3]))
    vertices, lamps, icon = [], [], []

    def visit(node, parents):
        """逐骨骼变换八分量顶点；保留各面的 UV 方向，退化面不输出。"""
        if isinstance(node, dict):
            for child in node['children']:
                visit(child, [node] + parents)
            return
        cube = elements[node]
        x, y, z = cube['from']; X, Y, Z = cube['to']
        faces = [((X,Y,z),(X,y,z),(x,y,z),(x,Y,z)), ((X,Y,Z),(X,y,Z),(X,y,z),(X,Y,z)),
                 ((x,Y,Z),(x,y,Z),(X,y,Z),(X,Y,Z)), ((x,Y,z),(x,y,z),(x,y,Z),(x,Y,Z)),
                 ((x,Y,z),(x,Y,Z),(X,Y,Z),(X,Y,z)), ((x,y,Z),(x,y,z),(X,y,z),(X,y,Z))]
        icon_faces = {}
        for face, points in zip(('north','east','south','west','up','down'), faces):
            uv = cube['faces'][face]['uv']
            icon_faces[face] = {'texture': '#0', 'uv': [n / 32 for n in uv]}
            transformed = []
            for point in points:
                for parent in [cube] + parents:
                    point = rotate(point, parent)
                transformed.append([n / 16 for n in point])
            a = [transformed[1][i] - transformed[0][i] for i in range(3)]
            b = [transformed[2][i] - transformed[0][i] for i in range(3)]
            normal = [a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0]]
            length = sum(n*n for n in normal) ** .5
            if not length:
                continue
            lamp = cube['name'] == 'status_lamp'
            target = lamps if lamp else vertices
            for i, point in enumerate(transformed):
                coords = [(sample[0]+.5)/image.width, (sample[1]+.5)/image.height] if lamp else [uv[0 if i<2 else 2]/image.width, uv[1 if i in (0,3) else 3]/image.height]
                target.extend(round(n, 7) for n in point + coords + [n/length for n in normal])
        assert not any(any(p.get('rotation', [])) for p in [cube]+parents), 'Item model requires axis-aligned source'
        icon.append({'from': [n*.45+(8 if i!=1 else 0) for i,n in enumerate(cube['from'])],
                     'to': [n*.45+(8 if i!=1 else 0) for i,n in enumerate(cube['to'])], 'faces': icon_faces})

    for node in model['outliner']:
        visit(node, [])
    assert vertices and lamps and max(vertices[1::8]) <= 2
    write(ASSETS / 'recognizers' / (name+'.json'), {'vertices': vertices, 'lamp_vertices': lamps, 'header_fraction': 0, 'screen': [0,0,0,0]})
    (ASSETS / 'textures/block' / (name+'.png')).write_bytes(base64.b64decode(model['textures'][0]['source'].split(',')[1]))
    write(ASSETS / 'models/item' / (name+'.json'), {'parent': 'minecraft:block/block',
          'textures': {'particle': f'slcatcityfacilities:block/{name}', '0': f'slcatcityfacilities:block/{name}'}, 'elements': icon,
          'display': {'gui': {'rotation': [15,-30,0], 'translation': [0,0,0], 'scale': [1.5,1.5,1.5]}}})
    preview = Image.open(SOURCE / (name+'_preview.png')).convert('RGBA')
    preview.thumbnail((750,950), Image.Resampling.NEAREST)
    canvas = Image.new('RGBA',(750,950)); canvas.alpha_composite(preview,((750-preview.width)//2,(950-preview.height)//2))
    canvas.save(ASSETS / 'textures/gui/models' / (name+'.png'))


def card_texture():
    """将生成图裁切并按最近邻映射到整数像素，固定八色调色板与二值透明度，不产生抖动。"""
    image = Image.open(SOURCE / 'parking_card_source.png').convert('RGBA')
    mask = image.getchannel('A').point(lambda value: 255 if value >= 128 else 0)
    bounds = mask.getbbox()
    image = image.crop(bounds).resize((28,17), Image.Resampling.NEAREST)
    mask = image.getchannel('A').point(lambda value: 255 if value >= 128 else 0)
    # 明确的像素色表保留卡面、芯片和 P 标识，不把生成图噪点变成额外颜色。
    palette = Image.new('P',(1,1))
    colors = [(12,29,62),(20,53,97),(11,79,164),(242,238,211),(255,251,233),(213,204,172),(137,104,22),(245,194,45)]
    palette.putpalette([v for color in colors for v in color] * 32)
    image = image.convert('RGB').quantize(palette=palette,dither=Image.Dither.NONE).convert('RGBA')
    image.putalpha(mask)
    canvas = Image.new('RGBA',(32,32)); canvas.paste(image,(2,7))
    canvas.save(ASSETS / 'textures/item/parking_card.png')
    assert canvas.size == (32,32) and set(canvas.getchannel('A').getdata()) <= {0,255}
    assert len({pixel[:3] for pixel in canvas.getdata() if pixel[3]}) <= 8


def main():
    """从已归档源重复生成全部资源；不读取工作区外目录，也不覆盖其他设施素材。"""
    for name in NAMES:
        convert(name)
    name = NAMES[0]
    write(ASSETS / 'models/block' / (name+'.json'), {'textures': {'particle': f'slcatcityfacilities:block/{name}'}, 'elements': []})
    write(ASSETS / 'blockstates' / (name+'.json'), {'variants': {f'facing={d},half={h}': {'model': f'slcatcityfacilities:block/{name}'}
          for d in ('north','east','south','west') for h in ('lower','upper')}})
    loot = ROOT / 'src/main/resources/data/slcatcityfacilities/loot_table/blocks'
    write(loot / (name+'.json'), json.loads((loot / 'license_plate_recognizer.json').read_text().replace('license_plate_recognizer',name)))
    for item in (name, 'parking_card'):
        write(ASSETS / 'items' / (item+'.json'), {'model': {'type': 'minecraft:model', 'model': f'slcatcityfacilities:item/{item}'}})
    write(ASSETS / 'models/item/parking_card.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'slcatcityfacilities:item/parking_card'}})
    card_texture()


if __name__ == '__main__':
    main()
