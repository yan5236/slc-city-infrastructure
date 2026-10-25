/* 在 Blockbench 的 execute_script 中运行；所有尺寸为米，导出时乘 16。 */
const fs = require('fs');
const path = require('path');
const root = params.root;
if (!root || !Project || Project.name !== '道路标牌_结构制作') throw new Error('需要专用的道路标牌制作项目');
const folder = path.join(root, 'models/road_signs');
fs.mkdirSync(folder, {recursive:true});
const catalog = JSON.parse(fs.readFileSync(path.join(root,'assets/road-signs/catalog.json'),'utf8'));
const materials = {};
const boardCanvases = {};
let offset = [0,0,0];
let parent;
const inventory=[];

/** 将单个 SVG 载入浏览器画布并生成 PNG，返回可用的 Blockbench 贴图。 */
async function boardTexture(entry) {
    const source=fs.readFileSync(path.join(root,'assets/road-signs',entry.svg),'utf8');
    const image=new Image();
    await new Promise((resolve,reject)=>{image.onload=resolve;image.onerror=reject;image.src='data:image/svg+xml;base64,'+Buffer.from(source).toString('base64');});
    const canvas=document.createElement('canvas');canvas.width=512;canvas.height=512;
    canvas.getContext('2d').drawImage(image,0,0,512,512);
    const url=canvas.toDataURL();
    fs.writeFileSync(path.join(root,'assets/road-signs/boards',entry.id+'.png'),Buffer.from(url.split(',')[1],'base64'));
    const texture=new Texture({name:entry.id+'.png',width:512,height:512,uv_width:512,uv_height:512}).fromDataURL(url).add(false);
    boardCanvases[texture.uuid]=canvas;
    return texture;
}

/** 制作统一的低对比金属材质；保持 UV 与纹理尺寸一致，不产生外部路径依赖。 */
function metal(name, color) {
    const canvas=document.createElement('canvas');canvas.width=32;canvas.height=32;
    const ctx=canvas.getContext('2d');ctx.fillStyle=color;ctx.fillRect(0,0,32,32);
    return new Texture({name,width:32,height:32}).fromDataURL(canvas.toDataURL()).add(false);
}

/** 清空本脚本专用项目的几何，保留共享材质；不会操作其他 Blockbench 项目。 */
function reset(name) {
    for(const item of [...Outliner.root]) item.remove();
    parent=new Group({name,origin:[0,0,0]}).init();offset=[0,0,0];
}

/** 把米制局部点换算为 Blockbench 单位，并加上展示场景的位置偏移。 */
function point(p) {return p.map((v,i)=>(v+offset[i])*16);}

/** 创建具有完整纹理面与显式 UV 的多边形网格，剔除构造器默认立方体。 */
function mesh(name,vertices,faces,texture,uvs) {
    const m=new Mesh({name,origin:[0,0,0]});m.vertices={};m.faces={};
    for(let i=0;i<vertices.length;i++) m.vertices['v'+i]=point(vertices[i]);
    for(let i=0;i<faces.length;i++) {
        const ids=faces[i].map(n=>'v'+n),uv={};
        ids.forEach((id,j)=>uv[id]=uvs?.[i]?.[j] || [[1,1],[30,1],[30,30],[1,30]][j%4]);
        m.addFaces(new MeshFace(m,{vertices:ids,uv,texture:texture.uuid}));
    }
    return m.addTo(parent).init();
}

