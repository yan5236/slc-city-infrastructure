"""验证道闸模型、贴图和资源契约；不修改资源、不启动游戏。"""
import base64
import io
import json
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'src/main/resources/assets/slcatcityfacilities'


def verify(name, filename):
    """逐面检查修色和源纹理一致性，并核对 41 档动画与骨骼层次。"""
    model = json.loads((ROOT / 'models/barriers' / filename).read_text(encoding='utf-8'))
    source_png = base64.b64decode(model['textures'][0]['source'].split(',', 1)[1])
    assert (ASSETS / 'textures/block' / (name + '.png')).read_bytes() == source_png
    texture = Image.open(io.BytesIO(source_png)).convert('RGB')
    assert texture.size == (512, 512)
    for cube in model['elements']:
        if not cube['name'].startswith(('orange_', 'rubber_')):
            continue
        for face in cube['faces'].values():
            x, y, x2, y2 = face['uv']
            r, g, b = texture.getpixel((int((x+x2)/2), int((y+y2)/2)))
            if cube['name'].startswith('orange_'):
                assert r > g * 1.4 and g > b * 1.3, (name, cube['name'], (r,g,b))
            else:
                assert min(r,g,b) > 190 and max(r,g,b)-min(r,g,b) < 30, (name, cube['name'], (r,g,b))
    geometry = json.loads((ASSETS / 'barriers' / (name+'.json')).read_text(encoding='utf-8'))
    assert len(geometry['angles']) == 41
    assert [geometry['angles'][i] for i in [0,10,20,30,40]] == [0,9,45,81,90]
    assert sum(len(b['cubes']) for b in geometry['bones']) == len(model['elements'])
    assert all(not any(c.get('rotation', [0,0,0])[:2]) for c in model['elements']), 'Only Z-axis source cube rotation is supported'
    assert sorted(c.get('rotation', [0,0,0])[2] for c in model['elements']) == sorted(c['rotation'][2] for b in geometry['bones'] for c in b['cubes'])
    assert {a['name'].split('.')[-1] for a in model['animations']} == {'raise','lower','open','closed'}
    animations = json.loads((ASSETS / 'animations' / (name+'.animation.json')).read_text(encoding='utf-8'))['animations']
    assert len(animations) == 4
    for key in ('raise','lower'):
        animation = animations['animation.'+name+'.'+key]
        assert animation['animation_length'] == 2
    print('PASS', name, 'source geometry, orange cabinet, white underside, embedded/external PNG, four animations')


def main():
    """两款资源必须全部通过，不把只通过一款的结果当作接入完成。"""
    verify('straight_barrier','直杆道闸.bbmodel')
    verify('folding_barrier','90度折臂道闸.bbmodel')
    texture = Image.open(ASSETS / 'textures/block/straight_barrier.png').convert('RGB')
    rod = json.loads((ASSETS / 'models/block/barrier_rod_0_0.json').read_text(encoding='utf-8'))['elements'][0]
    for face in ['up', 'down']:
        uv = rod['faces'][face]['uv']
        rgb = texture.getpixel((int((uv[0]+uv[2])*16), int((uv[1]+uv[3])*16)))
        assert min(rgb) > 190 and max(rgb)-min(rgb) < 30, ('modular rod must be white', face, rgb)
    for name in ['straight_barrier', 'folding_barrier']:
        icon = json.loads((ASSETS / 'models/item' / (name+'.json')).read_text(encoding='utf-8'))
        assert all(c['to'][0] <= 16 for c in icon['elements']), 'Motor icon must not contain the old fixed arm'
    print('PASS modular resources: white rod top/underside and motor-only item icons')

    catalog = json.loads((ASSETS / 'barriers/modular_rod.json').read_text(encoding='utf-8'))
    for bone in catalog['bones']:
        for cube in bone['cubes']:
            width = cube['to'][0]-cube['from'][0]
            for face in ('north','south','up','down'):
                uv = cube['faces'][face]
                assert abs(abs(uv[2]-uv[0])-width*2) < 1e-8, (bone['name'],face,'compressed stripe')
    source = json.loads((ASSETS / 'barriers/straight_barrier.json').read_text(encoding='utf-8'))
    beam = next(b for b in source['bones'] if b['name']=='arm')['cubes'][1]
    for i,bone in enumerate(catalog['bones']):
        start = 0 if i==0 else 8+(i-1)*16
        for cube in bone['cubes']:
            for half in range(int(cube['from'][0]*2),int(cube['to'][0]*2)):
                x = (half+.5)/2
                phase = 4+(start+x)%12
                for face in ('north','south'):
                    uv, original = cube['faces'][face],beam['faces'][face]
                    t=(x-cube['from'][0])/(cube['to'][0]-cube['from'][0])
                    u=uv[2]+(uv[0]-uv[2])*t if face=='north' else uv[0]+(uv[2]-uv[0])*t
                    t=phase/64
                    expected=original[2]+(original[0]-original[2])*t if face=='north' else original[0]+(original[2]-original[0])*t
                    assert abs(u-expected)<1e-8, (bone['name'],x,face,'stripe phase mismatch')
    # 从实际静态模型面采样长杆两侧，完整红纹和白间隔均须为 6 模型单位。
    for face in ('north','south'):
        samples = []
        models = [json.loads((ASSETS / 'models/block/barrier_connector_0.json').read_text())['elements'][:1]]
        models += [json.loads((ASSETS / f'models/block/barrier_rod_{i%3}_0.json').read_text())['elements'] for i in range(20)]
        for index,elements in enumerate(models):
            start,end = (8,16) if index==0 else (0,16)
            for half in range(start*2,end*2):
                x=(half+.5)/2
                cube=next(c for c in elements if c['from'][0]<=x<c['to'][0])
                u,v,U,V=cube['faces'][face]['uv']
                t=(x-cube['from'][0])/(cube['to'][0]-cube['from'][0])
                pixel=(U+(u-U)*t if face=='north' else u+(U-u)*t)*32
                r,g,b=texture.getpixel((int(pixel),int((v+V)*16)))
                samples.append(r>g*1.5 and r>b*1.5)
        runs=[]; start=0
        for i in range(1,len(samples)+1):
            if i==len(samples) or samples[i]!=samples[start]:
                runs.append((samples[start],(i-start)/2)); start=i
        assert all(length==6 for red,length in runs[1:-1]), (face,'uneven assembled stripe/gap',runs)
    # 静态模型与运动几何使用同样的深度镜像；方向翻转后轴座前后位置不能改变。
    mirrored_paths = list((ASSETS / 'models/block').glob('barrier_*_mirrored.json'))
    assert len(mirrored_paths) == 18
    for path in mirrored_paths:
        original = json.loads(path.with_name(path.name.replace('_mirrored','')).read_text())
        mirrored = json.loads(path.read_text())
        assert len(original['elements']) == len(mirrored['elements'])
        for a,b in zip(original['elements'],mirrored['elements']):
            assert abs(a['from'][2]+b['to'][2]-16)<1e-8 and abs(a['to'][2]+b['from'][2]-16)<1e-8
            assert a['from'][:2] == b['from'][:2] and a['to'][:2] == b['to'][:2]
    print('PASS static mirror: all 18 models retain mounting depth after reversed facing')
    print('PASS stripe fidelity: actual 20-block static models have uniform 6-unit red stripes AND white gaps on both faces')




if __name__ == '__main__':
    main()
