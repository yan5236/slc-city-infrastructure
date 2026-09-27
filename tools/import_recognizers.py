"""把三款 Blockbench 识别器烘焙为静态顶点，保留原贴图与镜头骨骼俯角。"""
import base64
import json
import math
import shutil
import io
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'src/main/resources/assets/slcatcityfacilities'
SOURCES = [('license_plate_recognizer', '车牌识别器.bbmodel'),
           ('license_plate_recognizer_post', '车牌识别器_黑色立杆式.bbmodel'),
           ('license_plate_recognizer_gold', '车牌识别器_香槟金窄柱式.bbmodel')]
PREVIEWS = ('一体式_预览.png', '黑色立杆式_预览.png', '香槟金窄柱式_预览.png')
# 统一缩放使带俯角的最高镜头也完全落在上下两格内，三款保留相同比例。
SCALE = .94
# 仅保留原图标所在的顶部像素区；窄柱款没有 P 标或指示灯。
HEADER_BOTTOM = {'license_plate_recognizer': 136, 'license_plate_recognizer_post': 116}


def write(path, data):
    """确定性写入 JSON；创建缺失目录，不改写工作区外素材。"""
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')


def rotate(point, node):
    """以制作源的原点按 XYZ 欧拉角旋转顶点，支持父骨骼嵌套。"""
    origin = node.get('origin', [0, 0, 0])
    p = [point[i] - origin[i] for i in range(3)]
    for axis, degrees in enumerate(node.get('rotation', [0, 0, 0])):
        a, b = (axis + 1) % 3, (axis + 2) % 3
        c, s = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))
        p[a], p[b] = p[a] * c - p[b] * s, p[a] * s + p[b] * c
    return [p[i] + origin[i] for i in range(3)]


def lamp_vertices(model, screen, header_bottom):
    """按原头部右侧红／绿灯像素生成行条带，保留圆灯抗锯齿边缘范围；采亮色像素供运行时染色，不改 PNG。"""
    if not header_bottom:
        return []
    texture = Image.open(io.BytesIO(base64.b64decode(model['textures'][0]['source'].split(',')[1]))).convert('RGB')
    u0,v0,u1,v1 = screen['faces']['north']['uv']
    # 选取原图最亮的近白像素，避免直接给红色灯贴图乘绿色后变黑。
    sample = max(((x,y) for y in range(texture.height) for x in range(texture.width)), key=lambda p:min(texture.getpixel(p)))
    x,y,z = screen['from']; X,Y,_ = screen['to']
    result = []
    for row in range(int(v0), header_bottom):
        pixels = []
        for col in range(int((u0+u1)/2), int(u1)):
            r,g,b = texture.getpixel((col,row))
            if (r>g*1.8 and r>b*1.8) or (g>r*1.4 and g>b*1.2):
                pixels.append(col)
        if not pixels:
            continue
        assert pixels == list(range(min(pixels),max(pixels)+1)), 'Lamp row must be contiguous'
        for col,py in ((min(pixels),row),(min(pixels),row+1),(max(pixels)+1,row+1),(max(pixels)+1,row)):
            result.extend([round((X-(col-u0)/(u1-u0)*(X-x))*SCALE/16,7),
                           round((Y-(py-v0)/(v1-v0)*(Y-y))*SCALE/16,7), round(z*SCALE/16-.001,7),
                           (sample[0]+.5)/512,(sample[1]+.5)/512,0,0,-1])
    assert result, 'Missing lamp pixels'
    return result


