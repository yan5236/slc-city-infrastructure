"""生成可以分开组合的标志底板、路径与覆盖层，不从 PDF 提取字体。"""
import json
import math
from road_sign_assets import OUT, write_json


def svg(body):
    """将画布坐标内的几何包装为独立 SVG，保持透明背景和明确的缩放单位。"""
    return '<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 512 512">'+body+'</svg>\n'


def build():
    """按已经查看的国标牌型构建空白外框和几何组件，返回记录并合并资产目录。"""
    catalog=json.loads((OUT/'catalog.json').read_text(encoding='utf-8'))
    records=[]

    def add(name,title,body,page,kind='symbol'):
        """保存一个无字体的几何源及其参考页码，并加入可重复覆盖的生成清单。"""
        folder='symbols' if kind=='symbol' else 'boards'
        target=OUT/folder/(name+'.svg');target.write_text(svg(body),encoding='utf-8')
        records.append(dict(id=name,name=title,svg=folder+'/'+name+'.svg',png=folder+'/'+name+'.png',page=page,kind=kind,category='guide',size=[512,512],tintable=kind=='symbol',vector=True,source_method='reference_geometry'))

    for color,fill,stroke in [('red','#e52220','white'),('yellow','#ffe34b','#111'),('white','white','#111'),('green','#168844','white'),('blue','#1555a2','white')]:
        add('route_'+color,'路线编号空框/'+color,f'<rect x="14" y="105" width="484" height="302" rx="40" fill="{fill}" stroke="{stroke}" stroke-width="12"/>',109,'board')
    for prefix,bar in [('national','#e52220'),('provincial','#ffe34b')]:
        add('expressway_'+prefix,'高速编号空框/'+prefix,f'<rect x="16" y="16" width="480" height="480" rx="48" fill="#168844" stroke="white" stroke-width="14"/><path d="M23 113V64Q23 23 64 23H448Q489 23 489 64V113Z" fill="{bar}"/>',128,'board')
    for color,fill in [('blue','#1555a2'),('green','#168844')]:
        add('mile_'+color,'里程编号牌/'+color,f'<path d="M74 28H438L484 74V365L390 468H122L28 365V74Z" fill="{fill}" stroke="white" stroke-width="12"/>',120,'board')
        add('exit_'+color,'出口编号空框/'+color,f'<rect x="8" y="126" width="496" height="260" rx="24" fill="{fill}" stroke="white" stroke-width="10"/><ellipse cx="335" cy="256" rx="145" ry="98" fill="white"/>',130,'board')
    for color,fill,stroke in [('yellow','#ffbf42','#111'),('white','white','#111'),('pink','#ee7eae','#111'),('fluorescent','#bdde45','#111')]:
        add('panel_'+color,'矩形底板/'+color,f'<rect x="8" y="8" width="496" height="496" rx="26" fill="{fill}" stroke="{stroke}" stroke-width="10"/>',95,'board')
    add('warning_accident','事故告示三角','<path d="M256 38L490 476H22Z" fill="#ee7eae" stroke="#111" stroke-width="26" stroke-linejoin="round"/>',374,'board')
    add('warning_fluorescent','荧光警告三角','<path d="M256 38L490 476H22Z" fill="#bdde45" stroke="#111" stroke-width="26" stroke-linejoin="round"/>',82,'board')
    add('green_permission_circle','允许通行绿圈','<circle cx="256" cy="256" r="245" fill="white" stroke="#60b646" stroke-width="47"/>',72,'board')
    add('no_entry_disc','禁止驶入红底','<circle cx="256" cy="256" r="250" fill="#e52220"/>',30,'board')
    add('white_bar','禁止驶入横杠','<rect x="104" y="224" width="304" height="64" fill="white"/>',30)
    add('stop_check_bar','停车检查横杠','<rect x="74" y="232" width="364" height="48" rx="24" fill="white"/>',48)
    add('width_arrows','限宽箭头','<path d="M75 176L155 256L75 336Z M437 176L357 256L437 336Z" fill="white"/>',45)
    add('divider_solid','实线分隔','<path d="M256 40V472" stroke="white" stroke-width="18"/>',66)
    add('divider_dashed','虚线分隔','<path d="M256 40V472" stroke="white" stroke-width="18" stroke-dasharray="64 46"/>',60)
    add('cross_red_overlay','红叉覆盖层','<path d="M80 80L432 432M432 80L80 432" stroke="#e52220" stroke-width="48"/>',154,'board')
    add('end_red_overlay','红色结束斜杠','<path d="M110 450L402 62" stroke="#e52220" stroke-width="42"/>',140,'board')
    add('dead_end_post','断头路竖线','<path d="M256 142V450" stroke="white" stroke-width="58"/>',118)
    add('dead_end_cap','断头路红横杠','<path d="M105 128H407" stroke="#e52220" stroke-width="70"/>',118,'board')
    add('signal_housing','信号灯灯壳','<rect x="183" y="42" width="146" height="428" rx="42" fill="white"/>',84)
    for name,color,y in [('red','#e52220',124),('amber','#ffbf42',256),('green','#168844',388)]:
        add('signal_light_'+name,'信号灯灯色/'+name,f'<circle cx="256" cy="{y}" r="48" fill="{color}"/>',84,'board')
    for count in (1,2,3,4):
        for side in ('left','right'):
            parts=''.join(f'<path d="M{35+i*112} 100H{85+i*112}L{157+i*112} 256L{85+i*112} 412H{35+i*112}L{107+i*112} 256Z"/>' for i in range(count))
            width=count*112+10
            scale=min(1,440/width)*(-1 if side=='left' else 1)
            transform=f'translate(256,0) scale({scale},1) translate({-35-width/2},0)'
            add(f'chevron_{side}_{count}',f'线形诱导/{side}/{count}',f'<g fill="white" transform="{transform}">'+parts+'</g>',98)
    add('railway_cross','铁路叉形','<path d="M66 105L446 407M446 105L66 407" stroke="white" stroke-width="58"/>',90)
    for count in (1,2,3):
        add('railway_distance_'+str(count),'铁路斜线/'+str(count),'<g fill="white">'+''.join(f'<path d="M142 {155+i*86}L370 {75+i*86}V{125+i*86}L142 {205+i*86}Z"/>' for i in range(count))+'</g>',90)
    for side in ('left','right'):
        add('edge_stripes_'+side,'立面斜纹/'+side,'<defs><pattern id="p" width="160" height="160" patternUnits="userSpaceOnUse" patternTransform="rotate('+('45' if side=='left' else '-45')+')"><rect width="80" height="160" fill="white"/></pattern></defs><rect x="128" y="28" width="256" height="456" fill="url(#p)"/>',98)
    for count in (1,2,3):
        for side in ('left','right'):
            add(f'exit_stripes_{side}_{count}','出口预告斜线/'+side+'/'+str(count),'<g fill="white" transform="'+('translate(512,0) scale(-1,1)' if side=='right' else '')+'">'+''.join(f'<path d="M110 {142+i*92}L402 {262+i*92}V{306+i*92}L110 {186+i*92}Z"/>' for i in range(count))+'</g>',138)
    add('roundabout_ring','环岛开放圆环','<path d="M220 328A88 88 0 1 1 256 344" stroke="white" stroke-width="38" fill="none"/>',108)
    for exits in ((0,90,180,270),(0,60,180,270),(0,90,210,270),(0,90,210,270,330)):
        body='<path d="M218 328A88 88 0 1 1 256 344L256 458" stroke="white" stroke-width="36" fill="none"/>'
        for angle in exits:
            if angle==90:continue
            a=math.radians(angle);x,y=256+math.cos(a)*88,256+math.sin(a)*88
            ex,ey=256+math.cos(a)*205,256+math.sin(a)*205
            body+=f'<path d="M{x:.2f} {y:.2f}L{ex:.2f} {ey:.2f}" stroke="white" stroke-width="36"/>'
        add('roundabout_'+ '_'.join(map(str,exits)),'环岛可组合出口/'+str(len(exits)),body,108)
    add('interchange_diamond','菱形立交路线','<path d="M58 300H454M256 428V92M154 300L207 255H305L358 300L305 345H207Z" fill="none" stroke="white" stroke-width="18"/><path d="M256 52L215 105H297Z M28 300L77 263V337Z M484 300L435 263V337Z" fill="white"/>',107)
    add('route_cross_plain','十字路口几何','<path d="M256 458V68M70 256H442" stroke="white" stroke-width="44"/><path d="M256 32L212 82H300Z M32 256L82 212V300Z M480 256L430 212V300Z" fill="white"/>',104)
    add('route_y_plain','Y形分岔几何','<path d="M256 458V294Q256 220 126 92M256 294Q256 220 386 92" fill="none" stroke="white" stroke-width="38"/>',133)
    add('route_bypass_left','左侧绕行路线','<path d="M256 460V382H100V160H256V52" fill="none" stroke="white" stroke-width="28"/><path d="M256 30L215 82H297Z" fill="white"/>',118)
    add('phone_handset','移动电话机身','<defs><mask id="cut"><rect width="512" height="512" fill="white"/><rect x="187" y="115" width="138" height="150" rx="8" fill="black"/><g fill="black">'+''.join(f'<rect x="{190+c*48}" y="{290+r*40}" width="29" height="21"/>' for r in range(3) for c in range(3))+'</g></mask></defs><rect x="160" y="70" width="192" height="370" rx="25" fill="white" mask="url(#cut)"/>',154)
    add('litter_hand','抛物提示轮廓','<path d="M70 165H233L330 248L300 281L218 220H70Z M337 309L384 318L374 361L328 350Z M414 392L447 416L424 450L392 426Z" fill="white"/>',154)
    add('card_ticket','取卡卡片','<path d="M120 175L362 230V340L120 285Z" fill="white"/>',144)
    add('card_hand','取卡手臂','<path d="M470 355L346 329L266 275L253 291L287 326L236 307L229 325L279 352L224 340L220 359L292 393L470 433Z" fill="white"/>',144)
    add('lane_distance','车距确认路线','<path d="M130 443L215 75M382 443L297 75" stroke="white" stroke-width="20"/><path d="M256 430V355M256 300V245M256 200V160M256 120V88" stroke="white" stroke-width="20"/>',144)
    board_ids={e['id']:e for e in catalog['boards']}
    symbol_ids={e['id']:e for e in catalog['symbols']}
    for entry in records:
        (symbol_ids if entry['kind']=='symbol' else board_ids)[entry['id']]=entry
    catalog['boards']=list(board_ids.values());catalog['symbols']=list(symbol_ids.values())
    write_json(OUT/'catalog.json',catalog);write_json(OUT/'vector-catalog.json',records)
    print(json.dumps({'vector_components':len(records)}))


if __name__=='__main__':build()
