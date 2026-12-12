"""从原创 S7 R 轻量版提取静态顶点，生成仪表、工具与原创机械声音。"""
from pathlib import Path
import struct, json, subprocess, math, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFont
root=Path(__file__).resolve().parents[1]
out=root/'src/vehicle/resources/assets/slcatcityfacilities'
for folder in ['textures/gui','textures/item','items','models/item','sounds','vehicle']:
    (out/folder).mkdir(parents=True,exist_ok=True)
glb=(root.parent/'sports_car/S7_R/yaosun_s7_r_lite.glb').read_bytes()
end=20+struct.unpack_from('<I',glb,12)[0]
doc=json.loads(glb[20:end])
def data(idx):
    """按 GLB 访问器提取紧密排列的浮点顶点或索引，遇未知格式则中止。"""
    a=doc['accessors'][idx]
    view=doc['bufferViews'][a['bufferView']]
    assert 'byteStride' not in view
    width={'VEC3':3,'SCALAR':1}[a['type']]
    return np.frombuffer(glb,{5126:'<f4',5125:'<u4',5123:'<u2'}[a['componentType']],a['count']*width,end+8+view.get('byteOffset',0)+a.get('byteOffset',0)).reshape(-1,width)
def write_mesh(f,batch):
    """对位置与颜色同时去重，按三角面首次使用的顺序保存索引和顶点。"""
    if not batch:
        f.write(struct.pack('>i',0))
        return
    raw=np.vstack(batch)
    vertices,first,ids=np.unique(raw.view('V16').ravel(),return_index=True,return_inverse=True)
    order=np.argsort(first)
    vertices=vertices[order]
    ids=np.argsort(order)[ids]
    f.write(struct.pack('>i',vertices.nbytes)+vertices.tobytes())
    f.write(struct.pack('>i',ids.size*4)+ids.astype('<u4').tobytes())

def packet(pos,rgb,alpha=255):
    """按位置三浮点加 RGBA 四字节的布局打包顶点，颜色在量化前钳位。"""
    packed=np.empty((len(pos),16),dtype=np.uint8)
    packed[:,:12]=np.ascontiguousarray(pos,dtype='<f4').view(np.uint8).reshape(-1,12)
    packed[:,12:15]=np.clip(rgb,0,255)
    packed[:,15]=alpha
    return packed

def sweep(node):
    """沿双叉轮辐的内外包络生成旋转平均层，根部覆盖较高、梢部较低，中央轴头与外圈保持清晰。"""
    side=-1 if node['name'].endswith('left') else 1
    extra=.014 if 'rear' in node['name'] else 0
    rings=[]
    angles=np.arange(64)*math.tau/64
    for r,x,alpha,tone in [(.062,.127,0,84),(.071,.122,120,97),(.112,.12,90,132),(.17,.14,63,156),
                           (.214,.15,48,159),(.24,.15,59,172),(.25,.15,0,149)]:
        points=np.stack([np.full(64,side*(x+extra)),r*np.cos(angles),r*np.sin(angles)],axis=1)
        rings.append(packet(points,[tone,tone+6,tone+14],alpha))
    start=np.arange(64*(len(rings)-1))
    end=start//64*64+(start+1)%64
    return np.vstack(rings)[np.stack([start,start+64,end+64,end+64,end,start],axis=1).ravel()]

def bake(node):
    """一般关节分实体、漆面、玻璃三层；车轮三层分别为轮胎与轮圈、轮辐、转动平均层。"""
    batches=[[],[],[]]
    wheel=node['name'].startswith('wheel_')
    for part in doc['meshes'][node['mesh']]['primitives']:
        idx=data(part['indices']).ravel()
        pos=data(part['attributes']['POSITION'])[idx]
        normals=data(part['attributes']['NORMAL'])[idx]
        mat=doc['materials'][part['material']]
        name=mat['name']
        paint=name=='ember'
        glass=name in ['smoke','lens']
        rgb=np.power(mat['pbrMetallicRoughness']['baseColorFactor'][:3],1/2.2)*255
        if paint:rgb=np.array([255,255,255])
        if glass:rgb=np.array([94,148,175])
        light=np.clip(.6+.39*normals[:,1]+.17*normals[:,0]-.14*normals[:,2],.25,1)
        light+=.21*np.exp(-((normals[:,1]-.42)*11)**2)
        if wheel:
            light=.41+.43*np.abs(normals[:,0])+.09*np.hypot(pos[:,1],pos[:,2])/.365
        elif name=='mirror':
            # 镜面是平的，以局部高度渐变模拟银蓝色镀膜，不伪造即时后方场景。
            h=pos[:,1]-np.mean([pos[:,1].max(),pos[:,1].min()])
            light=.88+np.clip(h*6,-.26,.24)
        elif name in ['glacier','screen','porcelain','brake','ice','ruby']:
            light=.94+.06*light
        elif name in ['hide','carbon','whisky','nubuck','saddle','seam','titanium','spoke','graphite','gasket']:
            light=.39+.63*light
        layer=int(part.get('extras',{}).get('s7Spokes',False)) if wheel else 2 if glass else int(paint)
        batches[layer].append(packet(pos,rgb*light[:,None],82 if glass else 255))
    if wheel:
        assert batches[1], '需重新导出带有 s7Spokes 标记的 S7 R 模型'
        batches[2].append(sweep(node))
    return batches

