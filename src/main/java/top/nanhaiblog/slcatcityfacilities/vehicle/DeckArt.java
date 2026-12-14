package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.Random;

/** 车机专属的矢量图标、日出背景与曲目封面。所有坐标使用同一套高分辨率画布。 */
final class DeckArt {
    static final int WHITE=0xf7fbff,MUTED=0xaab8c9,MINT=0x84f5d4;
    static final int CAR=0,NOTE=1,LIST=2,GRID=3,PLAY=4,PAUSE=5,PREV=6,NEXT=7,VOL=8,ADD=9,
        CLOSE=10,LEFT=11,RIGHT=12,HOOD=13,BOOT=14,PERSON=15,CHECK=16,LOGO=17,
        ARROW_L=18,ARROW_R=19,WARNING=20,DIPPED=21,MAIN=22,WINDOW=23;
    private static BufferedImage cover;
    private static String coverKey;
    static final BufferedImage SKY=landscape(780,500,0,false);

    /** 开启几何、文字及缩放抗锯齿，避免在缩小到实体横屏时产生硬边。 */
    static void smooth(Graphics2D g){
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    }

    /** 根据曲名稳定生成不同色相、山势与星空，不读取网络封面或玩家其他文件。 */
    static BufferedImage album(String key){
        if(!key.equals(coverKey)){cover=landscape(520,520,key.hashCode(),true);coverKey=key;}
        return cover;
    }

    /** 绘制远近山脊、晨雾、太阳和渐隐水面；首页向右融入车控区，封面使用独立方形构图。 */
    private static BufferedImage landscape(int w,int h,int seed,boolean album){
        var img=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        var g=img.createGraphics();smooth(g);
        Random r=new Random(seed);
        float hue=album?.48f+r.nextFloat()*.31f:.56f;
        Color sky=Color.getHSBColor(hue,.6f,.22f),mist=Color.getHSBColor(hue,.39f,.65f);
        int hx=album?298:460,hy=album?239:255;
        g.setPaint(new LinearGradientPaint(0,0,0,h,new float[]{0,.27f,.52f,.55f,1},new Color[]{
            new Color(0x0d1624),sky,mist,new Color(0x344957),new Color(0x0b111c)}));
        g.fillRect(0,0,w,h);
        g.setPaint(new RadialGradientPaint(hx,hy,album?256:320,new float[]{0,.33f,1},
            new Color[]{new Color(255,211,155,245),new Color(255,157,113,album?175:104),new Color(239,149,118,0)}));
        g.fillRect(0,0,w,h);
        if(album){
            g.setColor(new Color(255,255,255,140));
            for(int i=0;i<170;i++)g.fillOval(r.nextInt(w),r.nextInt(215),r.nextInt(2)+1,2);
            g.setPaint(new GradientPaint(0,100,new Color(0xfff4c6),0,263,new Color(0xff875c)));
            g.fillOval(hx-100,hy-130,200,200);
            g.setColor(new Color(255,244,211,100));
            g.drawOval(hx-121,hy-151,242,242);
        }
        for(int k=0;k<5;k++){
            var path=new Path2D.Float();path.moveTo(0,305);
            double phase=r.nextDouble()*6,n=0;
            for(int i=0;i<=w;i+=2){
                n=n*.91+r.nextGaussian()*1.6;
                double ridge=16*Math.sin(i*.016+phase)+11*Math.cos(i*.03+phase)+4*Math.cos(i*.07)+n;
                path.lineTo(i,(album?177:202)+k*17+ridge+(album?32:23)*Math.sin(i*.009+phase));
            }
            path.lineTo(w,340);path.lineTo(0,340);path.closePath();
            g.setColor(new Color(11,23,41,61+33*k));g.fill(path);
        }
        g.setPaint(new GradientPaint(0,287,new Color(0x59717f),0,h,new Color(0x0c121e)));
        g.fillRect(0,287,w,h-287);
        if(album){
            for(int i=0;i<1800;i++){
                int y=r.nextInt(h-287),x=(int)(hx+r.nextGaussian()*(22+y*.5));
                g.setColor(new Color(255,205,152,r.nextInt(150)*(h-287-y)/(h-287)));
                g.fillRoundRect(x,y+287,r.nextInt(27)+1,2,2,2);
            }
            g.setColor(new Color(0xb5101624,true));
            g.fillPolygon(new int[]{0,138,243,327,370,520,520,0},new int[]{329,413,420,465,455,350,520,520},8);
            g.setColor(new Color(0x09121e));
            g.fillPolygon(new int[]{0,84,275,432,520,520,0},new int[]{394,428,507,440,420,520,520},7);
        }else{
            g.setPaint(new GradientPaint(0,300,new Color(13,22,34,8),0,490,new Color(0x0c131e)));
            g.fillRect(0,288,w,212);
            g.setPaint(new GradientPaint(575,0,new Color(12,19,30,0),780,0,new Color(0x0c131e)));
            g.fillRect(575,0,205,h);
        }
        g.dispose();return img;
    }

