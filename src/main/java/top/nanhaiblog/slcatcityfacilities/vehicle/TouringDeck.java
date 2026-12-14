package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.awt.*;
import static top.nanhaiblog.slcatcityfacilities.vehicle.DeckArt.*;
import static top.nanhaiblog.slcatcityfacilities.vehicle.VehicleText.tr;

/** 优立车控页。左侧展示真实车身，右侧用车头向上的俯视图标出门盖，行驶时只锁门盖。 */
final class TouringDeck {
    private static final int INK=0x0c131e,BASE=0x192637,HOVER=0x2b4055,LINE=0x314357,CYAN=0x8ce4ff;
    private static final int CENTER=986;
    private static final Font FACE=DeckView.font(),LATIN=new Font("SansSerif",Font.PLAIN,20);
    private Graphics2D g;
    private Car car;
    private Touch touch;

    @FunctionalInterface interface Touch {
        /** 登记当前帧的逻辑坐标与回调，返回鼠标是否悬停，禁用的按钮不登记。 */
        boolean add(int x,int y,int w,int h,Runnable action);
    }

    /** 由车尾的折线徽标构成顶栏标识，保持两翼和中央折角的间隙。 */
    static void badge(Graphics2D g){
        g.setPaint(new GradientPaint(0,24,new Color(WHITE),0,51,new Color(0x75b3ce)));
        g.fillPolygon(new int[]{34,45,60,75,86,60},new int[]{25,25,40,25,25,52},6);
        g.fillPolygon(new int[]{51,69,60},new int[]{25,25,34},3);
    }

    /** 在共享车机画布中绘制当前车辆和控制区。页面变化时回调由 DeckView 和本帧命中表一起替换。 */
    void controls(Graphics2D graphics,Car current,Touch hits){
        g=graphics;car=current;touch=hits;
        TouringScene.draw(g,car);
        speed();
        if(car.cabin.state.page()==Cabin.LIGHTS)lights();
        else doors();
    }

    /** 填充控制区，圆角使用半径，所有坐标均以 1280 × 600 的画布为准。 */
    private void box(int x,int y,int w,int h,int r,int rgb){
        g.setColor(new Color(rgb));g.fillRoundRect(x,y,w,h,r*2,r*2);
    }

    /** 按实际字宽居中短标签或左对齐标题，长英文等比缩小，避免裁掉车门方位或开关状态。 */
    private void text(String s,int x,int y,int size,int rgb,int max,boolean center,boolean bold){
        var face=s.chars().allMatch(c->c<128)?LATIN:FACE;
        g.setFont(face.deriveFont(bold?Font.BOLD:Font.PLAIN,(float)size));
        int width=g.getFontMetrics().stringWidth(s);
        if(width>max)g.setFont(g.getFont().deriveFont(size*(float)max/width));
        g.setColor(new Color(rgb));DeckArt.label(g,s,x-(center?g.getFontMetrics().stringWidth(s)/2:0),y);
    }

    /** 按实际数字宽度排版速度、单位和挡位。绿色转向箭头与驾驶仪表同色，同步显示左右转向及双闪的亮灭相位。 */
    private void speed(){
        String value=Integer.toString(CarPose.kmh(car.speed()));
        text(value,42,165,88,WHITE,195,false,false);
        int x=42+g.getFontMetrics().stringWidth(value)+13;
        text("km/h",x,161,21,0xd0e4f5,78,false,false);
        int gear=car.tune().gear(car.speed());
        box(x+73,133,1,32,0,0x849db5);
        text(gear<0?"R":gear==0?"N":"D"+gear,x+93,163,32,MINT,68,false,true);
        int flash=car.controls.flash(),beam=car.controls.beam();
        if((flash&1)!=0)icon(g,ARROW_L,58,201,29,DrivingHud.TURN_GREEN);
        if(beam!=0)icon(g,beam==CarControls.HIGH?MAIN:DIPPED,103,201,30,beam==CarControls.HIGH?CYAN:MINT);
        if((flash&2)!=0)icon(g,ARROW_R,148,201,29,DrivingHud.TURN_GREEN);
    }

    /** 以驾驶员的前后左右对应四扇门。俯视图同步显示开度，收起全部门盖只在停车且有开口时可用。 */
    private void doors(){
        boolean any=false,locked=car.moving();
        for(int i=0;i<car.spec().panels();i++)any|=car.open(i);
        text(tr("doors"),730,107,28,WHITE,228,false,true);
        boolean canClose=!locked&&any;
        boolean hover=canClose&&touch.add(983,70,262,52,()->DeckClient.command(Cabin.CLOSE_ALL,0));
        if(canClose)box(983,70,262,52,17,hover?WHITE:MINT);
        else if(!locked)icon(g,CHECK,1014,96,25,MINT);
        text(tr(locked?"locked":any?"closeAll":"closedAll"),canClose?1114:1136,103,19,
            canClose?INK:locked?MUTED:MINT,canClose?238:213,true,canClose);
        g.setPaint(new RadialGradientPaint(CENTER,303,195,new float[]{0,.57f,1},
            new Color[]{new Color(0x34536d),new Color(0x15283b),new Color(INK)}));
        g.fillRect(795,128,389,367);
        var plan=Showroom.plan(car);
        if(plan!=null)g.drawImage(plan,CENTER-258,175,516,258,null);
        lid(2,129);
        lid(3,429);
        for(int i=0;i<car.spec().windows();i++)door(i<2?i:i+2,i%2==0?-1:1,i<2?264:349);
    }

