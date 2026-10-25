package top.nanhaiblog.slcatcityfacilities.client;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import top.nanhaiblog.slcatcityfacilities.client.ui.Theme;
import top.nanhaiblog.slcatcityfacilities.roadsign.SignDraft;
//? if >=1.21.11 {
import net.minecraft.client.input.MouseButtonEvent;
//?}

/** 视频预览式直接操作画布：拖移、角点等比缩放、旋转柄、路径节点与空白平移。 */
final class SignCanvas extends AbstractWidget {
    private final SignDraft draft;
    private final String board;
    private final Runnable released;
    private final Identifier texture=top.nanhaiblog.slcatcityfacilities.compat.Ids.of("slcatcityfacilities","dynamic/sign_preview");
    private long drawn=-1,resourceVersion=-1;
    private double zoom=1,panX,panY,startX,startY,cx,cy,startDistance,startAngle,scale=1,ox,oy;
    private int mode,node=-1;
    private JsonObject start;
    boolean nodes;
    /** 控件复用原生焦点和旁白；草稿由页面持有，窗口调整不丢内容。 */
    SignCanvas(int x,int y,int w,int h,SignDraft draft,String board,Runnable released){super(x,y,w,h,Component.translatable("gui.slcatcityfacilities.sign_preview"));this.draft=draft;this.board=board;this.released=released;}
    /** 返回适合当前窗口的世界坐标到 GUI 坐标变换。 */
    private void layout(){double w=draft.scene.get("width").getAsDouble(),h=draft.scene.get("height").getAsDouble();scale=Math.max(.005,Math.min((getWidth()-24)/w,(getHeight()-40)/h))*zoom;ox=getX()+getWidth()/2.0-w*scale/2+panX;oy=getY()+getHeight()/2.0-h*scale/2+panY;}
    /** 只在内容变化时替换纹理，叠加选框和手柄并裁剪到预览视口。 */
    @Override protected void renderWidget(GuiGraphics g,int mouseX,int mouseY,float partialTick){
        layout();Theme.panel(g,getX(),getY(),getWidth(),getHeight(),0xff10151c);g.enableScissor(getX(),getY(),getX()+getWidth(),getY()+getHeight());
        if((drawn!=draft.generation||resourceVersion!=SignTextures.resourceVersion)&&!board.startsWith("@")){SignTextures.upload(texture,draft.scene,board);drawn=draft.generation;resourceVersion=SignTextures.resourceVersion;}
        var displayed=board.startsWith("@")?top.nanhaiblog.slcatcityfacilities.compat.Ids.of("slcatcityfacilities","textures/item/road_signs/"+board.substring(1)+".png"):texture;
        blit(g,displayed,(int)ox,(int)oy,Math.max(1,(int)(draft.scene.get("width").getAsDouble()*scale)),Math.max(1,(int)(draft.scene.get("height").getAsDouble()*scale)));
        if(!draft.selected.isEmpty()){
            double[] b=draft.bounds();int x0=(int)(ox+b[0]*scale),y0=(int)(oy+b[1]*scale),x1=(int)(ox+b[2]*scale),y1=(int)(oy+b[3]*scale),middle=(x0+x1)/2;
            g.fill(x0,y0,x1,y0+1,0xff65d9d1);g.fill(x0,y1,x1,y1+1,0xff65d9d1);g.fill(x0,y0,x0+1,y1,0xff65d9d1);g.fill(x1,y0,x1+1,y1,0xff65d9d1);
            for(int[] p:new int[][]{{x0,y0},{x1,y0},{x0,y1},{x1,y1},{middle,y0-16}})g.fill(p[0]-3,p[1]-3,p[0]+4,p[1]+4,0xff65d9d1);
            g.fill(middle,y0-16,middle+1,y0,0xff65d9d1);
            if(nodes&&draft.active()!=null&&draft.active().has("points"))for(var item:draft.active().getAsJsonArray("points")){
                var p=item.getAsJsonArray();double[] point=nodePosition(draft.active(),p.get(0).getAsDouble(),p.get(1).getAsDouble());
                int x=(int)(ox+point[0]*scale),y=(int)(oy+point[1]*scale);g.fill(x-3,y-3,x+4,y+4,0xffffcc66);
            }
        }
        g.disableScissor();
    }
    /** GUI API 差异只改变调用签名，预览使用与世界相同的合成图。 */
    static void blit(GuiGraphics g,Identifier texture,int x,int y,int width,int height){
        //? if >=1.21.11 {
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,texture,x,y,0,0,width,height,1,1,1,1);
        //?} else {
        /*g.blit(texture,x,y,width,height,0,0,1,1,1,1);
        *///?}
    }
    /** 路径归一化节点映射到已旋转图层中心坐标。 */
    private static double[] nodePosition(JsonObject l,double u,double v){double x=(u-.5)*l.get("width").getAsDouble(),y=(v-.5)*l.get("height").getAsDouble(),a=Math.toRadians(l.get("rotation").getAsDouble());return new double[]{l.get("x").getAsDouble()+x*Math.cos(a)-y*Math.sin(a),l.get("y").getAsDouble()+x*Math.sin(a)+y*Math.cos(a)};}
    /** 点击入口先处理节点及变换柄，再选择顶层对象；Shift 保留已有多选。 */
    //? if >=1.21.11 {
    @Override public void onClick(MouseButtonEvent event,boolean doubleClick){begin(event.x(),event.y(),(event.modifiers()&1)!=0);}
    //?} else if neoforge {
    /*@Override public void onClick(double x,double y,int button){begin(x,y,net.minecraft.client.gui.screens.Screen.hasShiftDown());}
    *///?} else {
    /*@Override public void onClick(double x,double y){begin(x,y,net.minecraft.client.gui.screens.Screen.hasShiftDown());}
    *///?}
    /** 固定手势快照和中心，一次拖动仅记录一个撤销点。 */
    private void begin(double mx,double my,boolean append){
        layout();startX=(mx-ox)/scale;startY=(my-oy)/scale;node=-1;mode=0;
        if(!draft.selected.isEmpty()){
            double[] b=draft.bounds();cx=(b[0]+b[2])/2;cy=(b[1]+b[3])/2;
            if(Math.hypot(mx-(ox+cx*scale),my-(oy+b[1]*scale-16))<8)mode=3;
            else for(double x:new double[]{b[0],b[2]})for(double y:new double[]{b[1],b[3]})if(Math.hypot(mx-ox-x*scale,my-oy-y*scale)<8)mode=2;
            var l=draft.active();if(nodes&&l!=null&&l.has("points")&&!l.get("locked").getAsBoolean()){
                var points=l.getAsJsonArray("points");for(int i=0;i<points.size();i++){var p=points.get(i).getAsJsonArray();double[] xy=nodePosition(l,p.get(0).getAsDouble(),p.get(1).getAsDouble());if(Math.hypot(mx-ox-xy[0]*scale,my-oy-xy[1]*scale)<8){mode=5;node=i;}}
            }
        }
        if(mode==0){int hit=draft.hit(startX,startY);if(hit<0){draft.selected.clear();mode=4;}else{if(!draft.selected.contains(hit)||append)draft.select(hit,append);mode=1;}}
        start=draft.scene.deepCopy();double[] b=draft.bounds();cx=(b[0]+b[2])/2;cy=(b[1]+b[3])/2;
        startDistance=Math.max(1,Math.hypot(startX-cx,startY-cy));startAngle=Math.atan2(startY-cy,startX-cx);
        if(mode!=4)draft.checkpoint();
    }
    /** 原生拖动事件共用同一逻辑坐标算法。 */
    //? if >=1.21.11 {
    @Override protected void onDrag(MouseButtonEvent event,double dx,double dy){drag(event.x(),event.y(),dx,dy);}
    //?} else {
    /*@Override protected void onDrag(double x,double y,double dx,double dy){drag(x,y,dx,dy);}
    *///?}
    /** 移动、缩放、旋转和节点编辑即时更新；空白拖动仅改变视图。 */
    private void drag(double mx,double my,double dx,double dy){
        if(mode==0)return;if(mode==4){panX+=dx;panY+=dy;return;}double x=(mx-ox)/scale,y=(my-oy)/scale;
        if(mode==5){var l=draft.active();double a=Math.toRadians(-l.get("rotation").getAsDouble()),xx=x-l.get("x").getAsDouble(),yy=y-l.get("y").getAsDouble();
            var p=l.getAsJsonArray("points").get(node).getAsJsonArray();p.set(0,new com.google.gson.JsonPrimitive(Math.max(-4,Math.min(4,(xx*Math.cos(a)-yy*Math.sin(a))/l.get("width").getAsDouble()+.5))));
            p.set(1,new com.google.gson.JsonPrimitive(Math.max(-4,Math.min(4,(xx*Math.sin(a)+yy*Math.cos(a))/l.get("height").getAsDouble()+.5))));draft.changed();return;}
        double factor=mode==2?Math.max(.02,Math.min(20,Math.hypot(x-cx,y-cy)/startDistance)):1;
        double angle=mode==3?Math.toDegrees(Math.atan2(y-cy,x-cx)-startAngle):0;
        draft.transform(start,cx,cy,mode==1?x-startX:0,mode==1?y-startY:0,factor,angle);
    }
    /** 松开后刷新属性数值；编辑过程中不重建控件中断拖动。 */
    //? if >=1.21.11 {
    @Override public void onRelease(MouseButtonEvent event){mode=0;released.run();}
    //?} else {
    /*@Override public void onRelease(double x,double y){mode=0;released.run();}
    *///?}
    /** 滚轮缩放视图，元素缩放由角点与属性控制，避免混淆。 */
    //? if >=1.20.4 {
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
    //?} else {
    /*@Override public boolean mouseScrolled(double x,double y,double vertical){
    *///?}
        if(!isMouseOver(x,y))return false;zoom=Math.max(.2,Math.min(8,zoom*Math.pow(1.12,vertical)));return true;
    }
    /** 适配画布清除视图偏移，不改变任何图层位置或大小。 */
    void fit(){zoom=1;panX=panY=0;}
    /** 重建属性控件时保留画布视图和节点模式，避免每次松手跳回适配位置。 */
    void copyView(SignCanvas old){zoom=old.zoom;panX=old.panX;panY=old.panY;nodes=old.nodes;}
    /** 退出页面释放专属预览纹理，返回时下一帧重新生成。 */
    void release(){net.minecraft.client.Minecraft.getInstance().getTextureManager().release(texture);drawn=-1;}
    /** 原生旁白提示画布用途，属性框提供同等键盘可操作数值。 */
    @Override protected void updateWidgetNarration(NarrationElementOutput output){defaultButtonNarrationText(output);}
}
