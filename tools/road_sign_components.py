"""按已核对的牌内区域拆分车辆、路口和设施图形，保留来源与透明轮廓。"""
import json
import hashlib
from pathlib import Path
import numpy as np
import pypdfium2 as pdfium
from PIL import Image, ImageDraw, ImageFilter
from road_sign_assets import OUT, write_json, templates, contact_sheet


def largest_component(alpha):
    """用逐行区间合并选取最大连通图形，保留内部孔洞并剔除旁侧文字和孤立噪点。"""
    parents=[];runs=[];previous=[]

    def root(label):
        """查找并压缩区间所属连通域的根标签，供相邻行合并使用。"""
        while parents[label]!=label:
            parents[label]=parents[parents[label]];label=parents[label]
        return label

    for y,row in enumerate(alpha>128):
        edges=np.flatnonzero(np.diff(np.r_[False,row,False]))
        current=[];cursor=0
        for start,end in zip(edges[::2],edges[1::2]):
            label=len(parents);parents.append(label)
            while cursor<len(previous) and previous[cursor][1]<=start:cursor+=1
            for left,right,other in previous[cursor:]:
                if left>=end:break
                parents[root(other)]=root(label)
            current.append((start,end,label));runs.append((y,start,end,label))
        previous=current
    assert runs,'无有效连通图形'
    areas={}
    for y,start,end,label in runs:
        key=root(label);areas[key]=areas.get(key,0)+end-start
    biggest=max(areas,key=areas.get);mask=np.zeros(alpha.shape,dtype='uint8')
    for y,start,end,label in runs:
        if root(label)==biggest:mask[y,start:end]=255
    return np.asarray(Image.fromarray(mask).filter(ImageFilter.MaxFilter(3)))


def component_alpha(crop, spec):
    """按来源定义提取透明度；多边形限定外缘，exclude 矩形剔除图形孔洞中的文字。"""
    rgb=np.asarray(crop.convert('RGB'),dtype=float)
    mode=spec['mode']
    r,g,b=rgb[:,:,0],rgb[:,:,1],rgb[:,:,2]
    if mode=='white':alpha=(np.minimum(np.minimum(r,g),b)-125)/115
    elif mode=='black':alpha=(160-np.maximum(np.maximum(r,g),b))/110
    elif mode=='red':alpha=np.minimum((r-g-35)/120,(r-b-35)/120)
    elif mode=='green':alpha=np.minimum((g-r-12)/50,(g-b-12)/50)
    elif mode=='blue':alpha=np.minimum((b-r-20)/90,(b-g-10)/50)
    elif mode=='yellow':alpha=(np.minimum(r,g)-b-20)/70
    else:raise ValueError('未定义的提取颜色: '+mode)
    alpha=np.clip(alpha*255,0,255).astype('uint8')
    if spec.get('polygon'):
        mask=Image.new('L',crop.size)
        ImageDraw.Draw(mask).polygon([(round(x*crop.width),round(y*crop.height)) for x,y in spec['polygon']],fill=255)
        alpha=np.minimum(alpha,np.asarray(mask))
    for left,top,right,bottom in spec.get('exclude',[]):
        assert 0<=left<right<=1 and 0<=top<bottom<=1, '排除矩形必须在取样区域内'
        alpha[round(top*crop.height):round(bottom*crop.height),round(left*crop.width):round(right*crop.width)]=0
    if spec.get('largest'):
        alpha=np.minimum(alpha,largest_component(alpha))
    return alpha


def isolate(crop, spec):
    """将前景轮廓居中输出；新条目可要求源裁切边缘留白，空图或疑似截断直接报错。"""
    alpha=component_alpha(crop,spec)
    if spec.get('require_clear_edges'):
        assert max(alpha[:2].max(),alpha[-2:].max(),alpha[:,:2].max(),alpha[:,-2:].max())<=32, spec['id']+' 原始取样边界碰到前景，必须复核扩大范围'
    im=Image.new('RGBA',crop.size,'white');im.putalpha(Image.fromarray(alpha))
    box=im.getbbox()
    assert box and np.count_nonzero(alpha>128)>30,'裁切没有有效图形'
    im=im.crop(box);im.thumbnail((440,440),Image.Resampling.LANCZOS)
    canvas=Image.new('RGBA',(512,512));canvas.alpha_composite(im,((512-im.width)//2,(512-im.height)//2))
    return canvas


def build(source=Path(r'E:\国标\GB+5768.2-2022.pdf')):
    """从原 PDF 重建补充图标，按稳定 ID 合并目录并同步可编辑模板与检查总览。"""
    catalog=json.loads((OUT/'catalog.json').read_text(encoding='utf-8'))
    assert hashlib.sha256(source.read_bytes()).hexdigest()==catalog['source_sha256']
    specs=json.loads((OUT/'component-sources.json').read_text(encoding='utf-8'))['symbols']
    doc=pdfium.PdfDocument(source)
    current,rendered=None,None
    result={s['id']:s for s in catalog['symbols']}
    for spec in sorted(specs,key=lambda s:s['page']):
        if current!=spec['page']:
            current=spec['page'];page=doc[current-1];bitmap=page.render(scale=5)
            rendered=bitmap.to_pil().copy();bitmap.close();page.close()
        im=isolate(rendered.crop(spec['px']),spec)
        path='symbols/'+spec['id']+'.png';im.save(OUT/path)
        result[spec['id']]={k:spec[k] for k in ('id','name','category','page')}|dict(png=path,tintable=True,size=[512,512],source_crop=spec['px'],source_scale=5,component=True)
    doc.close()
    catalog['symbols']=list(result.values())
    entries=templates(catalog['symbols'])
    catalog['templates']=[dict(id=e['id'],path='templates/'+e['id']+'.json') for e in entries]
    catalog['previews']=contact_sheet(catalog['symbols'])
    catalog['stage']='asset_expansion'
    write_json(OUT/'catalog.json',catalog)
    print(json.dumps(dict(added_components=len(specs),symbols=len(result),templates=len(entries))))


if __name__=='__main__':build()
