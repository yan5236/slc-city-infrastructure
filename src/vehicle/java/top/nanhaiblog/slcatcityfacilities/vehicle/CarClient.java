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
    static final net.minecraft.client.KeyMapping RACE=new net.minecraft.client.KeyMapping("key.slcatcityfacilities.race",
        org.lwjgl.glfw.GLFW.GLFW_KEY_G,net.minecraft.client.KeyMapping.Category.GAMEPLAY);
    /** 将可改绑的计时赛按键注册在原版游戏控制分类下。 */
    @SubscribeEvent public static void controls(RegisterKeyMappingsEvent event){event.register(RACE);}
    /** 世界预览绑定发起人和快捷栏格，防止换至另一个同名部署器或重进世界后沿用旧订单。 */
    record Preview(VehicleSpec model,int paint,MotorPool.Entry saved,net.minecraft.client.player.LocalPlayer owner,int slot){
        /** 新车只提交车型与漆色，个人车只提交回收凭据。落点和配件由服务端重新校验。 */
        void deploy(){
            if(saved==null)ClientPacketDistributor.sendToServer(new Workshop.Order(model.id(),model.paintKey(paint)));
            else ClientPacketDistributor.sendToServer(new Workshop.Request(Workshop.DEPLOY,saved.key(),0,0));
        }
    }
    private static Preview pending;
    /** 仅向当前打开的部署器投递本人车库列表，关屏后不缓存其他世界的车单。 */
    @SubscribeEvent public static void garage(net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent event){
        event.register(Workshop.Roster.TYPE,(packet,ctx)->{
            if(Minecraft.getInstance().screen instanceof Garage g)g.receive(packet.rows());
        });
    }
    /** 退出车库后创建一次性蓝色预览。界面未能关闭或工具已经失效时不进入放置状态。 */
    static void preview(VehicleSpec model,int paint,MotorPool.Entry saved){
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if(mc.screen==null&&p!=null&&p.getMainHandItem().is(Vehicles.SPAWN.get())){
            pending=new Preview(model,paint,saved,p,p.getInventory().getSelectedSlot());
            pressed=mc.options.keyUse.isDown();
        }
    }
    /** 绘制和确认前同样检查玩家、槽位和手持物，切槽与使用发生在同一刻时也不能提交旧选择。 */
    static Preview preview(){
        if(pending==null)return null;
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if(p==null||p!=pending.owner()||mc.level!=p.level()||!p.isAlive()||p.isSpectator()||p.isPassenger()
            ||p.getInventory().getSelectedSlot()!=pending.slot()||!p.getMainHandItem().is(Vehicles.SPAWN.get()))pending=null;
        return pending;
    }
    static final Set<Car> cars=new HashSet<>();
    private static final Map<Car,Motor> motors=new HashMap<>();
    private static boolean pressed;
    private static Car current;
    private static float previousYaw;
    /** 拉远第三人称相机，避免正常追尾视角落在后备箱内，墙前仍使用原生防穿透。 */
    @SubscribeEvent public static void distance(CalculateDetachedCameraDistanceEvent e){
        if(seated())e.setDistance(8.7f+Math.min(3,Math.abs(((Car)Minecraft.getInstance().player.getVehicle()).speed())*.74f));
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
    /** 仅响应客户端卸载，避免单人集成服在另一线程移除同编号车辆，打断渲染或引擎循环。 */
    @SubscribeEvent public static void leave(EntityLeaveLevelEvent e){
        if(e.getLevel().isClientSide()&&e.getEntity() instanceof Car c){cars.remove(c);motors.remove(c);}
    }
    /** 判断本机玩家当前是否处于座位中。 */
    private static boolean seated(){
        var p=Minecraft.getInstance().player;
        return p!=null&&p.getVehicle() instanceof Car;
    }
    /** 首次使用部署器打开选车页，预览时再次使用才消耗选择并发包。副手和长按不会重复提交。 */
    @SubscribeEvent public static void use(InputEvent.InteractionKeyMappingTriggered e){
        var mc=Minecraft.getInstance();
        if(seated()){e.setCanceled(true);e.setSwingHand(false);return;}
        if(!e.isUseItem()||mc.player==null)return;
        var held=mc.player.getMainHandItem();
        boolean summon=held.is(Vehicles.SPAWN.get());
        boolean tuner=held.is(Vehicles.TUNER.get());
        if(!summon&&!tuner&&!held.is(Vehicles.REMOVE.get())&&CarUse.target(mc.player)==null)return;
        e.setCanceled(true);e.setSwingHand(false);
        if(e.getHand()!=InteractionHand.MAIN_HAND||pressed)return;
        pressed=true;
        if(tuner){
            var hit=CarUse.target(mc.player);
            mc.setScreen(new TuningScreen(hit==null?null:hit.car()));return;
        }
        if(summon){
            var choice=preview();
            if(choice!=null){
                pending=null;
                choice.deploy();
                return;
            }
            mc.setScreen(new Garage());
            ClientPacketDistributor.sendToServer(new Workshop.Request(Workshop.LIST,0,0,0));return;
        }
        ClientPacketDistributor.sendToServer(new Vehicles.Action(-1));
    }
    /** 预览中首次按 Esc 只撤销放置，随后可正常暂停。打开其他界面时也丢弃预览。 */
    @SubscribeEvent public static void screen(ScreenEvent.Opening e){
        if(e.getNewScreen()!=null&&preview()!=null){
            pending=null;
            if(e.getNewScreen() instanceof PauseScreen)e.setCanceled(true);
        }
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
    /** 切槽、换物品或离开世界时取消部署；处理计时赛报名，驾驶员入座时启动跟车引擎。 */
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        align(mc);
        while(RACE.consumeClick())if(seated()&&mc.screen==null)ClientPacketDistributor.sendToServer(new Vehicles.Action(-2));
        preview();
        for(Car c:cars){
            if(Math.abs(c.slip())>4&&c.speed()>.38f&&mc.player!=null&&c.distanceToSqr(mc.player)<4096)smoke(c);
            if(c.seat(0)<0){motors.remove(c);continue;}
            if(!motors.containsKey(c)){
                Motor motor=new Motor(c);
                motors.put(c,motor);
                mc.getSoundManager().play(motor);
            }
        }
    }
    /** 沿两只后轮接地位置补点，快车在相邻刻之间连续冒烟，所有旁观客户端各自生成。 */
    private static void smoke(Car car){
        var rng=car.getRandom();
        for(int side:new int[]{-1,1})for(int i=0;i<3;i++){
            float t=(i+rng.nextFloat())/3;
            var pos=car.getPosition(t).add(Car.offset(side*car.spec().track()[1],.09,car.spec().axle(),car.getViewYRot(t)));
            car.level().addParticle(i==0?net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE:net.minecraft.core.particles.ParticleTypes.CLOUD,
                pos.x,pos.y,pos.z,(rng.nextDouble()-.5)*.085,.03+rng.nextDouble()*.056,(rng.nextDouble()-.5)*.085);
        }
    }
    /** 隐藏两人的原版底部快捷栏。 */
    @SubscribeEvent public static void hotbar(RenderGuiLayerEvent.Pre e){
        if(seated()&&e.getName().equals(VanillaGuiLayers.HOTBAR))e.setCanceled(true);
    }
    /** 乘车时不绘制持有的工具，防止遮挡仪表和风挡。 */
    @SubscribeEvent public static void hand(RenderHandEvent e){if(seated())e.setCanceled(true);}
    /** 部署时提示当前按键；所有车只向主驾显示同一个驾驶仪表。隐藏界面或打开车机、换座页时不叠加。 */
    @SubscribeEvent public static void hud(RenderGuiEvent.Post e){
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if(mc.options.hideGui||p==null)return;
        var g=e.getGuiGraphics();
        if(preview()!=null){
            String hint=VehicleText.tr("placeHint",mc.options.keyUse.getTranslatedKeyMessage());
            int x=g.guiWidth()/2,y=g.guiHeight()-69,r=mc.font.width(hint)/2+7;
            g.fill(x-r,y-4,x+r,y+13,0xc70a1927);
            g.drawCenteredString(mc.font,hint,x,y,0xffabe4ff);
        }
        if(p.getVehicle() instanceof Car c&&c.seat(0)==p.getId()&&!(mc.screen instanceof DeckScreen)&&!(mc.screen instanceof SeatScreen))
            DrivingHud.render(g,c,mc.options.getCameraType().isFirstPerson());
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
            volume=Math.min(.93f,.22f+Math.abs(car.speed())*.22f);
            pitch=.66f+CarPose.rpm(car)*1.3f;
        }
    }
}
