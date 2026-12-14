package top.nanhaiblog.slcatcityfacilities.vehicle;

import static top.nanhaiblog.slcatcityfacilities.vehicle.VehicleText.tr;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Locale;

/** 车间的逻辑画布。读数全部取自服务端同款标定表，基准为打开时的实车，不会在选配时漂移。 */
final class TuningView {
    private static final int INK=0x0b1016,PANEL=0x151d27,LINE=0x2b3643,DIM=0x9facbf,
        WHITE=0xf5f7fa,ACID=0xd1ff42,RED=0xff785f;
    private static final Font CN=DeckView.font(),EN=new Font("SansSerif",Font.BOLD,20);
    private static final String[] GROUP={"tune.0","tune.1","tune.2","tune.3","tune.4","tune.5","tune.6","tune.7"};
    private static final String[][] PARTS={
        {"tune.8","tune.9","tune.10","tune.11"},
        {"tune.12","tune.13","tune.14","tune.15"},
        {"tune.16","tune.17","tune.18","tune.19"},
        {"tune.20","tune.21","tune.22","tune.23"},
        {"tune.24","tune.25","tune.26","tune.27"},
        {"tune.28","tune.29","tune.30","tune.31"},
        {"tune.32","tune.33","tune.34","tune.35"},
        {"tune.36","tune.37","tune.38","tune.39"}};
    private static final String[] NOTES={
        "tune.40",
        "tune.41",
        "tune.42",
        "tune.43",
        "tune.44",
        "tune.45",
        "tune.46",
        "tune.47"};
    private static final Tune[] SETS={Tune.STOCK,Tune.STREET,Tune.RACE,Tune.DRIFT};
    private static final String[] NAMES={"tune.32","tune.48","tune.49","tune.50"};
    private final ArrayList<Hit> hits=new ArrayList<>();
    private record Hit(Rectangle area,Runnable run){}
    private Graphics2D g;
    private int mx,my;

    /** 按当前实际绘制的按钮命中，未显示的配件不会接收点击。 */
    boolean click(int x,int y){
        for(var hit:hits)if(hit.area.contains(x,y)){hit.run.run();return true;}
        return false;
    }

    /** 使用不透明色覆盖整个矩形，保证上一次上传的通道转换不影响后续绘图。 */
    private void box(int x,int y,int w,int h,int rgb){g.setColor(new Color(rgb));g.fillRect(x,y,w,h);}

    /** 中文与数字分别使用项目字体和系统无衬线体，坐标以文字基线为准。 */
    private void text(String s,int x,int y,int size,int color,boolean bold){
        g.setColor(new Color(color));
        g.setFont((s.chars().allMatch(c->c<128)?EN:CN).deriveFont(bold?Font.BOLD:Font.PLAIN,(float)size));
        DeckArt.label(g,s,x,y);
    }

    /** 将同一控件的点击范围与悬停状态绑定在一起，返回是否命中。 */
    private boolean hit(int x,int y,int w,int h,Runnable run){
        var rect=new Rectangle(x,y,w,h);hits.add(new Hit(rect,run));return rect.contains(mx,my);
    }

    /** 绘制可选配件或预设，实心荧光色表示当前选择，悬停只改变底色。 */
    private void button(int x,int y,int w,int h,String label,boolean on,Runnable run){
        boolean over=hit(x,y,w,h,run);
        box(x,y,w,h,on?ACID:over?0x415064:0x23303d);
        int size=h>48?22:19;
        g.setFont(CN.deriveFont(Font.BOLD,(float)size));
        int length=g.getFontMetrics().stringWidth(label);
        if(length>w-12)g.setFont(g.getFont().deriveFont((w-12)*size/(float)length));
        g.setColor(new Color(on?INK:WHITE));
        DeckArt.label(g,label,x+(w-g.getFontMetrics().stringWidth(label))/2,y+h/2+7);
    }