    /** 通过圆边折线统一描边风格，坐标成对输入，调用者决定描边宽度和颜色。 */
    private static void line(Graphics2D g,int... xy){
        var p=new Path2D.Float();p.moveTo(xy[0],xy[1]);
        for(int i=2;i<xy.length;i+=2)p.lineTo(xy[i],xy[i+1]);
        g.draw(p);
    }

    /** 在 32 单位画布绘制可缩放图标，俯视车门和转向箭头按驾驶员的左右方向标示。 */
    static void icon(Graphics2D parent,int id,int x,int y,int size,int color){
        var g=(Graphics2D)parent.create();g.translate(x-size*.5,y-size*.5);g.scale(size/32.,size/32.);
        g.setColor(new Color(color));g.setStroke(new BasicStroke(2.3f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        switch(id){
            case CAR -> {
                line(g,3,17,6,14,9,7,23,7,26,14,29,17,29,24,3,24,3,17);
                line(g,6,14,26,14);line(g,7,19,10,19);line(g,22,19,25,19);
                g.fillRoundRect(4,24,5,4,2,2);g.fillRoundRect(23,24,5,4,2,2);
            }
            case NOTE -> {
                line(g,11,24,11,8,26,4,26,21);line(g,11,12,26,8);
                g.fillOval(3,21,9,7);g.fillOval(18,18,9,7);
            }
            case LIST -> {for(int i=0;i<3;i++){g.fillOval(3,6+i*9,4,4);line(g,12,8+i*9,28,8+i*9);}}
            case GRID -> {for(int i=0;i<4;i++)g.fillRoundRect(4+i%2*14,4+i/2*14,10,10,4,4);}
            case PLAY -> g.fillPolygon(new int[]{8,27,8},new int[]{4,16,28},3);
            case PAUSE -> {g.fillRoundRect(6,4,7,24,4,4);g.fillRoundRect(19,4,7,24,4,4);}
            case PREV,NEXT -> {
                if(id==PREV){g.translate(32,0);g.scale(-1,1);}
                g.fillPolygon(new int[]{5,23,5},new int[]{5,16,27},3);g.fillRoundRect(23,5,4,22,3,3);
            }
            case VOL -> {line(g,3,12,9,12,16,6,16,26,9,20,3,20,3,12);g.drawArc(10,9,13,14,-55,110);g.drawArc(8,5,21,22,-48,96);}
            case ADD -> {line(g,5,16,27,16);line(g,16,5,16,27);}
            case CLOSE -> {line(g,7,7,25,25);line(g,25,7,7,25);}
            case LEFT,RIGHT,HOOD,BOOT -> {
                g.drawRoundRect(9,3,14,26,8,8);line(g,10,11,22,11);line(g,10,21,22,21);
                if(id==LEFT)line(g,9,11,2,18);if(id==RIGHT)line(g,23,11,30,18);
                if(id==BOOT||id==HOOD)g.fillRoundRect(11,id==HOOD?5:23,10,4,3,3);
            }
            case PERSON -> {g.drawOval(11,4,10,10);g.drawArc(6,18,20,18,0,180);}
            case CHECK -> line(g,5,16,13,24,27,8);
            case ARROW_L,ARROW_R -> {
                if(id==ARROW_R){g.translate(32,0);g.scale(-1,1);}
                line(g,3,16,15,5,15,12,29,12,29,20,15,20,15,27,3,16);
            }
            case WARNING -> {line(g,16,3,30,27,2,27,16,3);line(g,16,12,16,18);g.fillOval(15,21,3,3);}
            case DIPPED,MAIN -> {
                line(g,16,6,16,26);g.drawArc(3,6,26,20,-90,180);
                for(int i=7;i<26;i+=6)line(g,3,i+(id==DIPPED?4:0),11,i);
            }
            case WINDOW -> {line(g,3,23,3,18,11,8,28,8,28,23,3,23);line(g,3,27,28,27);}
            case LOGO -> {
                g.fillPolygon(new int[]{0,13,17,9},new int[]{6,12,18,16},4);
                g.fillPolygon(new int[]{12,32,21,15,12,16,19},new int[]{26,5,10,18,19,19,14},7);
            }
        }
        g.dispose();
    }

    /** 画布文本使用 AWT 的基线坐标，与游戏版本的 GUI 文字接口分离。 */
    static void label(java.awt.Graphics2D g,String value,int x,int y){
        g.drawChars(value.toCharArray(),0,value.length(),x,y);
    }
}