/** 沿任意两个端点生成圆管外形，长度和直径独立；闭口端面不使用退化四边形。 */
function tube(name,a,b,diameter,texture,segments=20) {
    const axis=new THREE.Vector3(...b).sub(new THREE.Vector3(...a)).normalize();
    const helper=Math.abs(axis.y)>.9?new THREE.Vector3(1,0,0):new THREE.Vector3(0,1,0);
    const u=new THREE.Vector3().crossVectors(axis,helper).normalize();
    const v=new THREE.Vector3().crossVectors(axis,u).normalize();
    const vertices=[],faces=[];
    for(const end of [a,b]) for(let i=0;i<segments;i++) {
        const angle=i*Math.PI*2/segments;
        vertices.push(end.map((x,j)=>x+diameter/2*(u.getComponent(j)*Math.cos(angle)+v.getComponent(j)*Math.sin(angle))));
    }
    vertices.push(a,b);
    for(let i=0;i<segments;i++) {
        const n=(i+1)%segments;
        faces.push([i,n,n+segments,i+segments],[2*segments,n,i],[2*segments+1,i+segments,n+segments]);
    }
    return mesh(name,vertices,faces,texture);
}

/** 创建金属法兰、螺母或背部滑槽等实心件，所有坐标使用米制外形尺寸。 */
function box(name,a,b,texture) {
    const cube=new Cube({name,from:point(a),to:point(b),box_uv:false,autouv:0}).addTo(parent).init();
    for(const face of Object.values(cube.faces)){face.texture=texture.uuid;face.uv=[1,1,30,30];}
    return cube;
}

/** 生成带四个螺栓的独立法兰底座，不在延长杆上重复添加底座。 */
function base(d,texture) {
    const size=d<.2?.4:.7;
    box('法兰底板',[-size/2,0,-size/2],[size/2,.025,size/2],texture);
    tube('立柱接管',[0,.025,0],[0,1,0],d,texture);
    for(const x of [-1,1])for(const z of [-1,1]){
        tube('地脚螺栓',[x*size*.36,.015,z*size*.36],[x*size*.36,.085,z*size*.36],.024,materials.bolt,12);
        tube('六角螺母',[x*size*.36,.032,z*size*.36],[x*size*.36,.054,z*size*.36],.044,materials.bolt,6);
    }
    for(let i=0;i<4;i++){
        const a=i*Math.PI/2, s=Math.sin(a),c=Math.cos(a), r=d/2;
        const tri=[[s*r,.03,c*r],[s*r,.2,c*r],[s*(r+.1),.03,c*(r+.1)]];
        const verts=[-.004,.004].flatMap(t=>tri.map(p=>[p[0]+c*t,p[1],p[2]-s*t]));
        mesh('三角加劲肋',verts,[[0,2,1],[3,4,5],[0,1,4,3],[1,2,5,4],[2,0,3,5]],texture);
    }
}

/** 创建两米完整空间桁架节段；密集款每米一组斜撑，稀疏款每两米一组。 */
function truss(dense,texture) {
    const length=2,height=.9,depth=.65,step=dense?1:2;
    for(const y of [0,height]) for(const z of [-depth/2,depth/2]) tube('弦杆',[0,y,z],[length,y,z],.159,texture);
    for(let x=0;x<length;x+=step){
        for(const z of [-depth/2,depth/2]) tube('竖腹杆',[x,0,z],[x,height,z],.06,texture,12);
        for(const y of [0,height])tube('横向系杆',[x,y,-depth/2],[x,y,depth/2],.06,texture,12);
    }
    for(let x=0;x<length;x+=step){
        for(const z of [-depth/2,depth/2])tube('斜腹杆',[x,0,z],[x+step,height,z],.06,texture,12);
        tube('顶部平面斜撑',[x,height,-depth/2],[x+step,height,depth/2],.048,texture,12);
        if(dense)for(const z of [-depth/2,depth/2])tube('反向斜腹杆',[x,height,z+.012],[x+step,0,z+.012],.048,texture,12);
    }
}

/** 创建门架端部的双层抱箍和四个弦杆连接座，连接中心与桁架截面一致。 */
function endJoint(texture,side=1) {
    tube('短立柱',[0,-.15,0],[0,1.05,0],.377,texture);
    for(const y of [0,.9]) {
        tube('柱抱箍',[0,y-.045,0],[0,y+.045,0],.405,texture);
        for(const z of [-.325,.325]) {
            box('端部连接座',[side===1?-.12:-.22,y-.1,z-.09],[side===1?.22:.12,y+.1,z+.09],texture);
            tube('连接短弦杆',[side*.2,y,z],[side*.5,y,z],.159,texture);
        }
    }
}

