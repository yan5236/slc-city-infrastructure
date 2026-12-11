/* 复用 Blockbench 内置浏览器画布渲染 SVG；不修改打开的工程。 */
const fs=require('fs'),path=require('path');
const folder=path.join(params.root,'assets/road-signs');
const entries=JSON.parse(fs.readFileSync(path.join(folder,'vector-catalog.json'),'utf8'));
/** 将源 SVG 渲染到独立画布，写出透明 PNG；解码失败会拒绝整个调用。 */
async function render(entry) {
    const source=fs.readFileSync(path.join(folder,entry.svg),'utf8');
    const image=new Image();
    await new Promise((resolve,reject)=>{image.onload=resolve;image.onerror=reject;image.src='data:image/svg+xml;base64,'+Buffer.from(source).toString('base64');});
    const canvas=document.createElement('canvas');canvas.width=512;canvas.height=512;
    canvas.getContext('2d').drawImage(image,0,0,512,512);
    fs.writeFileSync(path.join(folder,entry.png),Buffer.from(canvas.toDataURL().split(',')[1],'base64'));
}
for(const entry of entries)await render(entry);
return {rendered:entries.length};
