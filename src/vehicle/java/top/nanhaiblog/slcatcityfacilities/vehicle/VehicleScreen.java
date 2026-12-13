package top.nanhaiblog.slcatcityfacilities.vehicle;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import java.awt.*;
import java.awt.image.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;

/** 车辆操作页共用的等比画布。逻辑坐标与点击区域独立于玩家选择的 GUI 缩放。 */
abstract class VehicleScreen extends Screen {
    static final int WHITE=0xf3f7fa,DIM=0xa6b7c7,FOCUS=0xa1efdb,INK=0x101922,PLATE=0x202f3e;
    private static final Font FACE=DeckView.font();
    private final Identifier textureId;
    private final BufferedImage image;
    private DynamicTexture texture;
    private int lastX,lastY;
    private long lastFrame;
    int left,top,w,h;
    Graphics2D art;
    boolean dirty=true;

    /** 按逻辑分辨率分配当前界面的单独绘图缓冲，标题由游戏语言决定。 */
    VehicleScreen(String name,int width,int height){
        super(Component.translatable("vehicle."+name));
        textureId=Identifier.fromNamespaceAndPath(Vehicles.ID,"dynamic/"+name.toLowerCase(java.util.Locale.ROOT));
        image=new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB);
    }
    /** 保持页面居中且四周留出边界，窗口重排后立即重画。 */
    protected void init(){
        double scale=Math.min(width*.94/image.getWidth(),height*.92/image.getHeight());
        w=Math.max(1,(int)(image.getWidth()*scale));h=Math.max(1,(int)(image.getHeight()*scale));
        left=(width-w)/2;top=(height-h)/2;dirty=true;
    }
    /** 等候服务端回应时也继续推进世界和音乐。 */
    public boolean isPauseScreen(){return false;}
    /** 将横向 GUI 坐标还原到画布。 */
    int px(double x){return (int)((x-left)*image.getWidth()/w);}
    /** 将纵向 GUI 坐标还原到画布。 */
    int py(double y){return (int)((y-top)*image.getHeight()/h);}
    /** 使用统一坐标处理左键，拒绝其他按键触发部署或换座。 */
    public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(e.button()!=0)return false;
        dirty=true;click(px(e.x()),py(e.y()),twice);return true;
    }
    /** 子页按逻辑坐标执行操作，双击只用于重置视角。 */
    abstract void click(int x,int y,boolean twice);
    /** 子页绘制完整背景和内容，传入当前指针的逻辑坐标。 */
    abstract void draw(int x,int y);
    /** 判断逻辑坐标是否位于左闭右开的按钮内。 */
    static boolean inside(int mx,int my,int x,int y,int width,int height){
        return mx>=x&&mx<x+width&&my>=y&&my<y+height;
    }
    /** 填充指定半径的圆角矩形。 */
    void box(int x,int y,int w,int h,int r,int rgb){
        art.setColor(new Color(rgb));art.fillRoundRect(x,y,w,h,2*r,2*r);
    }
    /** 使用中英文字形并按可用宽度缩放字号，防止英文按钮溢出。 */
    void label(String text,int x,int y,int size,int color,int max,boolean center){
        art.setFont(FACE.deriveFont(Font.BOLD,(float)size));
        int length=art.getFontMetrics().stringWidth(text);
        if(length>max)art.setFont(art.getFont().deriveFont(size*(float)max/length));
        art.setColor(new Color(color));art.drawString(text,x-(center?art.getFontMetrics().stringWidth(text)/2:0),y);
    }
    /** 在游戏的渲染线程上传线性采样纹理，静止时只刷新动态内容。 */
    public void render(GuiGraphics g,int mx,int my,float t){
        int x=px(mx),y=py(my),iw=image.getWidth(),ih=image.getHeight();
        if(texture==null){
            texture=new DynamicTexture(()->"Vehicle UI",iw,ih,false){
                {sampler=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);}
            };
            Minecraft.getInstance().getTextureManager().register(textureId,texture);
        }
        if(dirty||lastX!=x||lastY!=y||System.nanoTime()-lastFrame>120_000_000L){
            art=image.createGraphics();DeckArt.smooth(art);
            draw(x,y);art.dispose();
            int[] raw=((DataBufferInt)image.getRaster().getDataBuffer()).getData();
            for(int i=0;i<raw.length;i++){
                int p=raw[i];raw[i]=(p&0xff00ff00)|((p&255)<<16)|((p>>>16)&255);
            }
            MemoryUtil.memIntBuffer(texture.getPixels().getPointer(),raw.length).put(raw);
            texture.upload();lastX=x;lastY=y;lastFrame=System.nanoTime();dirty=false;
        }
        g.fill(0,0,width,height,0x94050b11);
        g.blit(RenderPipelines.GUI_TEXTURED,textureId,left,top,0,0,w,h,iw,ih,iw,ih);
    }
    /** 屏幕关闭时归还 GPU 纹理，不为每次打开保留副本。 */
    public void removed(){
        if(texture!=null){Minecraft.getInstance().getTextureManager().release(textureId);texture=null;}
        super.removed();
    }
}
