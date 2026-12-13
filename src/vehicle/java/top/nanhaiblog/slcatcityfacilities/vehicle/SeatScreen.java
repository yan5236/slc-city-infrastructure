package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.awt.*;
import java.awt.geom.Path2D;
import net.minecraft.client.input.KeyEvent;
import static top.nanhaiblog.slcatcityfacilities.vehicle.VehicleText.tr;

/** 按左舵实际方向绘制俯视线框。颜色与座位号码同时标识乘员，服务端同步后才改变当前座位。 */
final class SeatScreen extends VehicleScreen {
    private static final int SELF=0xffda43,TAKEN=0xff923d;
    private final Car car;
    private int pending=-1,wait;

    /** 绑定打开时所乘车辆，避免跨车或断线后误操作。 */
    SeatScreen(Car car){super("seatMap",920,800);this.car=car;}
    /** 按车内横向偏移排列座位，后排中座居中显示。 */
    private int cx(int seat){return 285+(int)Math.round(car.spec().seats()[seat][0]*258);}
    /** 前后排使用独立行，双座车型居中。 */
    private int cy(int seat){return seat>=2?496:car.spec().windows()==4?326:392;}
    /** 离车和换座成功时收起，未能占到座位时保留界面并刷新占用情况。 */
    public void tick(){
        if(minecraft.player==null||minecraft.player.getVehicle()!=car||car.isRemoved()
            ||pending>=0&&car.seat(pending)==minecraft.player.getId()){onClose();return;}
        if(wait>0&&--wait==0)pending=-1;
    }
    /** 再次按下换座键也可以关闭。 */
    public boolean keyPressed(KeyEvent e){
        if(Dashboard.SEATS.matches(e)){onClose();return true;}
        return super.keyPressed(e);
    }
    /** 点击空座发送指定编号，行驶时不可交接驾驶权，服务端还会复核。 */
    void click(int x,int y,boolean twice){
        if(inside(x,y,835,15,70,70)){onClose();return;}
        int self=car.seatOf(minecraft.player.getId());
        for(int i=0;i<car.spec().seats().length;i++){
            if(!inside(x,y,cx(i)-51,cy(i)-62,102,124)||car.seat(i)>=0||pending>=0)continue;
            if(self<0||car.moving()&&(i==0||self==0))return;
            pending=i;wait=30;DeckClient.command(Cabin.SEAT,i);
        }
    }
    /** 绘制朝上车头、风挡、镜壳、方向盘、门缝和后窗，后门只为四门车绘制。 */
    private void outline(){
        art.setStroke(new BasicStroke(4,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        art.setColor(new Color(0x849cae));
        var side=new Path2D.Float();
        side.moveTo(0,83);side.curveTo(125,83,163,111,179,169);
        side.lineTo(191,270);side.lineTo(195,566);side.quadTo(193,694,148,716);side.quadTo(101,741,0,741);
        var transform=art.getTransform();
        for(int sign:new int[]{-1,1}){
            art.setTransform(transform);art.translate(285,0);art.scale(sign,1);art.draw(side);
            art.drawArc(53,116,106,50,188,135);
            art.drawRoundRect(188,234,39,26,14,14);
            art.drawLine(177,274,177,388);
            if(car.spec().windows()==4)art.drawLine(177,427,177,550);
            art.drawLine(89,694,149,683);
        }
        art.setTransform(transform);
        art.drawArc(131,156,308,79,5,170);
        art.drawLine(132,193,151,246);art.drawLine(438,193,419,246);
        art.drawArc(151,217,268,58,0,180);
        art.drawArc(141,553,288,62,0,180);art.drawArc(141,578,288,106,180,180);
        art.drawLine(141,583,141,632);art.drawLine(429,583,429,632);
        int x=cx(0),y=cy(0)-91;
        art.drawOval(x-25,y-25,50,50);art.drawLine(x-24,y,x+24,y);art.drawLine(x,y,x,y+22);
    }
    /** 当前座位为黄，其他乘员为橙，空座为浅蓝灰；悬停时列出目标位置。 */
    void draw(int x,int y){
        box(0,0,920,800,0,INK);outline();
        DeckArt.icon(art,DeckArt.CLOSE,870,50,32,WHITE);
        int self=car.seatOf(minecraft.player.getId()),focus=self;
        for(int i=0;i<car.spec().seats().length;i++){
            int a=cx(i),b=cy(i);
            boolean hover=inside(x,y,a-51,b-62,102,124);
            if(hover)focus=i;
            int color=i==self?SELF:car.seat(i)>=0?TAKEN:hover?FOCUS:0x91abbc;
            box(a-47,b-54,94,108,22,color);box(a-37,b-45,74,78,15,PLATE);
            box(a-27,b+39,54,20,8,color);
            label(""+(i+1),a,b+8,36,color,68,true);
        }
        label(tr("seatMap"),541,166,40,WHITE,340,false);
        label(car.spec().title(),542,211,24,DIM,340,false);
        for(int i=0;i<3;i++){
            box(542,278+65*i,28,28,8,i==0?SELF:i==1?TAKEN:0x91abbc);
            label(tr(i==0?"you":i==1?"occupied":"available"),589,303+65*i,25,WHITE,290,false);
        }
        box(542,480,325,2,0,PLATE);
        if(focus>=0)label(tr("seat."+focus),542,550,30,FOCUS,340,false);
        label(tr("switchHint"),542,615,22,DIM,345,false);
        if(car.moving())label(tr("stopDriver"),542,657,20,SELF,346,false);
    }
}
