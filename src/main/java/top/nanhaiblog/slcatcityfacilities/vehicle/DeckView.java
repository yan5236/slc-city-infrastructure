package top.nanhaiblog.slcatcityfacilities.vehicle;

import static top.nanhaiblog.slcatcityfacilities.vehicle.VehicleText.tr;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.List;
import java.util.ArrayList;
import static top.nanhaiblog.slcatcityfacilities.vehicle.DeckArt.*;

/** 中控与座舱共享的界面布局。绘制时登记点击区，缩放后仍使用同一组坐标。 */
final class DeckView {
    static final int W=1280,H=600;
    private static final Font LATIN=new Font("SansSerif",Font.PLAIN,22),CJK=font();
    private static final int BG=0x0c131e,LINE=0x273342,DIM=0x8496aa;
    private static final int[] COLORS={0x216a9a,0xd84d69,0x267e76};
    private final List<Hit> hits=new ArrayList<>();
    private final TouringDeck touring=new TouringDeck();
    private Graphics2D g;
    private Car car;
    private Cabin.State s;
    private int mx,my,pos;
    private long now;
    private record Hit(Rectangle area,Runnable action){}

    /** 复用项目内已授权的中文字体，在资源无法加载时回退至系统逻辑字体。 */
    static Font font(){
        try(var stream=DeckView.class.getResourceAsStream("/assets/slcatcityfacilities/font/road_sans_sc_regular.ttf")){
            return Font.createFont(Font.TRUETYPE_FONT,stream);
        }catch(IOException|FontFormatException|NullPointerException e){return LATIN;}
    }

    /** 从最上层开始命中，窄屏下不会点穿正在展开的应用层。 */
    boolean click(int x,int y){
        for(int i=hits.size()-1;i>=0;i--){
            var h=hits.get(i);
            if(h.area.contains(x,y)){h.action.run();return true;}
        }
        return false;
    }

    /** 注册按键范围，同时返回是否应绘制悬停效果。 */
    private boolean hit(int x,int y,int w,int h,Runnable action){
        var area=new Rectangle(x,y,w,h);hits.add(new Hit(area,action));return area.contains(mx,my);
    }

    /** 按像素绘制圆角块，圆角使用半径。 */
    private void box(int x,int y,int w,int h,int radius,int color){
        g.setColor(new Color(color));g.fillRoundRect(x,y,w,h,radius*2,radius*2);
    }

    /** 依据中英文选择字体，将过长的曲名和歌词按实际宽度省略，锚点是文字基线。 */
    private void text(String str,int x,int y,int size,int color,boolean bold,int max,boolean centered){
        Font base=str.chars().allMatch(c->c<128)?LATIN:CJK;
        g.setFont(base.deriveFont(bold?Font.BOLD:Font.PLAIN,(float)size));
        var fm=g.getFontMetrics();
        if(fm.stringWidth(str)>max){
            int n=str.length();
            while(n>0&&fm.stringWidth(str.substring(0,n)+"…")>max)n=str.offsetByCodePoints(n,-1);
            str=str.substring(0,n)+"…";
        }
        g.setColor(new Color(color));DeckArt.label(g,str,x-(centered?fm.stringWidth(str)/2:0),y);
    }

    /** 绘制左对齐的短状态与说明。 */
    private void label(String str,int x,int y,int size,int color){text(str,x,y,size,color,false,W-x,false);}

    /** 显示整秒进度，分钟可超过一小时。 */
    private static String time(int block){return "%d:%02d".formatted(block/600,block/10%60);}

    /** 在共享页面之间切换，等待服务器确认后才改变当页交互。 */
    private void page(int target){DeckClient.command(Cabin.PAGE,target);}

    /** 发出暂停或继续请求，初次使用没有选歌时进入曲库。 */
    private void play(){if(s.blocks()==0)page(Cabin.LIBRARY);else DeckClient.command(Cabin.PAUSE,0);}

