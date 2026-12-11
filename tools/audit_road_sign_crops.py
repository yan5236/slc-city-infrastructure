"""将原 PDF 裁切与独立图形并排，检查像素边界并记录可追溯的裁剪复核证据。"""
import json
from pathlib import Path
import numpy as np
import pypdfium2 as pdfium
from PIL import Image,ImageDraw,ImageFont,ImageOps
from road_sign_assets import OUT,FONT_PATH,write_json


def audit(source=Path(r'E:\国标\GB+5768.2-2022.pdf')):
    """输出逐图原始区域对照和边缘告警；告警只是复核线索，不自动宣称图形完整。"""
    catalog=json.loads((OUT/'catalog.json').read_text(encoding='utf-8'))
    specs={s['id']:s for s in json.loads((OUT/'component-sources.json').read_text(encoding='utf-8'))['symbols']}
    symbols=[s for s in catalog['symbols'] if not s.get('vector')]
    folder=OUT/'preview/crop-audit';folder.mkdir(parents=True,exist_ok=True)
    font=ImageFont.truetype(str(FONT_PATH),17)
    doc=pdfium.PdfDocument(source);cached={};rows=[]
    for offset in range(0,len(symbols),16):
        group=symbols[offset:offset+16]
        sheet=Image.new('RGB',(1600,300*((len(group)+3)//4)),'#e9edf0')
        draw=ImageDraw.Draw(sheet)
        for i,item in enumerate(group):
            number=item['page']
            if number not in cached:
                page=doc[number-1];bitmap=page.render(scale=5)
                cached[number]=bitmap.to_pil().copy();bitmap.close();page.close()
            context=specs.get(item['id'],{}).get('context_px',item['source_crop'])
            raw=cached[number].crop(context).convert('RGB')
            if context!=item['source_crop']:
                left,top,right,bottom=item['source_crop']
                ImageDraw.Draw(raw).rectangle((left-context[0],top-context[1],right-context[0],bottom-context[1]),outline='#ff00dd',width=2)
            raw=ImageOps.contain(raw,(192,246),Image.Resampling.LANCZOS)
            icon=Image.open(OUT/item['png']).convert('RGBA')
            alpha=np.asarray(icon.getchannel('A'));box=icon.getbbox()
            rows.append(dict(id=item['id'],page=number,source_crop=item['source_crop'],context_px=context,alpha_bbox=box,canvas_edge_clear=not bool(alpha[:5].any() or alpha[-5:].any() or alpha[:,:5].any() or alpha[:,-5:].any()),review_sheet='preview/crop-audit/'+f'{offset//16+1:02}.jpg'))
            ink=Image.new('RGBA',icon.size,'#111');ink.putalpha(icon.getchannel('A'))
            ink.thumbnail((192,246),Image.Resampling.LANCZOS)
            x,y=i%4*400,i//4*300
            draw.rectangle((x+2,y+2,x+397,y+260),fill='white')
            sheet.paste(raw,(x+3+(192-raw.width)//2,y+5+(246-raw.height)//2))
            sheet.paste(ink,(x+202+(192-ink.width)//2,y+5+(246-ink.height)//2),ink)
            draw.text((x+4,y+264),item['id'],font=font,fill='#17232d')
            draw.text((x+4,y+283),f'PDF {number} 原始区域 / 独立图形',font=font,fill='#52606a')
        sheet.save(folder/f'{offset//16+1:02}.jpg',quality=94)
        # 页缓存只保留当前组，避免全册高分辨率页面长期占用内存。
        cached.clear()
    doc.close();write_json(OUT/'crop-audit.json',{'raster_symbols':len(symbols),'checks':rows,'visual_review':'pending'})
    print(json.dumps({'raster_symbols':len(symbols),'sheets':(len(symbols)+15)//16,'edge_failures':[r['id'] for r in rows if not r['canvas_edge_clear']]}))


if __name__=='__main__':audit()