    /** 绘制单项对比。时间、质量与制动距离用反向着色，短于基准时标为提升。 */
    private void metric(int y,String label,String unit,float current,float old,float limit,boolean lower,int precision){
        text(label,824,y,19,DIM,false);
        String pattern="%."+precision+"f";
        boolean valid=Float.isFinite(current);
        text(valid?String.format(Locale.ROOT,pattern,current):"--",968,y,23,WHITE,true);
        text(unit,1044,y,15,DIM,false);
        int start=1112;
        box(start,y-11,180,6,LINE);
        if(valid)box(start,y-11,net.minecraft.util.Mth.clamp((int)(180*current/limit),0,180),6,WHITE);
        if(Float.isFinite(old))box(start+net.minecraft.util.Mth.clamp((int)(180*old/limit),0,180),y-15,2,14,ACID);
        float delta=current-old;
        boolean diff=Float.isFinite(delta)&&Math.abs(delta)>=.5*Math.pow(.1,precision);
        text(diff?String.format(Locale.ROOT,"%+."+precision+"f",delta):"—",1323,y,20,
            diff?(delta<0==lower?ACID:RED):DIM,true);
    }

    /** 直接调用驱动力计算，横轴每格一百公里时速，灰线在旧配置的极速处终止。 */
    private void plot(Tune kit,int color){
        var path=new Path2D.Float();
        for(int i=0;i<=kit.top();i++){
            float x=44+1.71f*i,y=720-2850*kit.drive(i/72f);
            if(i==0)path.moveTo(x,y);else path.lineTo(x,y);
        }
        g.setColor(new Color(color));g.setStroke(new BasicStroke(3));g.draw(path);
    }

    /** 左侧布置带地面投影的真实展车、车型铭牌和同刻度牵引曲线。 */
    private void bay(TuningScreen s,BufferedImage car){
        g.setPaint(new GradientPaint(0,76,new Color(0x2c3b4d),0,566,new Color(0x101821)));
        g.fillRect(0,76,788,491);
        g.setClip(0,76,788,491);
        for(int i=-6;i<=6;i++){
            g.setColor(new Color(0x344453));g.drawLine(394+i*69,400,394+i*126,566);
        }
        for(int y:new int[]{400,415,437,470,518})box(0,y,788,1,0x344453);
        text(s.draft.spec().title(),42,132,21,ACID,true);
        text(s.draft.power()+" PS",36,215,74,WHITE,true);
        text(s.draft.spec().color(s.target==null?0:s.target.paint()),485,131,17,DIM,true);
        g.setPaint(new RadialGradientPaint(394,443,332,new float[]{0,.72f,1},
            new Color[]{new Color(0,0,0,200),new Color(0,0,0,145),new Color(0,0,0,0)}));
        var transform=g.getTransform();g.translate(0,443);g.scale(1,.215);g.translate(0,-443);
        g.fillOval(62,111,664,664);g.setTransform(transform);
        if(car!=null)g.drawImage(car,6,148,776,388,null);
        text(tr("rotate"),42,543,18,DIM,false);
        text("360°",684,543,20,WHITE,true);
        g.setClip(null);
        text(tr("tune.52"),42,607,20,WHITE,true);
        text("KM/H",688,607,15,DIM,true);
        box(427,597,23,3,0x8393a6);text(tr("tune.53"),461,605,16,DIM,false);
        box(547,597,23,3,ACID);text(tr("tune.54"),581,605,16,ACID,false);
        for(int i=0;i<=4;i++){
            int x=44+171*i;box(x,624,1,96,LINE);text(""+(i*100),x,743,15,DIM,false);
        }
        for(int y=624;y<=720;y+=24)box(44,y,685,1,LINE);
        plot(s.installed,0x8393a6);plot(s.draft,ACID);
        text(s.target==null?tr("tune.55"):tr("tune.56"),42,785,18,DIM,false);
    }