    /** 按共享页面合成画面和点击区。两车共享顶栏状态、媒体页和底栏播放器，车控页按座舱选择。 */
    void paint(BufferedImage target,Car c,int x,int y,float progress){
        car=c;s=c.cabin.state;mx=x;my=y;now=c.level().getGameTime();pos=s.position(now);hits.clear();
        g=target.createGraphics();smooth(g);
        g.setComposite(AlphaComposite.Clear);g.fillRect(0,0,W,H);g.setComposite(AlphaComposite.SrcOver);
        g.setClip(new RoundRectangle2D.Float(0,0,W,H,52,52));
        box(0,0,W,H,0,BG);
        boolean family=c.spec().cockpit().equals("touring");
        switch(s.page()){
            case Cabin.HOME,Cabin.LIGHTS -> {if(family)touring.controls(g,c,this::hit);else home();}
            case Cabin.MUSIC -> music();
            case Cabin.LIBRARY -> library();
            case Cabin.APPS -> apps(progress);
        }
        header(family);dock(family);
        if(!MusicLibrary.message.isBlank()&&net.minecraft.client.Minecraft.getInstance().screen instanceof DeckScreen){
            box(371,425,538,54,27,0x243449);
            text(MusicLibrary.message,640,460,20,WHITE,false,492,true);
        }
        g.dispose();
    }

    /** 顶栏左侧显示车型及当前页面或实车漆色，右侧的乘员数、时钟和退出热区对所有车型一致。 */
    private void header(boolean family){
        if(family){
            TouringDeck.badge(g);
            text(car.spec().title(),97,46,24,WHITE,true,235,false);
            int x=115+g.getFontMetrics().stringWidth(car.spec().title());
            box(x,25,1,24,0,0x415169);
            box(x+22,28,19,19,10,0x91a6bf);
            box(x+24,30,15,15,8,car.spec().rgb(car.paint()));
            text(car.spec().color(car.paint()),x+51,44,19,MUTED,false,240,false);
        }else{
            icon(g,LOGO,59,37,43,MINT);text(car.spec().title(),90,44,18,WHITE,true,170,false);
            label("／",243,45,19,DIM);
            label(s.page()==Cabin.APPS?tr("allApps"):s.page()==Cabin.LIGHTS?tr("app.0"):tr("app."+s.page()),283,45,20,WHITE);
        }
        icon(g,PERSON,1014,36,25,MUTED);
        label(car.occupied()+" / "+car.spec().seats().length,1035,44,20,MUTED);
        //? if >=26.1 {
        /*long time=car.level().getDefaultClockTime();
        *///?} else {
        long time=car.level().getDayTime();
        //?}
        long minutes=((time+6000)%24000)*60/1000;
        text("%02d:%02d".formatted(minutes/60,minutes%60),1119,45,23,WHITE,true,91,false);
        if(hit(1198,9,60,55,()->net.minecraft.client.Minecraft.getInstance().setScreen(null)))box(1205,14,46,46,23,LINE);
        icon(g,CLOSE,1228,37,25,MUTED);
    }

