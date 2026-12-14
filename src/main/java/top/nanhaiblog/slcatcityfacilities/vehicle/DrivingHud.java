package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import top.nanhaiblog.slcatcityfacilities.compat.Ids;
import static top.nanhaiblog.slcatcityfacilities.vehicle.VehicleText.tr;

/** 所有车型共用的驾驶员叠加仪表。只读取实车数据，实体座舱和车机的款式不影响此组件。 */
final class DrivingHud {
    static final int TURN_GREEN=0x70ff91;
    private static final Identifier DIAL=Ids.of(Vehicles.ID,"textures/gui/s7.png");
    private static final Identifier DIGITS=Ids.of(Vehicles.ID,"textures/gui/s7_digits.png");

    /** 将表盘固定在右下角，第一人称随可用画面缩放。绘制结束后恢复画布，避免改变其他模组的界面。 */
    static void draw(GuiGraphics g,Car car,boolean firstPerson){
        //? if >=1.21.11 {
        g.pose().pushMatrix();
        //?} else {
        /*g.pose().pushPose();
        *///?}
        if(firstPerson){
            float scale=net.minecraft.util.Mth.clamp(g.guiWidth()/1040f,.5f,1f);
            //? if >=1.21.11 {
            g.pose().translate(g.guiWidth(),g.guiHeight()).scale(scale,scale).translate(-g.guiWidth(),-g.guiHeight());
            //?} else {
            /*g.pose().translate(g.guiWidth(),g.guiHeight(),0);
            g.pose().scale(scale,scale,1);
            g.pose().translate(-g.guiWidth(),-g.guiHeight(),0);
            *///?}
        }
        dial(g,car);
        //? if >=1.21.11 {
        g.pose().popMatrix();
        //?} else {
        /*g.pose().popPose();
        *///?}
    }

    /** 从数字图集中按目标宽高绘制一个斜体字符。 */
    private static void digit(GuiGraphics g,int value,int x,int y,int w,int h){
        VehiclePage.blit(g,DIGITS,x,y,value*96f,0,w,h,96,144,1152,144);
    }
    /** 右下角同步绘制速度、挡位、转速及灯光指示，指示箭头最后绘制以免被指针遮挡。 */
    private static void dial(GuiGraphics g,Car c){
        int x=g.guiWidth()-74,y=g.guiHeight()-74;
        VehiclePage.blit(g,DIAL,x-68,y-68,0,0,136,136,512,512,512,512);
        int v=CarPose.kmh(c.speed()),gear=c.tune().gear(c.speed());
        digit(g,gear<0?10:gear==0?11:gear,x-6,y-9,12,18);
        String s=Integer.toString(v);
        for(int i=0;i<s.length();i++)digit(g,s.charAt(i)-48,x+46-(s.length()-i)*21,y+14,24,38);
        if(Math.abs(c.slip())>4){
            g.fill(x-42,y-70,x+42,y-56,0xd6091119);
            g.drawCenteredString(Minecraft.getInstance().font,tr("drift",Math.round(Math.abs(c.slip()))),x,y-67,0xffd5ff42);
        }
        double angle=Math.toRadians(132+244*CarPose.rpm(c));
        for(int i=30;i<63;i++){
            int px=x+(int)Math.round(Math.cos(angle)*i),py=y+(int)Math.round(Math.sin(angle)*i);
            g.fill(px-1,py-1,px+1,py+1,0xffffffff);
        }
        indicators(g,c,x,y);
    }

    /** 在原仪表的空白区绘制两侧箭头和近远光标志；远光用蓝色直线，近光用绿色斜线。 */
    private static void indicators(GuiGraphics g,Car c,int x,int y){
        int flash=c.controls.flash();
        if((flash&1)!=0)arrow(g,x-23,y-8,-1);
        if((flash&2)!=0)arrow(g,x+23,y-8,1);
        int beam=c.controls.beam();
        if(beam==0)return;
        int color=beam==CarControls.HIGH?0xff62baff:0xff7effb9;
        g.fill(x+1,y-27,x+7,y-20,color);
        g.fill(x+7,y-26,x+9,y-21,color);
        for(int i=0;i<3;i++)for(int j=0;j<7;j++){
            int yy=y-27+i*3+(beam==CarControls.LOW?2-j/3:0);
            g.fill(x-8+j,yy,x-7+j,yy+1,color);
        }
    }

    /** 以驾驶员为参照绘制实心箭头。为车内共用的转向绿色补上不透明通道，使用像素填充避免游戏字体缺失符号。 */
    private static void arrow(GuiGraphics g,int x,int y,int side){
        int green=0xff000000|TURN_GREEN;
        g.fill(x-5,y-1,x+6,y+2,green);
        for(int i=0;i<6;i++){
            int xx=x+side*(i+2);
            g.fill(xx,y-5+i,xx+1,y+6-i,green);
        }
    }
}
