package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;
//? if >=1.21.11 {
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.input.*;
import net.minecraft.client.renderer.RenderPipelines;
//?}

/** 固定逻辑画布的输入和纹理适配，所有页面共享按钮命中与拖动逻辑。 */
abstract class VehiclePage extends Screen {
    /** 标题沿用各页面的翻译键。 */
    VehiclePage(Component title){super(title);}
    /** 子页面决定是否接收点击，坐标始终使用原生 GUI 单位。 */
    abstract boolean press(double x,double y,int button,boolean twice);
    /** 默认没有拖动目标，旋转展车和车机滑条自行捕获。 */
    boolean drag(double x,double y,double dx,double dy){return false;}
    /** 默认不消费松键，子页可在此提交预览的播放位置。 */
    boolean release(double x,double y){return false;}
    /** 非车内页面只用原版 Esc 关闭，不拦截其他按键。 */
    KeyMapping closeKey(){return null;}
    //? if >=1.21.11 {
    /** 新输入事件直接提供双击标记，保留原生双击阈值。 */
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){return press(e.x(),e.y(),e.button(),twice);}
    /** 将当前坐标和两轴增量传给同一拖动处理器。 */
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){return drag(e.x(),e.y(),dx,dy);}
    /** 用实际松开位置结束当前手势。 */
    @Override public boolean mouseReleased(MouseButtonEvent e){return release(e.x(),e.y());}
    /** 再按车内面板对应按键即退出，其余操作交还原版。 */
    @Override public boolean keyPressed(KeyEvent event){
        if(closeKey()!=null&&closeKey().matches(event)){onClose();return true;}
        return super.keyPressed(event);
    }
    //?} else {
    /*private long lastClick;
    private double lastX,lastY;
    // 旧输入仅提供按键时间和坐标，同一区域内连续两次左键可复位视角。
    @Override public boolean mouseClicked(double x,double y,int button){
        long now=System.nanoTime();
        boolean twice=lastClick!=0&&now-lastClick<250_000_000L&&Math.hypot(x-lastX,y-lastY)<5;
        lastClick=button==0?now:0;lastX=x;lastY=y;
        return press(x,y,button,twice);
    }
    // 旧版坐标和相对位移已是 GUI 单位，无需再次缩放。
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){return drag(x,y,dx,dy);}
    // 松开时只传最终坐标，是否已有手势由页面判断。
    @Override public boolean mouseReleased(double x,double y,int button){return release(x,y);}
    // 使用可改绑的键码和扫描码，避免硬编码字母键。
    @Override public boolean keyPressed(int key,int scan,int modifiers){
        if(closeKey()!=null&&closeKey().matches(key,scan)){onClose();return true;}
        return super.keyPressed(key,scan,modifiers);
    }
    *///?}

    /** 按画布分辨率创建线性采样纹理，实际所有权由游戏纹理管理器接管。 */
    static DynamicTexture texture(int width,int height){
        //? if >=1.21.11 {
        return new DynamicTexture(()->"Vehicle UI",width,height,false){
            {sampler=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);}
        };
        //?} else {
        /*var texture=new DynamicTexture(width,height,false);
        texture.setFilter(true,false);
        return texture;
        *///?}
    }
    /** 将已转为本机 RGBA 排列的整帧数据批量写入，旧版通过只读地址访问器避免逐点 JNI 调用。 */
    static void pixels(DynamicTexture texture,int[] raw){
        //? if >=1.21.11 {
        long address=texture.getPixels().getPointer();
        //?} else {
        /*long address=((top.nanhaiblog.slcatcityfacilities.vehicle.mixin.VehiclePixels)(Object)texture.getPixels()).slcatPixels();
        *///?}
        MemoryUtil.memIntBuffer(address,raw.length).put(raw);
    }
    /** 以相同的源矩形与目标尺寸绘制，适配旧版宽高与 UV 参数顺序。 */
    static void blit(GuiGraphics g,Identifier id,int x,int y,float u,float v,int w,int h,int rw,int rh,int tw,int th){
        //? if >=1.21.11 {
        g.blit(RenderPipelines.GUI_TEXTURED,id,x,y,u,v,w,h,rw,rh,tw,th);
        //?} else {
        /*g.blit(id,x,y,w,h,u,v,rw,rh,tw,th);
        *///?}
    }
}