    /** 首页左边保持实车姿态和速度，右边在停车门盖与随时可用的灯窗控制间切换。 */
    private void home(){
        g.drawImage(SKY,0,0,null);
        text(car.spec().title(),42,144,53,WHITE,true,460,false);
        label(car.spec().color(car.paint()),47,181,21,WHITE);
        int gear=car.tune().gear(car.speed());
        text(""+CarPose.kmh(car.speed()),530,138,56,WHITE,true,124,true);
        label("km/h",592,136,21,MUTED);
        text(gear<0?"R":gear==0?"N":"D"+gear,700,136,34,MINT,true,70,true);
        g.setPaint(new RadialGradientPaint(0,0,1,new float[]{0,.67f,1},new Color[]{new Color(3,6,13,244),new Color(4,8,12,192),new Color(8,17,23,0)}));
        var transform=g.getTransform();g.translate(377,382);g.scale(340,76);g.fillOval(-1,-1,2,2);g.setTransform(transform);
        var image=Showroom.preview(car);
        if(image!=null)g.drawImage(image,13,99,720,360,null);
        boolean lights=s.page()==Cabin.LIGHTS;
        tab(795,tr("doors"),Cabin.HOME,!lights);
        tab(1021,tr("lights"),Cabin.LIGHTS,lights);
        if(lights){accessories();return;}
        boolean locked=car.moving();
        for(int i=0;i<4;i++){
            int index=i,x=795+i%2*226,y=137+i/2*123;
            boolean open=car.open(i);
            boolean hover=!locked&&hit(x,y,211,109,()->DeckClient.command(Cabin.PANEL,index+(open?0:car.spec().panels())));
            box(x,y,211,109,22,open?0x17443f:hover?0x2c3c50:0x1b2736);
            icon(g,LEFT+i,x+39,y+54,37,open?MINT:locked?DIM:WHITE);
            text(tr("panel."+i),x+77,y+47,23,locked?DIM:WHITE,true,126,false);
            label(locked?tr("locked"):open?tr("pushClose"):tr("pushOpen"),x+77,y+79,17,open?MINT:MUTED);
        }
        boolean any=car.open(0)||car.open(1)||car.open(2)||car.open(3);
        boolean hover=!locked&&any&&hit(795,392,437,66,()->DeckClient.command(Cabin.CLOSE_ALL,0));
        box(795,392,437,66,20,hover?WHITE:any?MINT:0x141f2c);
        if(!any)icon(g,CHECK,918,425,25,MINT);
        text(any?tr("closeAll"):tr("closedAll"),any?1014:1036,433,21,any?BG:MUTED,true,340,true);
    }

    /** 切换车控页签，只有服务端确认后才改变下方的点击区域。 */
    private void tab(int x,String name,int target,boolean on){
        boolean hover=hit(x,72,211,51,()->page(target));
        box(x,72,211,51,16,on?0x213e41:hover?LINE:0x151f2c);
        text(name,x+105,106,22,on?MINT:WHITE,on,196,true);
    }

    /** 两组互斥灯键与独立窗控。灯键高亮表示开关状态，箭头闪烁与车身同步，重复点转向键即可关闭。 */
    private void accessories(){
        var c=car.controls;
        lamp(795,140,tr("off"),-1,Cabin.BEAM,0,MINT);
        lamp(943,140,tr("low"),DIPPED,Cabin.BEAM,1,MINT);
        lamp(1091,140,tr("high"),MAIN,Cabin.BEAM,2,0x74baff);
        lamp(795,211,tr("left"),ARROW_L,Cabin.SIGNAL,1,0xffb656);
        lamp(943,211,tr("hazard"),WARNING,Cabin.SIGNAL,3,0xff786f);
        lamp(1091,211,tr("right"),ARROW_R,Cabin.SIGNAL,2,0xffb656);
        for(int side=0;side<2;side++){
            int y=291+side*95;
            icon(g,WINDOW,811,y+13,26,MUTED);
            label(side==0?tr("leftWindow"):tr("rightWindow"),838,y+21,20,WHITE);
            text(tr("opening",Math.round(c.opening(side)*100)),1166,y+21,18,MUTED,false,160,true);
            for(int i=0;i<=4;i++){
                int x=795+i*89,value=side*5+i;
                boolean active=c.target(side)==i,hover=hit(x,y+34,81,48,()->DeckClient.command(Cabin.WINDOW,value));
                box(x,y+34,81,48,14,active?MINT:hover?0x354659:0x1b2736);
                text(i==0?tr("shut"):i==4?tr("open"):i*25+"%",x+40,y+65,19,active?BG:WHITE,active,78,true);
            }
        }
    }

