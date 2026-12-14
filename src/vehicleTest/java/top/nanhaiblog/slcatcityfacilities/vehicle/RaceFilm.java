package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.io.File;
import java.nio.file.*;
import net.minecraft.client.*;
import net.minecraft.client.input.*;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import org.lwjgl.glfw.GLFW;

/** 在本机双端专服执行一次从创造栏到冲线的连续实录。图像来自渲染帧末尾，音频来自游戏自身的 OpenAL 输出。 */
@EventBusSubscriber(modid=Vehicles.ID,value=Dist.CLIENT)
public final class RaceFilm {
    private static final boolean GUEST=Boolean.getBoolean("parkingNetworkObserver");
    private static boolean init,recording;
    private static int tick,index,done,original,warm,ready;
    private static long start,last;
    private static final File AUDIO=new File("sound.wav");

    /** 只操作真实客户端选槽和使用键，服务端必须重新检查准心与物品。 */
    private static void use(Minecraft mc){
        System.out.println("S7 USE "+tick+" "+mc.player.getMainHandItem()+" "+CarUse.target(mc.player));
        KeyMapping.click(mc.options.keyUse.getKey());
    }

    /** 从车间逻辑画布换算成原生 GUI 坐标，拖动与点击使用同一换算。 */
    private static MouseButtonEvent pointer(Screen s,int x,int y){
        double scale=Math.min(s.width*.965/1440,s.height*.965/810);
        return new MouseButtonEvent(s.width*.5+(x-720)*scale,s.height*.5+(y-405)*scale,new MouseButtonInfo(0,0));
    }

    /** 车间走逻辑坐标，其余界面走距中心的偏移，均需通过原生鼠标命中检查。 */
    private static void click(Minecraft mc,int x,int y){
        var s=mc.screen;
        if(s==null)throw new AssertionError("no screen "+tick);
        var event=s instanceof TuningScreen?pointer(s,x,y):new MouseButtonEvent(s.width/2+x,s.height/2+y,new MouseButtonInfo(0,0));
        if(!s.mouseClicked(event,false))throw new AssertionError("miss "+s+" "+tick);
        s.mouseReleased(event);
    }

    /** 查找主车，用户存档内可能有历史车辆，按发车位置过滤。 */
    private static Car car(){
        return CarClient.cars.stream().filter(c->Math.abs(c.getX()+27)<1&&Math.abs(c.getZ()-27)<1).findFirst().orElse(null);
    }