    /** 单击发送绝对目标，防止同车乘员同时操作导致门盖连续翻转。行驶时不注册任何开门热区。 */
    private boolean panel(int part,int x,int y,int w,int h){
        int target=part+(car.open(part)?0:car.spec().panels());
        return !car.moving()&&touch.add(x,y,w,h,()->DeckClient.command(Cabin.PANEL,target));
    }

    /** 前后盖位于车身中轴线上，开盖时改用高亮底色和打开状态文字。 */
    private void lid(int part,int y){
        boolean open=car.open(part),hover=panel(part,CENTER-99,y,198,49);
        int fg=car.moving()?MUTED:open?INK:WHITE;
        box(CENTER-99,y,198,49,16,open?MINT:hover?HOVER:BASE);
        icon(g,part==2?HOOD:BOOT,CENTER-74,y+25,27,open?INK:CYAN);
        text(tr("panel."+part),CENTER-27,y+32,20,fg,69,true,true);
        text(tr(open?"opened":"closed"),CENTER+54,y+31,16,open?INK:MUTED,72,true,false);
    }

    /** 车门按钮通过细线指向真实门位。开门时按钮和连接点同时点亮，关门后恢复低亮。 */
    private void door(int part,int side,int cy){
        int cx=CENTER+side*181,from=cx-side*75,end=CENTER+side*56;
        boolean open=car.open(part),hover=panel(part,cx-75,cy-36,150,72);
        int accent=open?MINT:hover?CYAN:0x6f94af;
        g.setColor(new Color(accent));g.drawLine(from,cy,end,cy);g.fillOval(end-4,cy-4,8,8);
        box(cx-75,cy-36,150,72,17,open?0x17443f:hover?HOVER:BASE);
        text(tr("panel."+part),cx,cy-4,22,car.moving()?MUTED:WHITE,138,true,true);
        text(tr(open?"opened":"closed"),cx,cy+22,17,open?MINT:MUTED,130,true,false);
    }

    /** 绘制主灯、转向和四窗控制区。左右转向键使用驾驶仪表的绿色，独立的双闪警告三角仍用红色。 */
    private void lights(){
        text(tr("lamps"),730,101,26,WHITE,250,false,true);
        lamp(0,114,"off",-1,Cabin.BEAM,CarControls.OFF,MINT);
        lamp(1,114,"low",DIPPED,Cabin.BEAM,CarControls.LOW,MINT);
        lamp(2,114,"high",MAIN,Cabin.BEAM,CarControls.HIGH,CYAN);
        lamp(0,175,"left",ARROW_L,Cabin.SIGNAL,CarControls.LEFT,DrivingHud.TURN_GREEN);
        lamp(1,175,"hazard",WARNING,Cabin.SIGNAL,CarControls.HAZARD,0xff908c);
        lamp(2,175,"right",ARROW_R,Cabin.SIGNAL,CarControls.RIGHT,DrivingHud.TURN_GREEN);
        text(tr("windows"),730,268,26,WHITE,250,false,true);
        for(int i=0;i<car.spec().windows();i++)window(i,282+52*i);
    }

    /** 选中后文字保持高亮，转向图标跟随车辆继电器闪烁。点击当前转向键可取消，主灯独立切换。 */
    private void lamp(int column,int y,String name,int symbol,int action,int value,int accent){
        int x=730+column*174;
        var c=car.controls;
        boolean turn=action==Cabin.SIGNAL,on=(turn?c.signal():c.beam())==value;
        boolean hover=touch.add(x,y,165,53,()->DeckClient.command(action,turn&&on?0:value));
        box(x,y,165,53,15,on?0x2b4254:hover?HOVER:BASE);
        if(symbol>=0)icon(g,symbol,x+35,y+26,28,on&&(!turn||c.flash()!=0)?accent:MUTED);
        text(tr(name),x+(symbol<0?82:100),y+34,20,on?accent:WHITE,117,true,on);
        if(on)box(x+60,y+49,45,3,1,accent);
    }

    /** 每行高亮目标档位，窗名下侧的细线独立显示玻璃实时开度，动画中途也允许换档。 */
    private void window(int index,int y){
        var c=car.controls;
        text(tr("window."+index),730,y+28,19,WHITE,107,false,false);
        box(730,y+37,99,3,1,LINE);
        box(730,y+37,Math.round(c.opening(index)*99),3,1,MINT);
        box(850,y,395,45,13,BASE);
        for(int i=0;i<=4;i++){
            int x=850+79*i,value=index*5+i;
            boolean on=c.target(index)==i,hover=touch.add(x,y,79,45,()->DeckClient.command(Cabin.WINDOW,value));
            if(on||hover)box(x+2,y+2,75,41,11,on?MINT:HOVER);
            text(i==0?tr("shut"):i==4?tr("open"):i*25+"%",x+39,y+29,18,on?INK:WHITE,71,true,on);
        }
    }
}
