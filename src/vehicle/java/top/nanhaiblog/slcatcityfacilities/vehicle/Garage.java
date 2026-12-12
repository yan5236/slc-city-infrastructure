package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** 当前车型的六色选择器和驾驶仪表，共用离线图集。 */
public final class Garage extends Screen {
    private static final Identifier DIAL=Identifier.fromNamespaceAndPath(Vehicles.ID,"textures/gui/s7.png");
    private static final Identifier DIGITS=Identifier.fromNamespaceAndPath(Vehicles.ID,"textures/gui/s7_digits.png");
    private static final String[] PAINT={"熔橙","钴蓝","珍珠白","碧绿","石墨黑","石榴红"};
    /** 设置读屏标题，打开后不自动进入部署。 */
    public Garage(){super(Component.literal("选择车辆"));}
    private static final Identifier SHOWROOM=Identifier.fromNamespaceAndPath(Vehicles.ID,"textures/gui/s7_showroom.png");
    /** 车漆按钮共用原版键鼠和读屏机制，左侧色块对应实车材质。 */
    private final class Swatch extends Button {
        private final int index;
        /** 按车漆顺序纵向排布，确认时只保存当前槽和颜色。 */
        Swatch(int x,int y,int i){
            super(x,y,83,18,Component.literal(PAINT[i]),button->{
                CarClient.paint=i;
                CarClient.slot=Minecraft.getInstance().player.getInventory().getSelectedSlot();
                Garage.this.onClose();
            },DEFAULT_NARRATION);
            index=i;
        }
        /** 高亮当前焦点，并绘制不会随字体变化的实际色标。 */
        protected void renderContents(GuiGraphics g,int mx,int my,float t){
            int x=getX(),y=getY();
            boolean focus=isHoveredOrFocused();
            g.fill(x,y,x+83,y+18,focus?0xffdeefff:0xff242e3b);
            g.fill(x+4,y+4,x+20,y+14,0xff000000|CarRender.COLORS[index]);
            g.drawString(Garage.this.font,getMessage(),x+27,y+5,focus?0xff101722:0xffeef3fd,false);
            if(focus)g.drawString(Garage.this.font,">",x+72,y+5,0xff172233,false);
        }
    }
    /** 将六种车漆逐一绑定到当前车型，确认后立即进入世界预览。 */
    protected void init(){
        for(int i=0;i<6;i++)addRenderableWidget(new Swatch(width/2+53,height/2-61+i*21,i));
    }
    /** 使用模型包自带的轻量版展示图，右边选色后在世界中预览。 */
    public void render(GuiGraphics g,int mx,int my,float t){
        int x=width/2,y=height/2;
        g.fill(x-148,y-95,x+148,y+95,0xf8101620);
        g.fill(x-148,y-95,x-145,y-68,0xff47d8ff);
        g.drawString(font,"选择车辆",x-136,y-84,-1);
        g.drawString(font,"YAOSUN    /    S7 R",x-68,y-84,0xff84dbff);
        g.drawString(font,"车身颜色",x+54,y-84,0xffa6becf);
        g.blit(RenderPipelines.GUI_TEXTURED,SHOWROOM,x-136,y-61,0,0,180,101,960,540,960,540);
        g.drawString(font,"曜隼  S7 R",x-135,y+50,-1);
        g.drawString(font,"双座    120 km/h",x-43,y+50,0xffb1c6d6);
        g.fill(x-136,y+70,x+136,y+71,0xff324155);
        g.drawString(font,"选色预览     /     右键部署     /     ESC 取消",x-135,y+78,0xffc3d4e0);
        super.render(g,mx,my,t);
    }
    /** 从数字图集中按目标宽高绘制一个斜体字符。 */
    private static void digit(GuiGraphics g,int value,int x,int y,int w,int h){
        g.blit(RenderPipelines.GUI_TEXTURED,DIGITS,x,y,value*96f,0,w,h,96,144,1152,144);
    }
    /** 在屏幕右下角按车内仪表的相同读数绘制表盘，字库第 10、11 号分别代表 R 和 N。 */
    static void dial(GuiGraphics g,Car c){
        int x=g.guiWidth()-74,y=g.guiHeight()-74;
        g.blit(RenderPipelines.GUI_TEXTURED,DIAL,x-68,y-68,0,0,136,136,512,512,512,512);
        int v=CarPose.kmh(c.speed()),gear=CarPose.gear(c.speed());
        digit(g,gear<0?10:gear==0?11:gear,x-6,y-9,12,18);
        String s=Integer.toString(v);
        for(int i=0;i<s.length();i++)digit(g,s.charAt(i)-48,x+46-(s.length()-i)*21,y+14,24,38);
        double angle=Math.toRadians(132+244*CarPose.rpm(c));
        for(int i=30;i<63;i++){
            int px=x+(int)Math.round(Math.cos(angle)*i),py=y+(int)Math.round(Math.sin(angle)*i);
            g.fill(px-1,py-1,px+1,py+1,0xffffffff);
        }
    }
}
