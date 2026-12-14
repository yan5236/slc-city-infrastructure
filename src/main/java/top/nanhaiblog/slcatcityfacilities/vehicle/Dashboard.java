package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import static org.lwjgl.glfw.GLFW.*;

/** 处理车内快捷键，按同步灯光相位播放继电器声音，离车后不残留输入或提示音。 */
final class Dashboard {
    static final KeyMapping SEATS=key("seats",GLFW_KEY_B),LEFT=key("left",GLFW_KEY_Z),RIGHT=key("right",GLFW_KEY_X),HAZARD=key("hazard",GLFW_KEY_V),
        LIGHT=key("light",GLFW_KEY_K),DRIVER=key("window_left",GLFW_KEY_U),PASSENGER=key("window_right",GLFW_KEY_I);
    private static int previous,lastSignal;
    private static Car lastCar;

    /** 为每个功能创建可独立改绑的原版游戏操作键。 */
    private static KeyMapping key(String name,int code){
        return mapping("s7_"+name,code);
    }

    /** 旧控制菜单使用分类翻译键，新菜单使用对应的原生分类对象。 */
    static KeyMapping mapping(String name,int code){
        //? if >=1.21.11 {
        return new KeyMapping("key.slcatcityfacilities."+name,code,KeyMapping.Category.GAMEPLAY);
        //?} else {
        /*return new KeyMapping("key.slcatcityfacilities."+name,code,"key.categories.gameplay");
        *///?}
    }

    /** 两个加载器按同一次序注册全部九个改键项。 */
    static void register(java.util.function.Consumer<KeyMapping> register){
        for(var key:new KeyMapping[]{CarClient.RACE,DeckClient.KEY,SEATS,LEFT,RIGHT,HAZARD,LIGHT,DRIVER,PASSENGER})
            register.accept(key);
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
        if(pressed(SEATS,enabled)){mc.setScreen(new SeatScreen(car));enabled=false;}
        int turn=pressed(LEFT,enabled)?1:0;
        if(pressed(RIGHT,enabled))turn=2;
        if(pressed(HAZARD,enabled))turn=3;
        if(turn!=0)DeckClient.command(Cabin.SIGNAL,car.controls.signal()==turn?0:turn);
        if(pressed(LIGHT,enabled))DeckClient.command(Cabin.BEAM,(car.controls.beam()+1)%3);
        if(pressed(DRIVER,enabled))DeckClient.command(Cabin.WINDOW,car.controls.target(0)==0?4:0);
        if(pressed(PASSENGER,enabled))DeckClient.command(Cabin.WINDOW,car.controls.target(1)==0?9:5);
        sounds(mc,car);
    }

    /** 仅本车信号变化时播放拨杆或回弹，双闪不移动拨杆；明灭两拍独立于机械声，换车时不补播旧动作。 */
    private static void sounds(Minecraft mc,Car car){
        int signal=car==null?0:car.controls.signal(),flash=car==null?0:car.controls.flash();
        if(car!=null&&lastCar==car){
            boolean turn=signal==1||signal==2,wasTurn=lastSignal==1||lastSignal==2;
            if(signal!=lastSignal&&(turn||wasTurn))
                mc.getSoundManager().play(SimpleSoundInstance.forUI(CarAudio.event(turn?"indicator_stalk":"indicator_return"),1,turn?.35f:.27f));
            if(signal!=0&&flash!=previous){
                var relay=SimpleSoundInstance.forUI(CarAudio.event(car.spec().relay()),flash==0?.78f:1f,.26f);
                if(turn&&signal!=lastSignal)mc.getSoundManager().playDelayed(relay,1);
                else mc.getSoundManager().play(relay);
            }
        }
        lastCar=car;lastSignal=signal;previous=flash;
    }
}