    /** 单个灯键按类型选择目标，关灯仅关闭主灯，双闪和制动独立运行。 */
    private void lamp(int x,int y,String name,int symbol,int action,int value,int accent){
        var c=car.controls;
        boolean signal=action==Cabin.SIGNAL;
        boolean on=(signal?c.signal():c.beam())==value;
        boolean hover=hit(x,y,141,60,()->DeckClient.command(action,signal&&on?0:value));
        box(x,y,141,60,17,on?0x304152:hover?0x29394c:0x192534);
        if(symbol>=0)icon(g,symbol,x+36,y+30,30,on&&(!signal||c.flash()!=0)?accent:DIM);
        text(name,x+(symbol<0?70:91),y+38,21,on?accent:WHITE,on,88,true);
    }

    /** 用曲名对应的独立风景封面和高亮歌词展示当前播放内容，右侧始终保留拖动进度。 */
    private void music(){
        g.setPaint(new GradientPaint(0,0,new Color(0x233953),620,458,new Color(BG)));
        g.fillRect(0,0,W,500);
        int cx=812;
        var clip=g.getClip();g.clip(new RoundRectangle2D.Float(50,94,301,301,38,38));
        g.drawImage(album(s.title()),50,94,301,301,null);g.setClip(clip);
        String[] split=s.title().split(" - ",2);
        text(s.blocks()>0?split[split.length-1]:tr("idle"),50,438,28,WHITE,true,330,false);
        text(s.blocks()>0&&split.length==2?split[0]:tr("local"),51,473,20,MUTED,false,330,false);
        boolean add=hit(1042,82,176,51,()->{page(Cabin.LIBRARY);MusicLibrary.open();});
        box(1042,82,176,51,26,add?0x3d5464:0x213042);
        icon(g,ADD,1076,108,23,MINT);label(tr("add"),1097,116,20,WHITE);
        if(s.playing()&&now>=s.at())equalizer(441,107);
        else icon(g,NOTE,441,107,24,MINT);
        label(s.blocks()==0?tr("app.1"):s.playing()?(now<s.at()?tr("buffer"):tr("playing")):tr("paused"),467,115,20,MINT);
        if(s.blocks()==0){
            text(tr("choose"),cx,227,34,WHITE,true,680,true);
            text(tr("listen"),cx,276,21,MUTED,false,700,true);
        }else if(!DeckClient.lyrics.isEmpty()){
            var lines=DeckClient.lyrics;
            var entry=lines.floorEntry(pos*100);
            var prev=entry==null?null:lines.lowerEntry(entry.getKey());
            var next=entry==null?lines.firstEntry():lines.higherEntry(entry.getKey());
            if(prev!=null)text(prev.getValue(),cx,185,22,DIM,false,735,true);
            text(entry==null?"·   ·   ·":entry.getValue(),cx,246,33,WHITE,true,757,true);
            if(next!=null)text(next.getValue(),cx,297,22,MUTED,false,735,true);
        }else{
            text(split[split.length-1],cx,220,36,WHITE,true,730,true);
            text(tr("noLyrics"),cx,273,20,DIM,false,730,true);
        }
        int preview=net.minecraft.client.Minecraft.getInstance().screen instanceof DeckScreen deck?deck.preview():-1;
        int display=preview<0?pos:preview;
        float ratio=s.blocks()==0?0:display/(float)s.blocks();
        box(424,345,778,6,3,0x364457);box(424,345,(int)(778*ratio),6,3,MINT);
        box(416+Math.round(778*ratio),340,16,16,8,WHITE);
        label(time(display),424,383,18,preview>=0?MINT:MUTED);label(time(s.blocks()),1142,383,18,MUTED);
        control(LIST,462,433,()->page(Cabin.LIBRARY));control(PREV,682,433,()->DeckClient.skip(-1));
        control(NEXT,942,433,()->DeckClient.skip(1));
        boolean hover=hit(cx-44,389,88,88,this::play);
        box(cx-40,393,80,80,40,hover?MINT:WHITE);icon(g,s.playing()?PAUSE:PLAY,cx,433,36,BG);
        icon(g,VOL,1053,434,27,MUTED);box(1083,431,116,6,3,LINE);
        box(1083,431,(int)(116*DeckClient.volume),6,3,MINT);
        box(1076+(int)(116*DeckClient.volume),427,14,14,7,WHITE);
    }

