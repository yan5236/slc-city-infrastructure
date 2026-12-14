package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.Random;

/** 优立中控的滨水展台。静态远景、桥梁与路面只栅格化一次，前景车辆始终来自实车网格。 */
final class TouringScene {
    private static final BufferedImage BACKDROP=skyline();

    /** 固定视角的暮色天际线，底部反射和右侧渐隐直接融入控制区，避免每次刷新都重绘细线。 */
    private static BufferedImage skyline(){
        var image=new BufferedImage(756,500,BufferedImage.TYPE_INT_ARGB);
        var g=image.createGraphics();
        DeckArt.smooth(g);
        var random=new Random(12);
        g.setPaint(new LinearGradientPaint(0,0,0,304,new float[]{0,.24f,.53f,.79f,1},
            new Color[]{new Color(0x0c131e),new Color(0x15263e),new Color(0x3b6384),new Color(0xbc9798),new Color(0xffc693)}));
        g.fillRect(0,0,756,305);
        g.setPaint(new RadialGradientPaint(494,253,284,new float[]{0,.52f,1},
            new Color[]{new Color(255,228,171,221),new Color(255,180,145,75),new Color(246,172,167,0)}));
        g.fillRect(170,0,586,305);
        for(int i=0;i<65;i++){
            int x=random.nextInt(748),y=74+random.nextInt(116);
            g.setColor(new Color(232,248,255,random.nextInt(100)));
            g.fillOval(x,y,2,2);
        }
        for(int layer=0;layer<2;layer++){
            for(int x=-5;x<754;){
                int width=7+random.nextInt(18);
                double height=.42+.66*Math.pow(Math.sin(x*.008+layer*.34),2);
                int top=289-(int)(height*(24+random.nextInt(layer==0?84:49)));
                g.setColor(new Color(layer==0?0x54425a73:0xbd233c56,true));
                g.fillRect(x,top,width,304-top);
                g.fillRect(x+width/4,top-4,width/2,5);
                if(random.nextBoolean())g.drawLine(x+width/2,top-13,x+width/2,top);
                g.setColor(new Color(255,221,177,layer==0?54:134));
                for(int i=x+3;i<x+width-1;i+=5)for(int y=top+4;y<284;y+=6)
                    if(random.nextInt(5)==0)g.fillRect(i,y,2,2);
                x+=width+random.nextInt(5);
            }
        }
        bridge(g);
        g.setPaint(new GradientPaint(0,294,new Color(0x91a6b7),0,342,new Color(0x213b57)));
        g.fillRect(0,294,756,48);
        for(int i=0;i<690;i++){
            g.setColor(new Color(i%3==0?0x40ffdaab:0x30263a5d,true));
            g.fillRect(random.nextInt(740),295+random.nextInt(46),random.nextInt(27)+2,1);
        }
        g.setPaint(new GradientPaint(0,339,new Color(0x527087),0,500,new Color(0x0d1724)));
        g.fillRect(0,339,756,161);
        g.setColor(new Color(0x87c2deec,true));
        g.drawLine(0,339,756,339);
        g.setColor(new Color(0x26435f79,true));
        for(int x=-560;x<1300;x+=145)g.drawLine(241+x/3,339,x,500);
        g.setColor(new Color(0x64a6cfe6,true));
        g.drawOval(-36,345,794,137);
        g.setColor(new Color(0x3297bace,true));
        g.drawOval(-53,343,828,144);
        g.setPaint(new GradientPaint(0,400,new Color(0x000c131e,true),0,500,new Color(0x0c131e)));
        g.fillRect(0,400,756,100);
        g.setPaint(new GradientPaint(555,0,new Color(0x000c131e,true),755,0,new Color(0x0c131e)));
        g.fillRect(555,0,201,500);
        g.dispose();
        return image;
    }

    /** 从两座斜拉桥塔向桥面画拉索，以重复的点光勾出过江道路的走向。 */
    private static void bridge(Graphics2D g){
        for(int x:new int[]{361,567}){
            int top=x==361?142:117;
            g.setStroke(new BasicStroke(1));
            for(int side:new int[]{-1,1}){
                for(int i=0;i<11;i++){
                    g.setColor(new Color(0x853c526b,true));
                    g.drawLine(x,top+14+i*6,x+side*(100-i*8),259);
                }
            }
            g.setColor(new Color(0x354d65));
            g.fillPolygon(new int[]{x-6,x-2,x+2,x+6},new int[]{294,top,top,294},4);
            g.setColor(new Color(0xffd297));g.fillOval(x-2,top-3,4,4);
            g.drawLine(x+2,top+4,x+4,258);
        }
        g.setColor(new Color(0x1f374d));g.fillRect(0,258,756,5);
        g.setColor(new Color(0xffddab));
        for(int x=0;x<750;x+=13)g.fillRect(x,257,3,2);
    }

    /** 用与车头朝向一致的软阴影承接车辆。放大图保留开门和开盖的外伸余量，顶部留给速度和挡位。 */
    static void draw(Graphics2D g,Car car){
        g.drawImage(BACKDROP,0,0,null);
        var shadow=(Graphics2D)g.create();
        shadow.translate(355,392);shadow.rotate(-.10);shadow.scale(330,65);
        shadow.setPaint(new RadialGradientPaint(0,0,1,new float[]{0,.58f,1},
            new Color[]{new Color(0xec040a13,true),new Color(0xbc040912,true),new Color(0x00040912,true)}));
        shadow.fillOval(-1,-1,2,2);shadow.dispose();
        var image=Showroom.orbit(car,car.tune().part(Tune.AERO),55,14);
        if(image!=null)g.drawImage(image,-2,123,720,360,null);
    }
}
