"""校验识别器原图标头部、动态文字区、物品贴图、双语键及工具素材，无需启动游戏。"""
import base64
import json
import math
from pathlib import Path
from PIL import Image
from import_recognizers import SOURCES, ASSETS, ROOT


def main():
    """核对原头部、独立灯面形状及中性色 UV、正文接缝与完整物品贴图，缺项或偏移立即失败。"""
    for name, filename in SOURCES:
        source = json.loads((ROOT / 'models/recognizers' / filename).read_text(encoding='utf-8'))
        mesh = json.loads((ASSETS / 'recognizers' / (name+'.json')).read_text())
        vertices = mesh['vertices']
        header_bottom = {'license_plate_recognizer': 136, 'license_plate_recognizer_post': 116}.get(name)
        assert len(vertices) == len(source['elements'])*6*4*8 + (32 if header_bottom else 0)
        assert all(math.isfinite(x) for x in vertices)
        for at in range(0,len(vertices),8):
            x,y,z,u,v,nx,ny,nz = vertices[at:at+8]
            assert 0 <= y < 2 and math.hypot(x,z) < 5/16
            assert 0 <= u <= 1 and 0 <= v <= 1
            assert abs(nx*nx+ny*ny+nz*nz-1) < 1e-5
        # 仅正文取样空白区域；原始 P 与灯所在头部保留完整 UV，并与正文精确相接。
        assert sum(vertices[i+3:i+5] == [round(2/512,7),round(200/512,7)] for i in range(0,len(vertices),8)) == 4
        assert (ASSETS / 'textures/block' / (name+'.png')).read_bytes() == base64.b64decode(source['textures'][0]['source'].split(',')[1])
        width,bottom,top,z = mesh['screen']
        assert 0 < width < 1 and 0 < bottom < top < 2 and z < 0
        screen = next(c for c in source['elements'] if c['name']=='screen')
        uv = screen['faces']['north']['uv']
        item = json.loads((ASSETS/'models/item'/f'{name}.json').read_text())
        item_screen = next(c for c in item['elements'] if c['from']==[n*.45+(8 if i!=1 else 0) for i,n in enumerate(screen['from'])])
        assert item_screen['faces']['north']['uv'] == [n/32 for n in uv]
        if header_bottom:
            fraction = (header_bottom-uv[1])/(uv[3]-uv[1])
            assert mesh['header_fraction'] == fraction
            split = top-(top-bottom)*fraction
            expected = [(width/2,top,z,uv[0]/512,uv[1]/512),
                        (width/2,split,z,uv[0]/512,header_bottom/512),
                        (-width/2,split,z,uv[2]/512,header_bottom/512),
                        (-width/2,top,z,uv[2]/512,uv[1]/512)]
            assert any(all(abs(vertices[at+i*8+j]-point[j])<1e-6 for i,point in enumerate(expected) for j in range(5))
                       for at in range(0,len(vertices),32)), (name, 'Missing original P/lamp header')
            blank_y = [vertices[i+1] for i in range(0,len(vertices),8)
                       if vertices[i+3:i+5] == [round(2/512,7),round(200/512,7)]]
            assert abs(max(blank_y)-split)<1e-6 and abs(min(blank_y)-bottom)<1e-6
        else:
            assert mesh['header_fraction'] == 0
        lamp = mesh['lamp_vertices']
        assert len(lamp) == (28 if name.endswith('_post') else 0 if name.endswith('_gold') else 17)*32
        if lamp:
            texture = Image.open(ASSETS/'textures/block'/f'{name}.png').convert('RGB')
            rows = []
            for at in range(0,len(lamp),32):
                quad = [lamp[at+i:at+i+8] for i in range(0,32,8)]
                assert all(abs(p[2]-(z-.001))<1e-6 and p[5:]==[0,0,-1] for p in quad)
                assert all(min(texture.getpixel((int(p[3]*512),int(p[4]*512))))>230 for p in quad)
                left = round((width/2-quad[0][0])/width*(uv[2]-uv[0])+uv[0])
                right = round((width/2-quad[2][0])/width*(uv[2]-uv[0])+uv[0])
                row = round((top-quad[0][1])/(top-bottom)*(uv[3]-uv[1])+uv[1])
                assert left >= (uv[0]+uv[2])/2 and right>left and uv[1]<=row<header_bottom
                rows.append((left,right,row))
            if name.endswith('_post'):
                assert min(r[2] for r in rows)==75 and max(r[2] for r in rows)==102
                assert min(r[0] for r in rows)==112 and max(r[1] for r in rows)==140
                assert rows[0][1]-rows[0][0] < rows[len(rows)//2][1]-rows[len(rows)//2][0], 'Round lamp became square'
            else:
                assert rows==[(84,101,y) for y in range(89,106)], 'Square lamp moved or changed shape'
        preview=(ASSETS/'textures/gui/models'/f'{name}.png').read_bytes()
        assert int.from_bytes(preview[16:20],'big')==750 and int.from_bytes(preview[20:24],'big')==950
    zh=json.loads((ASSETS/'lang/zh_cn.json').read_text(encoding='utf-8'))
    en=json.loads((ASSETS/'lang/en_us.json').read_text(encoding='utf-8'))
    assert zh.keys()==en.keys()
    for name in ('integrated','post','gold'):
        assert zh['model.slcatcityfacilities.recognizer.'+name] != en['model.slcatcityfacilities.recognizer.'+name]
    for tool in ('angle_rotator','model_transformer'):
        data=(ASSETS/'textures/item'/f'{tool}.png').read_bytes()
        assert data[:8]==b'\x89PNG\r\n\x1a\n' and int.from_bytes(data[16:20],'big')==16 and int.from_bytes(data[20:24],'big')==16
    print('PASS recognizers: three models, original P/lamp headers, blank text regions, full item UV, bilingual text and tools')


if __name__ == '__main__':
    main()