def simplify(part,spacing):
    """仅在同一关节和同一材质内聚类，保留局部原点，切换距离档时不会清除车轮姿态。"""
    pos=part[:,:12].view('<f4')
    _,first,ids=np.unique(np.rint(pos/spacing).astype('i4'),axis=0,return_index=True,return_inverse=True)
    ids=ids.reshape(-1,3)
    keep=(ids[:,0]!=ids[:,1])&(ids[:,1]!=ids[:,2])&(ids[:,0]!=ids[:,2])
    return part[first[ids[keep].ravel()]]

def numeral(ch):
    """生成归一化的窄体数字、倒挡 R 和空挡 N，前向为正 Z；速度和挡位共用同一套字形。"""
    strokes=['012345','12','01643','01623','5612','05623','056234','012','0123456','012356','045617','54812']
    pts=[(-.27,.48),(.27,.48),(.27,0),(.27,-.48),(-.27,-.48),(-.27,0)]
    lines=[(pts[i],pts[(i+1)%6]) for i in range(6)]+[(pts[5],pts[2]),((0,0),pts[3]),(pts[0],pts[3])]
    verts=[]
    for k in strokes[ch]:
        a,b=map(np.array,lines[int(k)])
        d=b-a
        d*=.055/np.linalg.norm(d)
        n=np.array([-d[1],d[0]])
        quad=[a-d+n,b+d+n,b+d-n,a-d-n]
        for j in [0,1,2,0,2,3]:
            x,y=quad[j]
            verts.append((x+.09*y,y,0))
    return packet(verts,[232,249,255])

def write_node(f,origin,batches):
    """写入关节在车身空间的枢轴及三个图层，空层仍占一个长度字段。"""
    f.write(struct.pack('>fff',*origin))
    for batch in batches:write_mesh(f,batch)

def build_mesh(path):
    """按显式节点名解开 glTF 层次，写出三档关节网格、静止车壳和实体仪表字库。"""
    names='body hood trunk door_left steer_left wheel_front_left wheel_rear_left door_right steer_right wheel_front_right wheel_rear_right handwheel selector tach'.split()
    nodes={n['name']:n for n in doc['nodes']}
    assert set(nodes)==set(names)
    origins={}
    def walk(i,base):
        """沿父子链累计平移，静态源有缩放或旋转时拒绝静默烘焙错误的轴心。"""
        node=doc['nodes'][i]
        assert not {'rotation','scale','matrix'}.intersection(node)
        start=base+np.array(node['translation'],dtype='<f4')
        origins[node['name']]=start
        for child in node.get('children',[]):walk(child,start)
    walk(doc['scenes'][0]['nodes'][0],np.zeros(3,dtype='<f4'))
    source={name:bake(nodes[name]) for name in names}
    with path.open('wb') as f:
        f.write(b'S7R3')
        for spacing in [0,.047,.103]:
            shell=[[],[],[]]
            for name in names:
                origin=origins[name]
                batches=source[name]
                if spacing:
                    batches=[[q for p in group if len(q:=simplify(p,spacing))] for group in batches]
                write_node(f,origin,batches)
                if name.startswith('wheel_') or name in ['handwheel','selector','tach']:continue
                for k,group in enumerate(batches):
                    for p in group:
                        fixed=p.copy()
                        fixed[:,:12].view('<f4')[:]+=origin
                        shell[k].append(fixed)
            write_node(f,(0,0,0),shell)
        for i in range(12):write_node(f,(0,0,0),[[numeral(i)],[],[]])
        bar=packet([(0,0,0),(1,0,0),(1,1,0),(1,1,0),(0,1,0),(0,0,0)],[255,255,255])
        write_node(f,(0,0,0),[[bar],[],[]])

build_mesh(out/'vehicle/s7.bin')
(out/'textures/gui/s7_showroom.png').write_bytes((root.parent/'sports_car/S7_R/check.png').read_bytes())
if '--mesh-only' in sys.argv:sys.exit(0)
for name,col in [('vehicle_summoner','#45e0ff'),('vehicle_recycler','#ff5360'),('vehicle_tuner','#cdff36')]:
    (out/f'items/{name}.json').write_text(json.dumps(dict(model=dict(type='minecraft:model',model='slcatcityfacilities:item/'+name))))
    (out/f'models/item/{name}.json').write_text(json.dumps(dict(parent='minecraft:item/generated',textures=dict(layer0='slcatcityfacilities:item/'+name))))
    im=Image.new('RGBA',(32,32))
    d=ImageDraw.Draw(im)
    d.rounded_rectangle((7,1,24,30),5,'#111525','#bcc7da',2)
    d.rounded_rectangle((9,3,22,26),4,'#32394a')
    d.rectangle((10,6,21,15),'#121925')
    d.polygon([(11,11),(13,8),(18,8),(20,11),(20,13),(11,13)],col)
    d.rectangle((14,9,17,10),'#17212e')
    d.line((12,20,19,20),col,2)
    if 'summoner' in name:d.line((15,17,15,24),col,2)
    if 'tuner' in name:
        d.line((12,17,19,17),col);d.line((12,23,19,23),col)
        for x,y in [(14,17),(18,20),(15,23)]:d.rectangle((x-1,y-1,x+1,y+1),col)
    d.rectangle((14,27,17,28),'#8791a0')
    im.rotate(-32,resample=Image.Resampling.NEAREST).save(out/f'textures/item/{name}.png')