def convert(name, filename):
    """烘焙机身及可染色灯面；保留原头部与物品贴图，仅清空动态文字区。"""
    path = ROOT / 'models/recognizers' / filename
    model = json.loads(path.read_text(encoding='utf-8'))
    elements = {c['uuid']: c for c in model['elements']}
    vertices, icon = [], []
    screen = next(c for c in elements.values() if c['name'] == 'screen')
    screen_uv = screen['faces']['north']['uv']
    header_fraction = (HEADER_BOTTOM[name] - screen_uv[1]) / (screen_uv[3] - screen_uv[1]) if name in HEADER_BOTTOM else 0

    def visit(node, parents):
        """递归展开骨骼，分开屏幕图标头部与空白正文；输出运行时顶点及保留完整面的物品几何。"""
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
        face_names = ['north','east','south','west','up','down']
        if cube['name'] == 'screen' and header_fraction:
            split_y = Y - (Y-y)*header_fraction
            faces[0] = ((X,split_y,z),(X,y,z),(x,y,z),(x,split_y,z))
            faces.append(((X,Y,z),(X,split_y,z),(x,split_y,z),(x,Y,z)))
            face_names.append('header')
        for face, points in zip(face_names, faces):
            if face == 'header':
                uv = [screen_uv[0], screen_uv[1], screen_uv[2], HEADER_BOTTOM[name]]
            else:
                uv = cube['faces'][face]['uv']
                icon_faces[face] = {'texture': '#0', 'uv': [n / 32 for n in uv]}
            if cube['name'] == 'screen' and face == 'north':
                uv = [2, 200, 2, 200]
            transformed = []
            for point in points:
                for parent in [cube] + parents:
                    point = rotate(point, parent)
                transformed.append([n * SCALE / 16 for n in point])
            a = [transformed[1][i] - transformed[0][i] for i in range(3)]
            b = [transformed[2][i] - transformed[0][i] for i in range(3)]
            normal = [a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0]]
            length = math.sqrt(sum(n*n for n in normal))
            for i, point in enumerate(transformed):
                vertices.extend(round(n, 7) for n in point + [uv[0 if i < 2 else 2]/512, uv[1 if i in (0,3) else 3]/512] + [n/length for n in normal])
        # 物品统一缩小到一格；立杆摄像头也保留原生支持的单轴旋转。
        element = {'from': [n*.45+(8 if i != 1 else 0) for i,n in enumerate(cube['from'])],
                   'to': [n*.45+(8 if i != 1 else 0) for i,n in enumerate(cube['to'])], 'faces': icon_faces}
        rotated = next((n for n in [cube]+parents if any(n.get('rotation', []))), None)
        if rotated:
            axis = next(i for i,n in enumerate(rotated['rotation']) if n)
            # ponytail: 原生物品不支持八度俯角，图标使用轴对齐几何；需要精确物品俯角时改用专用物品渲染。
            assert axis == 0 and rotated['rotation'][axis] == -8
        icon.append(element)

    for root in model['outliner']:
        visit(root, [])
    assert max(vertices[1::8]) < 2
    info = {'vertices': vertices, 'lamp_vertices': lamp_vertices(model, screen, HEADER_BOTTOM.get(name)),
            'header_fraction': header_fraction, 'screen': [(screen['to'][0]-screen['from'][0])*SCALE/16,
            screen['from'][1]*SCALE/16, screen['to'][1]*SCALE/16, screen['from'][2]*SCALE/16]}
    write(ASSETS / 'recognizers' / (name+'.json'), info)
    (ASSETS / 'textures/block' / (name+'.png')).write_bytes(base64.b64decode(model['textures'][0]['source'].split(',')[1]))
    write(ASSETS / 'models/item' / (name+'.json'), {'parent':'minecraft:block/block',
          'textures':{'particle':f'slcatcityfacilities:block/{name}','0':f'slcatcityfacilities:block/{name}'}, 'elements':icon,
          'display':{'gui':{'rotation':[15,-30,0], 'translation':[0,0,0], 'scale':[1.5,1.5,1.5]}}})


def main():
    """导入仅缺失的制作源，并从仓库内制作源可重复生成三款模型与两件工具资源。"""
    for (name, filename), preview in zip(SOURCES, PREVIEWS):
        path = ROOT / 'models/recognizers' / filename
        if not path.exists():
            path.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(ROOT.parent / '车牌识别器' / filename, path)
        convert(name, filename)
        destination = ASSETS / 'textures/gui/models' / (name+'.png')
        if not destination.exists():
            destination.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(ROOT.parent / '车牌识别器' / preview, destination)
    name = 'license_plate_recognizer'
    write(ASSETS / 'models/block' / (name+'.json'), {'textures':{'particle':f'slcatcityfacilities:block/{name}'}, 'elements':[]})
    write(ASSETS / 'blockstates' / (name+'.json'), {'variants':{f'facing={d},half={h}':{'model':f'slcatcityfacilities:block/{name}'}
          for d in ('north','east','south','west') for h in ('lower','upper')}})
    loot = json.loads((ROOT / 'src/main/resources/data/slcatcityfacilities/loot_table/blocks/traffic_controller.json').read_text())
    write(ROOT / 'src/main/resources/data/slcatcityfacilities/loot_table/blocks' / (name+'.json'),
          json.loads(json.dumps(loot).replace('traffic_controller',name)))
    for item in [name, 'angle_rotator', 'model_transformer']:
        write(ASSETS / 'items' / (item+'.json'), {'model':{'type':'minecraft:model','model':f'slcatcityfacilities:item/{item}'}})
        if item != name:
            destination = ASSETS / 'textures/item' / (item+'.png')
            if not destination.exists(): shutil.copy2(ROOT.parent / '城市工具素材' / (item+'.png'), destination)
            write(ASSETS / 'models/item' / (item+'.json'), {'parent':'minecraft:item/handheld','textures':{'layer0':f'slcatcityfacilities:item/{item}'}})


if __name__ == '__main__':
    main()
