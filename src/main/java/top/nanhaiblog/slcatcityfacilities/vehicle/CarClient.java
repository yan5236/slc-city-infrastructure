package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.client.gui.screens.Screen;

public final class CarClient {
    static final net.minecraft.client.KeyMapping RACE=Dashboard.mapping("race",org.lwjgl.glfw.GLFW.GLFW_KEY_G);
    /** 世界预览绑定发起人和快捷栏格，防止换至另一个同名部署器或重进世界后沿用旧订单。 */
    record Preview(VehicleSpec model,int paint,MotorPool.Entry saved,net.minecraft.client.player.LocalPlayer owner,int slot){
        /** 新车只提交车型与漆色，个人车只提交回收凭据。落点和配件由服务端重新校验。 */
        void deploy(){
            if(saved==null)VehicleClientPackets.send(VehiclePackets.ORDER,new Workshop.Order(model.id(),model.paintKey(paint)));
            else VehicleClientPackets.send(VehiclePackets.WORKSHOP,new Workshop.Request(Workshop.DEPLOY,saved.key(),0,0));
        }
    }
    private static Preview pending;
    /** 在新旧物品栏上读取同一快捷栏编号，防止切换工具后提交旧预览。 */
    private static int selected(net.minecraft.world.entity.player.Player player){
        //? if >=1.21.11 {
        return player.getInventory().getSelectedSlot();
        //?} else {
        /*return player.getInventory().selected;
        *///?}
    }
    /** 退出车库后创建一次性蓝色预览。界面未能关闭或工具已经失效时不进入放置状态。 */
    static void preview(VehicleSpec model,int paint,MotorPool.Entry saved){
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if(mc.screen==null&&p!=null&&p.getMainHandItem().is(Vehicles.SPAWN.get())){
            pending=new Preview(model,paint,saved,p,selected(p));
            pressed=mc.options.keyUse.isDown();
        }
    }
    /** 绘制和确认前同样检查玩家、槽位和手持物，切槽与使用发生在同一刻时也不能提交旧选择。 */
    static Preview preview(){
        if(pending==null)return null;
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if(p==null||p!=pending.owner()||mc.level!=p.level()||!p.isAlive()||p.isSpectator()||p.isPassenger()
            ||selected(p)!=pending.slot()||!p.getMainHandItem().is(Vehicles.SPAWN.get()))pending=null;
        return pending;
    }
    static final Set<Car> cars=new HashSet<>();
    private static final Map<Car,Motor> motors=new HashMap<>();
    private static boolean pressed;
    private static Car current;
    private static float previousYaw;
    /** 拉远第三人称相机，避免正常追尾视角落在后备箱内，墙前仍使用原生防穿透。 */
    public static float distance(float original){
        return seated()?8.7f+Math.min(3,Math.abs(((Car)Minecraft.getInstance().player.getVehicle()).speed())*.74f):original;
    }
    /** 只为追车视角增加俯角，前视与第一人称保留原值。 */
    public static float pitch(float original){
        return seated()&&Minecraft.getInstance().options.getCameraType()==net.minecraft.client.CameraType.THIRD_PERSON_BACK
            ?net.minecraft.util.Mth.clamp(original+14,-85f,85f):original;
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
    static void join(net.minecraft.world.entity.Entity entity){if(entity instanceof Car c)cars.add(c);}
    /** 实体离开客户端跟踪范围后移除对应的声音和绘制记录。 */
    static void leave(net.minecraft.world.entity.Entity entity){
        if(entity instanceof Car c){cars.remove(c);motors.remove(c);}
    }
    /** 判断本机玩家当前是否处于座位中。 */
    public static boolean seated(){
        var p=Minecraft.getInstance().player;
        return p!=null&&p.getVehicle() instanceof Car;
    }
    /** 首次使用部署器打开选车页，预览时再次使用才消耗选择并发包。副手和长按不会重复提交。 */
    public static boolean use(){
        var mc=Minecraft.getInstance();
        if(seated())return true;
        if(mc.player==null)return false;
        var held=mc.player.getMainHandItem();
        boolean summon=held.is(Vehicles.SPAWN.get());
        boolean tuner=held.is(Vehicles.TUNER.get());
        if(!summon&&!tuner&&!held.is(Vehicles.REMOVE.get())&&CarUse.target(mc.player)==null)return false;
        if(pressed)return true;
        pressed=true;
        if(tuner){
            var hit=CarUse.target(mc.player);
            mc.setScreen(new TuningScreen(hit==null?null:hit.car()));return true;
        }
        if(summon){
            var choice=preview();
            if(choice!=null){
                pending=null;
                choice.deploy();
                return true;
            }
            mc.setScreen(new Garage());
            VehicleClientPackets.send(VehiclePackets.WORKSHOP,new Workshop.Request(Workshop.LIST,0,0,0));return true;
        }
        VehicleClientPackets.send(VehiclePackets.ACTION,new Vehicles.Action(-1));
        return true;
    }
    /** 预览中首次按 Esc 只撤销放置，随后可正常暂停。打开其他界面时也丢弃预览。 */
    public static boolean screen(Screen next){
        if(next!=null&&preview()!=null){
            pending=null;
            if(next instanceof PauseScreen)return true;
        }
        return seated()&&next instanceof AbstractContainerScreen<?>;
    }
    /** 在原版消费按键前清空物品相关输入，保留运动、聊天和视角。 */
    public static void pre(){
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
    public static void tick(){
        var mc=Minecraft.getInstance();
        align(mc);
        DeckClient.tick();
        while(RACE.consumeClick())if(seated()&&mc.screen==null)VehicleClientPackets.send(VehiclePackets.ACTION,new Vehicles.Action(-2));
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
        var rng=car.level().getRandom();
        for(int side:new int[]{-1,1})for(int i=0;i<3;i++){
            float t=(i+rng.nextFloat())/3;
            var pos=car.getPosition(t).add(Car.offset(side*car.spec().track()[1],.09,car.spec().axle(),car.getViewYRot(t)));
            car.level().addParticle(i==0?net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE:net.minecraft.core.particles.ParticleTypes.CLOUD,
                pos.x,pos.y,pos.z,(rng.nextDouble()-.5)*.085,.03+rng.nextDouble()*.056,(rng.nextDouble()-.5)*.085);
        }
    }
    /** 部署时提示当前按键；所有车只向主驾显示同一个驾驶仪表。隐藏界面或打开车机、换座页时不叠加。 */
    public static void hud(net.minecraft.client.gui.GuiGraphics g){
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if(mc.options.hideGui||p==null)return;
        if(preview()!=null){
            String hint=VehicleText.tr("placeHint",mc.options.keyUse.getTranslatedKeyMessage());
            int x=g.guiWidth()/2,y=g.guiHeight()-69,r=mc.font.width(hint)/2+7;
            g.fill(x-r,y-4,x+r,y+13,0xc70a1927);
            g.drawCenteredString(mc.font,hint,x,y,0xffabe4ff);
        }
        if(p.getVehicle() instanceof Car c&&c.seat(0)==p.getId()&&!(mc.screen instanceof DeckScreen)&&!(mc.screen instanceof SeatScreen))
            DrivingHud.draw(g,c,mc.options.getCameraType().isFirstPerson());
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