/** 制作悬臂转接件，提供两个同截面横杆接口，可继续按一米延长。 */
function cantilever(texture) {
    tube('立柱段',[0,0,0],[0,1,0],.273,texture);
    for(const y of [.2,.8]) {
        tube('横向悬臂',[0,y,0],[1,y,0],.159,texture);
        tube('立柱抱箍',[0,y-.04,0],[0,y+.04,0],.30,texture);
    }
    tube('斜撑',[.15,.25,0],[.85,.8,0],.06,texture,12);
}

/** 生成独立牌背安装抱箍，螺杆、横槽与杆径分离。 */
function clamp(d,texture) {
    tube('抱箍环',[0,-.035,0],[0,.035,0],d+.025,texture);
    box('牌背横槽',[-.3,-.035,-d/2-.05],[.3,.035,-d/2-.015],texture);
    for(const x of [-.12,.12]) tube('紧固件',[x,0,-d/2-.07],[x,0,.04],.018,materials.bolt,8);
}

/** 将大牌背部滑槽连接至 159 毫米弦杆，中心距牌面 195 毫米。 */
function hanger() {
    tube('弦杆抱箍',[-.045,0,.195],[.045,0,.195],.184,materials.silver);
    box('吊装连接片',[-.025,-.14,.035],[.025,.14,.19],materials.silver);
    tube('紧固螺栓',[0,0,.015],[0,0,.26],.024,materials.bolt,12);
}

/** 创建真实厚度的薄牌面；前面独立贴图，背面金属并带两条安装滑槽。 */
function board(name,width,height,shape,texture) {
    let outline=[],frontUV=null,centerUV=[256,256];
    if(shape==='circle')for(let i=0;i<64;i++){const a=i*Math.PI/32;outline.push([width/2*Math.cos(a),height/2+height/2*Math.sin(a)]);}
    else if(shape==='triangle')outline=[[-width/2,0],[width/2,0],[0,height]];
    else if(shape==='yield')outline=[[-width/2,height],[0,0],[width/2,height]];
    else if(shape==='octagon')for(let i=0;i<8;i++){const a=(i+.5)*Math.PI/4;outline.push([width/2/Math.cos(Math.PI/8)*Math.cos(a),height/2+height/2/Math.cos(Math.PI/8)*Math.sin(a)]);}
    else outline=[[-width/2,0],[width/2,0],[width/2,height],[-width/2,height]];
    if(shape!=='rectangle'||name==='auxiliary_rectangle') {
        const pixels=boardCanvases[texture.uuid].getContext('2d').getImageData(0,0,512,512).data;
        const boundary=[];
        for(let i=0;i<128;i++){
            const a=i*Math.PI/64;let last=[256,256];
            for(let r=0;r<365;r+=.5){
                const x=256+r*Math.cos(a),y=256-r*Math.sin(a);
                if(x<0||y<0||x>=512||y>=512||pixels[(Math.floor(y)*512+Math.floor(x))*4+3]<200)break;
                last=[x,y];
            }
            boundary.push(last);
        }
        const lo=[Math.min(...boundary.map(p=>p[0])),Math.min(...boundary.map(p=>p[1]))];
        const hi=[Math.max(...boundary.map(p=>p[0])),Math.max(...boundary.map(p=>p[1]))];
        outline=boundary.map(p=>[(p[0]-lo[0])/(hi[0]-lo[0])*width-width/2,(hi[1]-p[1])/(hi[1]-lo[1])*height]);
        frontUV=boundary;centerUV=[(lo[0]+hi[0])/2,(lo[1]+hi[1])/2];
    }
    const vertices=[],faces=[],uv=[],n=outline.length;
    for(const z of [-.004,.004])for(const p of outline)vertices.push([p[0],p[1],z]);
    vertices.push([0,height/2,-.004],[0,height/2,.004]);
    for(let i=0;i<n;i++){
        const j=(i+1)%n;
        faces.push([i,j,j+n,i+n],[2*n,j,i],[2*n+1,i+n,j+n]);
        uv.push(null,[centerUV,frontUV?.[j]||[(outline[j][0]/width+.5)*512,(1-outline[j][1]/height)*512],frontUV?.[i]||[(outline[i][0]/width+.5)*512,(1-outline[i][1]/height)*512]],null);
    }
    const m=mesh(name,vertices,faces,materials.silver,uv);
    Object.values(m.faces).forEach((face,i)=>{if(i%3===1)face.texture=texture.uuid;});
    for(const y of [height*.25,height*.75]) {
        const fraction=shape==='triangle'?1-y/height:shape==='yield'?y/height:shape==='circle'?.86:1;
        const half=width*.37*fraction;
        box('背部铝滑槽',[-half,y-.02,.004],[half,y+.02,.035],materials.silver);
    }
}

