package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import static org.lwjgl.glfw.GLFW.*;

/** 车内快捷键、仪表指示和继电器共用同步灯光相位，离车后不残留输入或提示音。 */
final class Dashboard {
    static final KeyMapping LEFT=key("left",GLFW_KEY_Z),RIGHT=key("right",GLFW_KEY_X),HAZARD=key("hazard",GLFW_KEY_V),
        LIGHT=key("light",GLFW_KEY_K),DRIVER=key("window_left",GLFW_KEY_U),PASSENGER=key("window_right",GLFW_KEY_I);
    private static int previous;

    /** 为每个功能创建可独立改绑的原版游戏操作键。 */
    private static KeyMapping key(String name,int code){
        return new KeyMapping("key.slcatcityfacilities.s7_"+name,code,KeyMapping.Category.GAMEPLAY);
    }

    /** 与车机键同一时机注册六个灯窗键，避免拦截聊天和菜单输入。 */
    static void register(RegisterKeyMappingsEvent event){
        event.register(LEFT);event.register(RIGHT);event.register(HAZARD);
        event.register(LIGHT);event.register(DRIVER);event.register(PASSENGER);
    }

    /** 只在正常驾驶画面传递单次按下。坐在车外、正在打字或切换世界时清空多余点击。 */
    private static boolean pressed(KeyMapping key,boolean active){
        boolean clicked=false;
        while(key.consumeClick())clicked=true;
        return active&&clicked;
    }

    /** 转向键重复按下表示取消，主灯循环换挡，窗键全开或全关；中控和快捷键走同一个校验通道。 */
    static void tick(Minecraft mc,Car car){
        boolean enabled=car!=null&&mc.screen==null;
        int turn=pressed(LEFT,enabled)?1:0;
        if(pressed(RIGHT,enabled))turn=2;
        if(pressed(HAZARD,enabled))turn=3;
        if(turn!=0)DeckClient.command(Cabin.SIGNAL,car.controls.signal()==turn?0:turn);
        if(pressed(LIGHT,enabled))DeckClient.command(Cabin.BEAM,(car.controls.beam()+1)%3);
        if(pressed(DRIVER,enabled))DeckClient.command(Cabin.WINDOW,car.controls.target(0)==0?4:0);
        if(pressed(PASSENGER,enabled))DeckClient.command(Cabin.WINDOW,car.controls.target(1)==0?9:5);
        int current=car==null?0:car.controls.flash();
        if(car!=null&&current!=previous&&car.controls.signal()!=0)
            mc.getSoundManager().play(SimpleSoundInstance.forUI(CarAudio.sound("relay"),current==0?.78f:1f,.26f));
        previous=current;
    }

    /** 在原仪表的空白区绘制两侧箭头和近远光标志；远光用蓝色直线，近光用绿色斜线。 */
    static void draw(GuiGraphics g,Car c,int x,int y){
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

    /** 绘制以驾驶员为参照的实心箭头，使用像素填充避免游戏字体缺失符号。 */
    private static void arrow(GuiGraphics g,int x,int y,int side){
        int green=0xff70ff91;
        g.fill(x-5,y-1,x+6,y+2,green);
        for(int i=0;i<6;i++){
            int xx=x+side*(i+2);
            g.fill(xx,y-5+i,xx+1,y+6-i,green);
        }
    }
}