im=Image.new('RGBA',(512,512))
d=ImageDraw.Draw(im)
def polar(a,r):
    """把转速分度的角度和刻度半径转换到仪表贴图坐标。"""
    t=math.radians(a)
    return 256+r*math.cos(t),256+r*math.sin(t)
for r in range(232,0,-1):d.ellipse((256-r,256-r,256+r,256+r),(8,13,27,int(90+55*r/232)))
for i in range(80):
    a=132+i*3.05
    d.arc((26,26,486,486),a,a+2.8,('#ff2275' if i>=65 else '#ffffffab'),7 if i>=65 else 3)
    d.line([polar(a,224),polar(a,207 if i%10==0 else 218)],'#ffffffdc',4 if i%10==0 else 2)
for i in range(9):
    d.text(polar(132+i*30.5,187),str(i),font=ImageFont.truetype('C:/Windows/Fonts/ariali.ttf',23),anchor='mm',fill='#ff4386' if i>=7 else '#ffffffdd')
d.ellipse((209,209,303,303),outline='#ffffffaa',width=3)
for x,y,txt,size in [(256,140,'×1000  RPM',16),(376,302,'KM/H',24),(159,184,'ABS',16),(353,184,'TCR',16)]:
    d.text((x,y),txt,font=ImageFont.truetype('C:/Windows/Fonts/ariali.ttf',size),fill='#ffffffca',anchor='mm')
im.save(out/'textures/gui/s7.png')
im=Image.new('RGBA',(12*96,144))
d=ImageDraw.Draw(im)
for i,ch in enumerate('0123456789RN'):
    d.text((i*96+48,70),ch,font=ImageFont.truetype('C:/Windows/Fonts/ariali.ttf',124),anchor='mm',fill='white',stroke_width=1)
im.save(out/'textures/gui/s7_digits.png')
rng=np.random.default_rng(72)
events={}
for key,length in [('motor',2),('start',1.18),('open',.47),('close',.55),('brake',.58),('crash',.94)]:
    t=np.arange(round(length*44100))/44100
    noise=rng.standard_normal(t.size)
    low=np.convolve(noise,np.ones(28)/6,mode='same')
    if key in ['motor','start']:
        hz=78+2*np.sin(8*np.pi*t) if key=='motor' else 27+119*np.exp(-((t-.51)/.27)**2)+50*np.minimum(1,t*2)
        phase=np.cumsum(hz)*2*np.pi/44100
        y=sum(np.sin(phase*n+.24*n*n)/n**.96 for n in [1,2,3,4,6,8,10,12,16])+.36*np.sin(phase*.5)+.2*low
        if key=='start':y*=np.minimum(1,t*5)*np.minimum(1,(length-t)*4)
    elif key=='crash':
        # 先是车架低频闷响，再叠加短促金属共振和逐渐衰减的二次颤动。
        y=1.6*np.sin(2*np.pi*(83*t+1.8*(1-np.exp(-t*37))))*np.exp(-12*t)
        y+=low*np.exp(-9*t)+.85*noise*np.exp(-44*t)
        for at,freq in [(.013,387),(.036,143),(.092,693),(.18,211),(.31,446)]:
            u=np.maximum(0,t-at)
            y+=(u>0)*(.64*np.sin(2*np.pi*freq*u)+.65*low+.26*noise)*np.exp(-u*19-at*5)
    elif key=='brake':
        y=(.45*noise+.8*low+.43*np.sin(2*np.pi*(1340*t-385*t*t)))*np.sin(np.pi*t/length)**1.1
    else:
        y=low*.05
        for at,freq,vol in ([(.02,510,.6),(.105,245,1),(.25,99,.4)] if key=='open' else [(.02,125,.35),(.14,72,1.5),(.165,335,.65)]):
            u=np.maximum(t-at,0)
            y+=vol*(u>0)*np.exp(-u*26)*(np.sin(2*np.pi*freq*u)+low*.92+noise*.3)
    y*=np.minimum(1,(length-t)*120)*np.minimum(1,t*160)
    subprocess.run(['ffmpeg','-loglevel','error','-y','-f','f32le','-ar','44100','-ac','1','-i','-','-c:a','libvorbis','-q:a','6',str(out/f'sounds/s7_{key}.ogg')],input=(y*.87/np.max(abs(y))).astype('<f4').tobytes(),check=True)
    events['s7_'+key]={'sounds':['slcatcityfacilities:s7_'+key]}
events['s7_music']={'sounds':[{'name':'slcatcityfacilities:s7_motor','stream':True}]}
(out/'sounds.json').write_text(json.dumps(events,indent=2))
