package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.awt.image.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import top.nanhaiblog.slcatcityfacilities.compat.Ids;

/** 非暂停的车间界面。所有选择都在本机试装，只有点击安装才请求修改准心前的实车。 */
final class TuningScreen extends VehiclePage {
    private static final Identifier ID=Ids.of(Vehicles.ID,"dynamic/workshop");
    static final int W=1440,H=810;
    final Car target;
    final Tune installed;
    Tune draft;
    int category;
    private int left,top,w,h;
    private double angle=58,elevation=15;
    private boolean dragging;
    private final TuningView view=new TuningView();
    private final BufferedImage image=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);
    private DynamicTexture texture;
    private BufferedImage last;
    private int mouseX,mouseY;
    private boolean dirty=true;

    /** 缓存初始配置用于比较和服务端乐观校验，未瞄准车辆时仍能试装预览。 */
    TuningScreen(Car target){
        super(Component.translatable("vehicle.tuner"));
        this.target=target;draft=installed=target==null?Tune.STOCK:target.tune();
    }

    /** 保持展车和按钮等比缩放，留出少量世界画面边缘。 */
    protected void init(){
        double s=Math.min(width*.965/W,height*.965/H);
        w=(int)Math.round(W*s);h=(int)Math.round(H*s);left=(width-w)/2;top=(height-h)/2;
        dirty=true;
    }

    /** 联机驾驶者可以继续移动，服务器提交时会再次拦截已驶离的车辆。 */
    public boolean isPauseScreen(){return false;}

    /** 左边模型区域捕获拖动，右侧和底部控件使用与绘图一致的命中范围。 */
    boolean press(double mx,double my,int button,boolean twice){
        if(button!=0)return false;
        int x=(int)((mx-left)*W/w),y=(int)((my-top)*H/h);
        if(x>=0&&x<788&&y>=95&&y<585){
            if(twice){angle=58;elevation=15;}
            dragging=true;return true;
        }
        dirty=true;return view.click(x,y);
    }

    /** 水平拖动环绕 360 度，垂直拖动在低视角和俯视之间切换。 */
    boolean drag(double mx,double my,double dx,double dy){
        if(!dragging)return false;
        angle+=dx*W/w*.41;elevation=net.minecraft.util.Mth.clamp(elevation+dy*H/h*.14,4,50);return true;
    }

    /** 释放鼠标后停止旋转，保留当前观察角用于换件对比。 */
    boolean release(double mx,double my){boolean old=dragging;dragging=false;return old;}

    /** 仅发送当前目标、旧配置与新配置，实际安装结果由服务器提示。 */
    void apply(){
        if(target==null||target.isRemoved()||draft.equals(installed))return;
        VehicleClientPackets.send(VehiclePackets.WORKSHOP,new Workshop.Request(Workshop.FIT,target.getId(),installed.bits(),draft.bits()));
        onClose();
    }

    /** 只在视图变化时合成并上传线性采样纹理，避免静止界面重复复制像素。 */
    private void upload(BufferedImage car,int x,int y){
        view.draw(image,this,car,x,y);
        if(texture==null){
            texture=VehiclePage.texture(W,H);
            Minecraft.getInstance().getTextureManager().register(ID,texture);
        }
        int[] raw=((DataBufferInt)image.getRaster().getDataBuffer()).getData();
        for(int i=0;i<raw.length;i++){
            int p=raw[i];raw[i]=(p&0xff00ff00)|((p&255)<<16)|((p>>>16)&255);
        }
        VehiclePage.pixels(texture,raw);
        texture.upload();last=car;mouseX=x;mouseY=y;dirty=false;
    }

    /** 按目标车的实时门窗、灯光和草稿尾翼预览，未瞄准时显示原厂静态车。 */
    public void render(GuiGraphics g,int mx,int my,float t){
        var car=Showroom.orbit(target,draft.part(Tune.AERO),(int)angle,(int)elevation);
        int x=(mx-left)*W/w,y=(my-top)*H/h;
        if(dirty||last!=car||x!=mouseX||y!=mouseY)upload(car,x,y);
        g.fill(0,0,width,height,0xaa050810);
        VehiclePage.blit(g,ID,left,top,0,0,w,h,W,H,W,H);
    }

    /** 关闭时释放本次车间的动态纹理，退出而未提交的草稿自然丢弃。 */
    public void removed(){
        if(texture!=null){Minecraft.getInstance().getTextureManager().release(ID);texture=null;dirty=true;}
        super.removed();
    }
}