    /** 通过原版使用键分别确认新车和回收车虚影，期间实际试装、安装与回收，再驾驶复原车辆到发车位。 */
    private static void prepare(Minecraft mc){
        var p=mc.player;var o=mc.options;
        if(tick%20==0)System.out.println("S7 SETUP "+tick+" "+p.position()+" "+mc.screen+" "+p.getMainHandItem()+" "+p.getYRot());
        if(tick<=540){
            p.setYRot(0);p.setXRot(10);
        }
        switch(tick){
            case 12 -> FilmSetup.inventory(mc);
            case 52 -> mc.setScreen(null);
            case 103,490 -> ((Garage)mc.screen).click(1180,720,false);
            case 67,114,154,379,423,508,626,651 -> use(mc);
            case 93 -> ((Garage)mc.screen).click(320,380,false);
            case 133 -> {
                if(car()==null||car().tune().bits()!=0)throw new AssertionError("no stock S7");
                original=car().getId();
                p.getInventory().setSelectedSlot(1);
            }
            case 175 -> {
                if(!(mc.screen instanceof TuningScreen s)||s.target!=car())throw new AssertionError("tuner not targeted");
                s.mouseClicked(pointer(s,150,356),false);
            }
            case 212 -> mc.screen.mouseReleased(pointer(mc.screen,600,350));
            case 224 -> click(mc,1341,516);
            case 246 -> click(mc,1180,38);
            case 265 -> click(mc,1160,445);
            case 283 -> click(mc,1344,517);
            case 302 -> click(mc,1175,514);
            case 317 -> click(mc,1076,621);
            case 332 -> click(mc,1380,672);
            case 352 -> {
                if(!(mc.screen instanceof TuningScreen s)||!s.draft.equals(RaceServer.BUILD))throw new AssertionError("draft");
                click(mc,1220,754);
            }
            case 367 -> {
                if(car()==null||!car().tune().equals(RaceServer.BUILD))throw new AssertionError("server tune missing");
                p.getInventory().setSelectedSlot(2);
            }
            case 405 -> {
                if(car()!=null)throw new AssertionError("recycle failed");
                p.getInventory().setSelectedSlot(0);
            }
            case 444 -> ((Garage)mc.screen).click(340,131,false);
            case 483 -> ((Garage)mc.screen).click(320,380,false);
            case 498 -> {
                var preview=CarClient.preview();
                if(mc.screen!=null||car()!=null||preview==null||preview.saved()==null||preview.saved().kit()!=RaceServer.BUILD.bits())throw new AssertionError("my cars");
            }
            case 529 -> {
                if(car()==null||car().getId()==original||!car().tune().equals(RaceServer.BUILD))throw new AssertionError("redeploy");
                p.getInventory().setSelectedSlot(3);
            }
            case 541 -> o.keyLeft.setDown(true);
            case 565 -> {o.keyLeft.setDown(false);o.keyUp.setDown(true);}
            case 595 -> o.keyUp.setDown(false);
            case 666 -> {
                if(!(p.getVehicle() instanceof Car))throw new AssertionError("boarding "+p.position());
                o.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
        }
        if(tick>=176&&tick<=211){
            var s=(TuningScreen)mc.screen;double f=Math.min(s.width*.965/1440,s.height*.965/810);
            s.mouseDragged(pointer(s,150+(tick-175)*12,356),12*f,0);
        }
        if(tick>541&&p.getX()>-23.68)o.keyLeft.setDown(false);
        if(tick>565&&p.getZ()>25.87)o.keyUp.setDown(false);
        if(tick>=595&&tick<=651){
            p.setYRot(Math.min(90,(tick-595)*4));p.setXRot(14);
        }
    }

    /** 两位驾驶员依次按计时赛键报名，两个客户端都接收真实世界状态，副车使用较小窗口减轻读盘与远景渲染负载。 */
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        if(!Boolean.getBoolean("s7.race"))return;
        var mc=Minecraft.getInstance();var o=mc.options;
        if(!init){
            init=true;o.pauseOnLostFocus=false;o.guiScale().set(2);o.enableVsync().set(false);
            o.framerateLimit().set(GUEST?30:60);o.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
            o.renderDistance().set(GUEST?4:9);o.simulationDistance().set(5);o.fov().set(73);
            GLFW.glfwSetWindowSize(mc.getWindow().handle(),GUEST?640:1280,GUEST?360:720);
        }
        if(mc.level==null||mc.player==null)return;
        if(tick==0){
            if(mc.screen!=null||mc.getOverlay()!=null)return;
            if(GUEST){if(!mc.player.isPassenger())return;o.setCameraType(CameraType.THIRD_PERSON_BACK);}
            else if(!mc.player.getMainHandItem().is(Vehicles.SPAWN.get())||Math.abs(mc.player.getX()+27)>.01)return;
        }
        if(++warm<260)return;
        tick++;
        if(GUEST){
            if(CarClient.cars.stream().anyMatch(c->c.paint()==0&&c.seat(0)>=0)&&++ready==54)KeyMapping.click(CarClient.RACE.getKey());
        }else{
            if(tick==680)KeyMapping.click(CarClient.RACE.getKey());
            if(tick==50)System.out.println("S7 WARM "+mc.getWindow().getWidth());
            if(tick==1)recording=true;
            if(tick<=666)prepare(mc);
            if(tick>666&&mc.player.getVehicle() instanceof Car c){
                mc.player.setXRot(4);mc.player.setYRot(c.getYRot()-c.slip()*.56f);
                if(tick%20==0)System.out.println("S7 DRIVER "+tick+" "+c.position()+" "+CarPose.kmh(c.speed())+" "+c.slip());
            }
        }
        if(done!=0||tick%10==0&&Files.isRegularFile(Path.of("../finish.txt"))){
            if(++done==48)recording=false;
            if(done==78){System.out.println("S7 FILM PASS frames="+index);mc.stop();}
        }
    }

    /** 从首个操作前到两车冲线后，按真实渲染时间连续采集主客户端，同时保存时间戳和原始混音写入位置。 */
    @SubscribeEvent public static void frame(RenderFrameEvent.Post event){
        if(!recording)return;
        long now=System.nanoTime();
        if(now-last<29_000_000L)return;
        if(start==0)start=now;
        last=now;
        var mc=Minecraft.getInstance();
        System.out.println("S7 REC "+index+" "+(now-start)+" "+AUDIO.length()+" "+tick);
        Screenshot.grab(mc.gameDirectory,"%06d.png".formatted(index++),mc.getMainRenderTarget(),1,msg->{});
    }
}