/** 保存当前部件的可编辑工程与 OBJ，并记录米制接口，不覆盖其他目录。 */
function save(id,label,ports=[],details={}) {
    Canvas.updateAll();
    const data=JSON.parse(Codecs.project.compile());
    const used=new Set(data.elements.flatMap(e=>Object.values(e.faces||{}).map(f=>f.texture)));
    const remap={};data.textures=data.textures.filter((t,i)=>{if(used.has(i)){remap[i]=Object.keys(remap).length;return true;}return false;});
    for(const e of data.elements)for(const f of Object.values(e.faces||{}))if(typeof f.texture==='number')f.texture=remap[f.texture];
    data.name=id;
    fs.writeFileSync(path.join(folder,id+'.bbmodel'),JSON.stringify(data));
    const exported=Codecs.obj.compile({all_files:true,mtl_name:id+'.mtl'});
    fs.writeFileSync(path.join(folder,id+'.obj'),exported.obj);
    fs.writeFileSync(path.join(folder,id+'.mtl'),exported.mtl);
    for(const texture of Object.values(exported.images)) {
        const name=texture.name.endsWith('.png')?texture.name:texture.name+'.png';
        fs.writeFileSync(path.join(folder,name),Buffer.from(texture.getBase64(),'base64'));
    }
    inventory.push({id,name:label,bbmodel:id+'.bbmodel',obj:id+'.obj',ports_m:ports,...details});
}