    /** 用最近五段实际 PCM 振幅画出播放指示，暂停、静音与断流时不模拟跳动。 */
    private void equalizer(int x,int y){
        int levels=DeckClient.levels();
        for(int i=0;i<5;i++){
            int h=4+((levels>>>(i*5))&31);
            box(x-14+i*6,y-h/2,4,h,2,MINT);
        }
    }

    /** 小圆形播放控件，使用和底栏相同的轮廓图标。 */
    private void control(int icon,int x,int y,Runnable action){
        boolean hover=hit(x-30,y-30,60,60,action);
        if(hover)box(x-29,y-29,58,58,29,LINE);
        icon(g,icon,x,y,31,hover?MINT:WHITE);
    }

    /** 本机目录与共享播放分离；滚轮和右侧按钮都可翻页，无歌曲也可以直接打开文件夹。 */
    private void library(){
        text(tr("library"),48,145,36,WHITE,true,300,false);
        label(tr("trackCount",MusicLibrary.songs.size()),50,189,23,MINT);
        label("MP3   ·   WAV   ·   OGG",50,238,19,MUTED);
        label(tr("pair"),50,276,19,MUTED);
        boolean hover=hit(48,317,230,64,MusicLibrary::open);
        box(48,317,230,64,32,hover?WHITE:MINT);
        icon(g,ADD,99,349,28,BG);text(tr("add"),128,358,22,BG,true,135,false);
        label(tr("share"),50,428,19,DIM);
        label(tr("shared"),50,458,19,DIM);
        if(MusicLibrary.songs.isEmpty()){
            icon(g,NOTE,814,215,64,MINT);
            text(tr("empty"),814,292,30,WHITE,true,710,true);
            text(tr("addHelp"),814,342,21,MUTED,false,736,true);
        }
        for(int row=0;row<6&&row+MusicLibrary.first<MusicLibrary.songs.size();row++){
            int i=row+MusicLibrary.first,y=86+row*66;
            var song=MusicLibrary.songs.get(i);
            boolean focus=hit(386,y,786,62,()->MusicLibrary.play(song));
            boolean on=s.title().equals(song.artist()+" - "+song.title());
            box(386,y,786,62,15,focus?0x29394c:on?0x123632:0x16212f);
            if(on||focus)icon(g,PLAY,423,y+31,24,MINT);
            else text(""+(i+1),423,y+38,18,DIM,false,60,true);
            text(song.title(),466,y+39,22,on?MINT:WHITE,true,375,false);
            text(song.artist(),866,y+38,19,MUTED,false,200,false);
            label(song.type(),1093,y+38,17,DIM);
        }
        if(MusicLibrary.songs.size()>6){
            control(PREV,1213,240,()->MusicLibrary.scroll(-6));
            control(NEXT,1213,316,()->MusicLibrary.scroll(6));
        }
    }

    /** 应用层从右下角向中心依次展开，动画期间以绘制位置命中，各图标均有实际功能。 */
    private void apps(float progress){
        g.setPaint(new GradientPaint(0,0,new Color(0x142d46),W,450,new Color(0x191729)));g.fillRect(0,0,W,500);
        for(int i=0;i<3;i++){
            int index=i;
            double f=1-Math.pow(1-net.minecraft.util.Mth.clamp(progress*1.28-i*.14,0,1),3);
            if(f<.02)continue;
            int x=(int)(1205+(368+i*272-1205)*f),y=(int)(544-295*f),d=(int)(140*f);
            boolean hover=hit(x-d/2-18,y-d/2-17,d+36,d+95,()->page(index));
            if(hover)d+=10;
            g.setPaint(new GradientPaint(x,y-d/2,new Color(COLORS[i]).brighter(),x,y+d/2,new Color(COLORS[i]).darker()));
            g.fillRoundRect(x-d/2,y-d/2,d,d,d/2,d/2);
            icon(g,i,x,y,(int)(d*.54),WHITE);
            if(f>.85)text(tr("app."+i),x,y+121,24,hover?MINT:WHITE,true,186,true);
        }
    }

