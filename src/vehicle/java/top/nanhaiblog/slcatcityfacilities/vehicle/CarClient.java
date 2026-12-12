package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.event.entity.*;

@EventBusSubscriber(modid=Vehicles.ID,value=Dist.CLIENT)
public final class CarClient {
    static int paint=-1,slot=-1;
    static final Set<Car> cars=new HashSet<>();
    private static final Map<Car,Motor> motors=new HashMap<>();
    private static boolean pressed;
    private static Car current;
    private static float previousYaw;
    /** 拉远第三人称相机，避免正常追尾视角落在后备箱内，墙前仍使用原生防穿透。 */
    @SubscribeEvent public static void distance(CalculateDetachedCameraDistanceEvent e){
        if(seated())e.setDistance(8.7f);
    }
    /** 第三人称略微俯视以便同时看见道路和车尾。 */
    @SubscribeEvent public static void angle(ViewportEvent.ComputeCameraAngles e){
        if(seated()&&Minecraft.getInstance().options.getCameraType()==net.minecraft.client.CameraType.THIRD_PERSON_BACK)
            e.setPitch(Math.clamp(e.getPitch()+14,-85f,85f));
    }
    /** 入座时面朝车头，此后叠加车身转角，保留鼠标自由观察的偏移。 */
    private static void align(Minecraft mc){
        if(!seated()){current=null;return;}
        var p=mc.player;
        Car car=(Car)p.getVehicle();
        float yaw=car.getYRot();
        if(current!=car){
            current=car;
            p.setXRot(5);p.xRotO=5;
            p.setYRot(yaw);p.yRotO=yaw;
        }else{
            float delta=net.minecraft.util.Mth.wrapDegrees(yaw-previousYaw);
            p.setYRot(p.getYRot()+delta);
            p.yRotO+=delta;
        }
        p.setYBodyRot(yaw);p.setYHeadRot(p.getYRot());
        previousYaw=yaw;
    }
    /** 仅记录本客户端跟踪的实体，空世界不做逐帧区块查询。 */
    @SubscribeEvent public static void join(EntityJoinLevelEvent e){
        if(e.getLevel().isClientSide()&&e.getEntity() instanceof Car c)cars.add(c);
    }
    /** 区块卸载或回收车辆时释放引用并终止引擎循环。 */
    @SubscribeEvent public static void leave(EntityLeaveLevelEvent e){
        if(e.getEntity() instanceof Car c){cars.remove(c);motors.remove(c);}
    }
    /** 判断本机玩家当前是否处于座位中。 */
    private static boolean seated(){
        var p=Minecraft.getInstance().player;
        return p!=null&&p.getVehicle() instanceof Car;
    }
    /** 每次按下只处理一个动作，拦截副手和长按造成的重复。 */
    @SubscribeEvent public static void use(InputEvent.InteractionKeyMappingTriggered e){
        var mc=Minecraft.getInstance();
        if(seated()){e.setCanceled(true);e.setSwingHand(false);return;}
        if(!e.isUseItem()||mc.player==null)return;
        var held=mc.player.getMainHandItem();
        boolean summon=held.is(Vehicles.SPAWN.get());
        if(!summon&&!held.is(Vehicles.REMOVE.get())&&CarUse.target(mc.player)==null)return;
        e.setCanceled(true);e.setSwingHand(false);
        if(e.getHand()!=InteractionHand.MAIN_HAND||pressed)return;
        pressed=true;
        if(summon&&paint<0){mc.setScreen(new Garage());return;}
        ClientPacketDistributor.sendToServer(new Vehicles.Action(summon?paint:-1));
        paint=-1;
    }
    /** 拦截预览时的暂停界面与乘车时的背包，聊天和正常暂停依然可用。 */
    @SubscribeEvent public static void screen(ScreenEvent.Opening e){
        if(paint>=0&&e.getNewScreen() instanceof PauseScreen){paint=-1;e.setCanceled(true);}
        if(seated()&&e.getNewScreen() instanceof AbstractContainerScreen<?>)e.setCanceled(true);
    }
    /** 乘车期间禁用鼠标滚轮选格。 */
    @SubscribeEvent public static void scroll(InputEvent.MouseScrollingEvent e){if(seated())e.setCanceled(true);}
    /** 在原版消费按键前清空物品相关输入，保留运动、聊天和视角。 */
    @SubscribeEvent public static void pre(ClientTickEvent.Pre event){
        var mc=Minecraft.getInstance();
        var o=mc.options;
        if(!o.keyUse.isDown())pressed=false;
        if(!seated())return;
        for(var key:o.keyHotbarSlots)while(key.consumeClick()){}
        while(o.keyDrop.consumeClick()){}
        while(o.keySwapOffhand.consumeClick()){}
        while(o.keyInventory.consumeClick()){}
        while(o.keyPickItem.consumeClick()){}
    }
    /** 切槽、换物品或离开世界时取消部署；驾驶员入座时启动跟车引擎。 */
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        align(mc);
        if(mc.player==null||mc.player.getInventory().getSelectedSlot()!=slot||!mc.player.getMainHandItem().is(Vehicles.SPAWN.get()))paint=-1;
        for(Car c:cars){
            if(c.seat(0)<0){motors.remove(c);continue;}
            if(!motors.containsKey(c)){
                Motor motor=new Motor(c);
                motors.put(c,motor);
                mc.getSoundManager().play(motor);
            }
        }
    }
    /** 隐藏两人的原版底部快捷栏。 */
    @SubscribeEvent public static void hotbar(RenderGuiLayerEvent.Pre e){
        if(seated()&&e.getName().equals(VanillaGuiLayers.HOTBAR))e.setCanceled(true);
    }
    /** 乘车时不绘制持有的工具，防止遮挡仪表和风挡。 */
    @SubscribeEvent public static void hand(RenderHandEvent e){if(seated())e.setCanceled(true);}
    /** 仅在驾驶员未展开中控时绘制仪表，避免遮挡底栏。 */
    @SubscribeEvent public static void hud(RenderGuiEvent.Post e){
        var p=Minecraft.getInstance().player;
        if(p!=null&&p.getVehicle() instanceof Car c&&c.seat(0)==p.getId()&&!(Minecraft.getInstance().screen instanceof DeckScreen))Garage.dial(e.getGuiGraphics(),c);
    }
    /** 循环声跟随车辆世界位置，模拟换挡后回落的转速。 */
    private static final class Motor extends AbstractTickableSoundInstance {
        final Car car;
        /** 绑定车辆并将音源初始化在车身中心。 */
        Motor(Car c){
            super(CarAudio.sound("motor"),SoundSource.NEUTRAL,SoundInstance.createUnseededRandom());
            car=c;looping=true;tick();
        }
        /** 驾驶位清空立即停止，音量随车速变化，音高与实体转速针共用同一转速。 */
        public void tick(){
            if(car.isRemoved()||car.seat(0)<0||!cars.contains(car)){stop();return;}
            x=car.getX();y=car.getY();z=car.getZ();
            volume=.22f+Math.abs(car.speed())*.25f;
            pitch=.66f+CarPose.rpm(car)*1.3f;
        }
    }
}