Undo.initEdit({elements:[],outliner:true,textures:Texture.all});
Project.texture_width=512;Project.texture_height=512;
for(const t of [...Texture.all])t.remove();
materials.silver=metal('galvanized','#b4bfc4');
materials.black=metal('powder_coat_black','#333a40');
materials.bolt=metal('bolt_steel','#7d8a92');
for(const entry of catalog.boards)materials[entry.id]=await boardTexture(entry);
for(const finish of ['silver','black']){
    const tex=materials[finish];
    for(const diameter of [89,140,273,377]){
        const d=diameter/1000;
        reset('延长立柱');tube('钢管',[0,0,0],[0,1,0],d,tex,24);
        save(`post_${diameter}_${finish}`,'一米立柱 '+diameter+'mm',[[0,0,0],[0,1,0]],{diameter_mm:diameter,length_m:1});
        reset('底座');base(d,tex);save(`base_${diameter}_${finish}`,'法兰底座 '+diameter+'mm',[[0,1,0]],{diameter_mm:diameter});
        reset('柱帽');tube('柱帽',[0,0,0],[0,.035,0],d+.012,tex,24);save(`cap_${diameter}_${finish}`,'柱顶封帽 '+diameter+'mm');
    }
    reset('横杆');tube('悬臂横杆',[0,0,0],[1,0,0],.159,tex,24);save(`arm_159_${finish}`,'一米悬臂横杆',[[0,0,0],[1,0,0]],{diameter_mm:159,length_m:1});
    reset('悬臂连接');cantilever(tex);save(`cantilever_${finish}`,'双横杆悬臂连接',[[0,0,0],[0,1,0],[1,.2,0],[1,.8,0]]);
    reset('桁架');truss(finish==='silver',tex);save(`truss_${finish}`,'两米'+(finish==='silver'?'密集':'稀疏')+'桁架',[[0,0,0],[2,0,0]],{length_m:2,chord_mm:159,brace_mm:60,height_m:.9,depth_m:.65});
    reset('门架端部');endJoint(tex);save(`gantry_end_${finish}`,'门架端部连接',[[0,-.15,0],[0,1.05,0],[.5,0,0]]);
    reset('门架右端部');endJoint(tex,-1);save(`gantry_end_right_${finish}`,'门架右端部连接',[[0,-.15,0],[0,1.05,0],[-.5,0,0]]);
}
for(const d of [.089,.14,.273,.377]){reset('牌背抱箍');clamp(d,materials.silver);save(`clamp_${d*1000}`,'牌背安装抱箍');}
reset('大牌吊装件');hanger();save('hanger_159','大牌与弦杆吊装连接',[[0,0,.035],[0,0,.195]]);
for(const [id,w,h,shape] of [['prohibition_circle',.8,.8,'circle'],['mandatory_circle',.8,.8,'circle'],['warning_triangle',.9,.7794,'triangle'],['yield_triangle',.9,.7794,'yield'],['stop_octagon',.8,.8,'octagon'],['auxiliary_rectangle',.8,.4,'rectangle']]){
    reset(id);board(id,w,h,shape,materials[id]);save('board_'+id,'空白底板 '+id,[],{width_m:w,height_m:h,plate_mm:8});
}
for(const entry of catalog.boards.filter(e=>e.kind==='tile')){
    reset(entry.id);board(entry.id,1,1,'rectangle',materials[entry.id]);save('board_'+entry.id,'九宫格 '+entry.id,[[.5,.5,0],[-.5,.5,0],[0,0,0],[0,1,0]],{width_m:1,height_m:1,plate_mm:8});
}
// 展示工程用实际节段重复组装，包含两种门架、小杆与独立空白牌。
reset('可拼装道路标牌展示');
for(const [finish,z] of [['black',0],['silver',5]]){
    const tex=materials[finish];
    for(const x of [-6.5,6.5]){
        offset=[x,0,z];base(.377,tex);tube('门架立柱',[0,.22,0],[0,6.7,0],.377,tex,24);
        offset=[x,6.1,z];endJoint(tex,x<0?1:-1);
    }
    for(let x=-6;x<6;x+=2){offset=[x,6.1,z];truss(finish==='silver',tex);}
    offset=[-2.2,4.8,z-.52];board('空白蓝牌',3.2,1.8,'rectangle',materials.blue_rectangle);
    offset=[2.2,4.8,z-.52];board('空白绿牌',3.2,1.8,'rectangle',materials.green_rectangle);
    for(const center of [-2.2,2.2])for(const x of [-.9,.9]){offset=[center+x,6.1,z-.52];hanger();}
}
for(const [x,diameter,boardId,shape] of [[-9,.089,'prohibition_circle','circle'],[-10.5,.14,'warning_triangle','triangle']]){
    offset=[x,0,0];base(diameter,materials.silver);tube('独立标牌杆',[0,.22,0],[0,3.2,0],diameter,materials.silver,24);
    offset=[x,2.45,-.13];board(boardId,.9,shape==='triangle'?.7794:.9,shape,materials[boardId]);
    for(const y of [2.68,3.02]){offset=[x,y,0];clamp(diameter,materials.silver);}
}
save('assembly_showcase','双门架及小牌拼装展示',[],{example_only:true});
fs.writeFileSync(path.join(folder,'catalog.json'),JSON.stringify({schema:1,units_per_metre:16,format:'Blockbench free mesh',runtime_integrated:false,models:inventory},null,2));
Undo.finishEdit('批量制作道路标牌素材');Canvas.updateAll();
return {models:inventory.length,meshes:Mesh.all.length,cubes:Cube.all.length,folder};