    /** 按车型安排快捷入口。优立保留独立的灯窗入口，曜隼保留应用抽屉。 */
    private void dock(boolean family){
        box(0,500,W,100,0,0x101926);box(20,500,1240,1,0,LINE);
        if(family){
            dockItem(25,183,CAR,"doors",Cabin.HOME,s.page()==Cabin.HOME);
            dockItem(214,228,DIPPED,"lights",Cabin.LIGHTS,s.page()==Cabin.LIGHTS);
            dockItem(448,130,NOTE,"app.1",Cabin.MUSIC,s.page()==Cabin.MUSIC);
            dockItem(584,144,LIST,"app.2",Cabin.LIBRARY,s.page()==Cabin.LIBRARY);
            miniPlayer(747,1100);
        }else{
            for(int i=0;i<3;i++)dockItem(31+i*144,132,i,"app."+i,i,s.page()==i||i==0&&s.page()==Cabin.LIGHTS);
            miniPlayer(486,947);
            box(1146,523,1,53,0,LINE);
            boolean hover=hit(1163,511,91,79,()->page(s.page()==Cabin.APPS?Cabin.HOME:Cabin.APPS));
            icon(g,s.page()==Cabin.APPS?CLOSE:GRID,1209,550,35,hover||s.page()==Cabin.APPS?MINT:WHITE);
        }
    }

    /** 用同一个矩形登记触控与绘制选中态，中文和英文按图标与标签的合计宽度居中。 */
    private void dockItem(int x,int w,int symbol,String name,int target,boolean active){
        boolean hover=hit(x,517,w,66,()->page(target));
        if(active||hover)box(x,517,w,66,21,active?0x1c3a40:LINE);
        String title=tr(name);
        int size=w>160?20:18;
        Font face=title.chars().allMatch(c->c<128)?LATIN:CJK;
        int width=g.getFontMetrics(face.deriveFont(active?Font.BOLD:Font.PLAIN,(float)size)).stringWidth(title);
        int left=x+Math.max(11,(w-width-41)/2);
        icon(g,symbol,left+15,550,30,active?MINT:MUTED);
        text(title,left+41,557,size,active?MINT:WHITE,active,w-52,false);
    }

    /** 播放器在两款车的常驻栏内共用封面、曲名与上一首、播放和下一首。分隔线和第一枚按钮确定文字可用宽度。 */
    private void miniPlayer(int divider,int previous){
        box(divider,523,1,53,0,LINE);
        int x=divider+25,tx=x+69,limit=previous-tx-42;
        boolean focus=hit(x-8,514,previous-x-23,72,()->page(Cabin.MUSIC));
        var clip=g.getClip();g.clip(new RoundRectangle2D.Float(x,523,54,54,17,17));
        g.drawImage(album(s.title()),x,523,54,54,null);g.setClip(clip);
        String[] split=s.title().split(" - ",2);
        text(s.blocks()==0?tr("pick"):split[split.length-1],tx,545,20,focus?MINT:WHITE,true,limit,false);
        text(s.blocks()==0?tr("localLibrary"):split[0],tx,572,17,MUTED,false,limit,false);
        control(PREV,previous,550,()->DeckClient.skip(-1));
        control(s.playing()?PAUSE:PLAY,previous+70,550,this::play);
        control(NEXT,previous+140,550,()->DeckClient.skip(1));
    }
}