    /** 提供两行机械微调，终传从标准上下各 10%，锁止范围随差速器改变。 */
    private void fine(TuningScreen s,int axis,int y){
        var t=s.draft;
        text(axis==0?tr("tune.57"):tr("tune.58"),824,y+26,19,WHITE,false);
        text(axis==0?String.format(Locale.ROOT,"%.2f",3.70*t.ratio()):t.lock()+"%",952,y+26,22,ACID,true);
        button(1057,y,44,36,"−",false,()->s.draft=s.draft.adjust(axis,-1));
        for(int i=-4;i<=4;i++)box(1124+(i+4)*24,y+(i==0?6:11),15,i==0?24:14,i==t.trim(axis)?ACID:0x485869);
        button(1360,y,44,36,"+",false,()->s.draft=s.draft.adjust(axis,1));
    }

    /** 合成所有控件并更新点击表，右侧六项指标实时与打开界面时已装的配置比较。 */
    void draw(BufferedImage image,TuningScreen s,BufferedImage car,int x,int y){
        mx=x;my=y;hits.clear();g=image.createGraphics();DeckArt.smooth(g);
        box(0,0,1440,810,INK);box(790,76,650,734,PANEL);
        for(int i=0;i<3;i++){
            int a=42+i*14;
            g.setColor(new Color(ACID));g.fillPolygon(new int[]{a,a+10,a+23,a+13},new int[]{54,54,22,22},4);
        }
        text(tr("tuner"),113,50,29,WHITE,true);text(s.draft.spec().title(),310,47,19,DIM,true);
        var a=s.installed;var b=s.draft;
        text(tr("tune.60"),823,46,18,DIM,false);
        for(int i=0;i<4;i++){
            int k=i;button(922+108*i,15,99,45,tr(NAMES[i]),b.bits()==SETS[i].bits(),()->s.draft=SETS[k].forCar(b.spec()));
        }
        boolean over=hit(1360,12,64,52,s::onClose);
        text("×",1380,50,33,over?ACID:WHITE,true);
        bay(s,car);
        text(tr("tune.61"),824,120,19,WHITE,true);text(tr("tune.54"),968,118,17,DIM,false);text(tr("tune.62"),1323,118,17,DIM,false);
        metric(160,tr("tune.63"),"PS",b.power(),a.power(),800,false,0);
        metric(195,tr("tune.64"),"kg",b.mass(),a.mass(),1750,true,0);
        metric(230,tr("tune.65"),"km/h",b.top(),a.top(),400,false,0);
        metric(265,tr("tune.66"),"s",b.sprint(),a.sprint(),6,true,2);
        metric(300,tr("tune.67"),"m",b.stopping(),a.stopping(),50,true,1);
        metric(335,tr("tune.68"),"x",b.grip(2),a.grip(2),2,false,2);
        box(824,356,580,1,LINE);
        for(int i=0;i<8;i++){
            int k=i,px=824+i%4*147,py=376+i/4*50;
            button(px,py,139,42,tr(GROUP[i]),s.category==i,()->s.category=k);
            if(a.part(i)!=b.part(i))box(px+124,py+7,7,7,s.category==i?INK:ACID);
        }
        for(int i=0;i<4;i++){
            int k=i;
            button(824+i*147,490,139,54,tr(PARTS[s.category][i]),b.part(s.category)==i,()->s.draft=s.draft.with(s.category,k));
        }
        text(tr(NOTES[s.category]),824,578,18,DIM,false);
        fine(s,0,603);fine(s,1,654);
        box(824,710,580,1,LINE);
        button(824,731,182,55,tr("tune.69"),false,()->s.draft=s.installed);
        boolean enabled=s.target!=null&&!b.equals(a);
        button(1020,731,384,55,s.target==null?tr("tune.70"):enabled?tr("tune.71"):tr("tune.53"),enabled,s::apply);
        g.dispose();
    }
}
