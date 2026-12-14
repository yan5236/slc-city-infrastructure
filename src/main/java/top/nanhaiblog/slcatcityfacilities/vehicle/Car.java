package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.*;
import net.minecraft.util.Mth;

/** 车辆以座位编号同步乘员，驾驶权不依赖原版乘客列表的顺序。 */
public final class Car extends Entity {
    public static final float SCALE=1.55f;
    private static final EntityDataAccessor<Integer> DRIVER=SynchedEntityData.defineId(Car.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> RIGHT=SynchedEntityData.defineId(Car.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PARTS=SynchedEntityData.defineId(Car.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> COLOR=SynchedEntityData.defineId(Car.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SPEED=SynchedEntityData.defineId(Car.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> STEER=SynchedEntityData.defineId(Car.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> KIT=SynchedEntityData.defineId(Car.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SLIP=SynchedEntityData.defineId(Car.class,EntityDataSerializers.FLOAT);
    static final EntityDataAccessor<Integer> CONTROLS=SynchedEntityData.defineId(Car.class,EntityDataSerializers.INT);
    final CarControls controls=new CarControls(this);
    private final java.util.Map<String,Integer> savedSeats=new java.util.HashMap<>();
    private static final EntityDataAccessor<String> MODEL=SynchedEntityData.defineId(Car.class,EntityDataSerializers.STRING);
    static final EntityDataAccessor<Integer> REAR_WINDOWS=SynchedEntityData.defineId(Car.class,EntityDataSerializers.INT);
    private static final java.util.List<EntityDataAccessor<Integer>> SEATS=java.util.List.of(DRIVER,RIGHT,
        SynchedEntityData.defineId(Car.class,EntityDataSerializers.INT),SynchedEntityData.defineId(Car.class,EntityDataSerializers.INT),
        SynchedEntityData.defineId(Car.class,EntityDataSerializers.INT));
    private final Powertrain drive=new Powertrain();
    //? if >=1.21.11 {
    private final InterpolationHandler interpolation=new InterpolationHandler(this,3);
    //?} else {
    /*private final CarInterpolation interpolation=new CarInterpolation(this);
    *///?}
    public final float[] opening=new float[6];
    final CarPose pose=new CarPose();
    final Cabin cabin=new Cabin();
    CircuitHeat.Run run;
    String owner="";
    private int exited=-1;
    private final CarMotion motion=new CarMotion();
    /** 由注册表创建未部署车辆，位置由生成方决定。 */
    public Car(EntityType<? extends Car> type,Level level){super(type,level);}
    /** 初始化所有空座、关闭的盖板、灯光和车窗，车辆保持静止。 */
    //? if >=1.21.1 {
    protected void defineSynchedData(SynchedEntityData.Builder b){
    //?} else {
    /*protected void defineSynchedData(){
        var b=entityData;
    *///?}
        for(var key:SEATS)b.define(key,-1);
        b.define(MODEL,VehicleSpec.DEFAULT.id());b.define(REAR_WINDOWS,0);b.define(PARTS,0);b.define(COLOR,0);b.define(SPEED,0f);b.define(STEER,0f);b.define(KIT,0);b.define(SLIP,0f);
        b.define(CONTROLS,0);
    }
    /** 实体构造阶段尚未准备好同步字段，初始外包围盒使用目录首项。 */
    VehicleSpec spec(){return entityData==null?VehicleSpec.DEFAULT:VehicleSpec.find(entityData.get(MODEL));}
    /** 部署与读档时先设置底盘，随后才解析车漆、配件和座位。 */
    void model(VehicleSpec spec){entityData.set(MODEL,spec.id());}
    /** 同步车型后刷新外包围盒，防止刚进入追踪范围的车沿用默认车顶高度。 */
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key){
        super.onSyncedDataUpdated(key);
        if(key==MODEL)setBoundingBox(makeBoundingBox(position()));
    }
    /** 交给原版实体名称和指令提示的本地化车型名。 */
    @Override protected net.minecraft.network.chat.Component getTypeName(){
        return net.minecraft.network.chat.Component.translatable("entity."+Vehicles.ID+"."+spec().id());
    }
    /** 读取服务端批准的配件组合，供物理、仪表和三维模型使用。 */
    Tune tune(){return Tune.load(entityData.get(KIT)).forCar(spec());}
    /** 仅由服务端在部署、读档和停车改装时调用。 */
    void tune(Tune kit){entityData.set(KIT,kit.bits());}
    /** 返回车头与实际行驶方向的有符号夹角，单位为度。 */
    float slip(){return entityData.get(SLIP);}
    /** 读取车身颜色索引，供模型批次选择车漆。 */
    public int paint(){return entityData.get(COLOR);}
    /** 限制存档或网络输入的车漆编号到模型提供的颜色范围。 */
    void paint(int value){entityData.set(COLOR,Mth.clamp(value,0,spec().paints().size()-1));}
    /** 每刻的有符号前进距离，负值表示倒车。 */
    public float speed(){return entityData.get(SPEED);}
    /** 前轮转向比例，左负右正。 */
    public float steer(){return entityData.get(STEER);}
    /** 停稳阈值用于交互与下车权限判断。 */
    public boolean moving(){return Math.abs(speed())>.001f;}
    /** 返回指定座位的实体编号，空座返回负一。 */
    public int seat(int i){return i>=0&&i<spec().seats().length?entityData.get(SEATS.get(i)):-1;}
    /** 检查指定部件的目标开合状态，依次为前排左右门、前盖、尾盖、后排左右门。 */
    public boolean open(int i){return (entityData.get(PARTS)&(1<<i))!=0;}
    /** 修改单一部件的目标状态并播放对应机械声。 */
    void toggle(int i){
        entityData.set(PARTS,entityData.get(PARTS)^(1<<i));
        CarAudio.play(this,open(i)?"open":"close",1f);
    }
    /** 按本次连接的实体编号查询座位，未上车时返回负一。 */
    int seatOf(int id){
        if(id>=0)for(int i=0;i<spec().seats().length;i++)if(seat(i)==id)return i;
        return -1;
    }
    /** 返回当前占用数，后排听歌或单人坐副驾时也视为有人。 */
    int occupied(){
        int n=0;
        for(int i=0;i<spec().seats().length;i++)if(seat(i)>=0)n++;
        return n;
    }
    /** 从座位映射到车门，后排中间座可从任一已开启的后门进入。 */
    int doorFor(int i){return i<2?i:i==2?4:i==4?5:open(4)?4:5;}
    /** 从开足的门上车，预留失败时不影响原乘员。 */
    void board(ServerPlayer p,int i){
        if(i<0||i>=spec().seats().length||moving()||seat(i)!=-1||p.isPassenger())return;
        int door=doorFor(i);
        if(!open(door)||opening[door]<.8f)return;
        var key=SEATS.get(i);
        entityData.set(key,p.getId());
        if(!p.startRiding(this)){entityData.set(key,-1);return;}
        p.setYRot(getYRot());p.setYBodyRot(getYRot());p.setYHeadRot(getYRot());
        toggle(door);
        if(i==0)CarAudio.play(this,"start",1f);
    }
    /** 同一服务端刻内核对当前座位并原子换座，不触发下车、断歌或重新挂载。涉及驾驶权时必须停车。 */
    boolean switchSeat(ServerPlayer p,int next){
        int old=seatOf(p.getId());
        if(p.getVehicle()!=this||old<0||next<0||next>=spec().seats().length||seat(next)>=0)return false;
        if((old==0||next==0)&&moving())return false;
        entityData.set(SEATS.get(old),-1);
        entityData.set(SEATS.get(next),p.getId());
        if(old==0)leaveDriver();
        if(next==0)CarAudio.play(this,"start",1f);
        return true;
    }
    /** 失去驾驶权时同步退出计时，不把前一人的成绩转给下一人。 */
    private void leaveDriver(){if(run!=null){run.leave();run=null;}}
    /** 乘坐请求需有本车服务端预留的座位。 */
    protected boolean canAddPassenger(Entity e){return seatOf(e.getId())>=0;}
    /** 原版存档按 UUID 恢复实际骑乘者，不为离线玩家预占位置。 */
    @Override protected void addPassenger(Entity e){
        super.addPassenger(e);
        if(!(e instanceof ServerPlayer)||seatOf(e.getId())>=0)return;
        Integer saved=savedSeats.remove(e.getStringUUID());
        if(saved!=null&&seat(saved)<0)entityData.set(SEATS.get(saved),e.getId());
    }
    /** 离座只清理当前玩家的权限、计时和音源。 */
    protected void removePassenger(Entity e){
        super.removePassenger(e);
        int index=seatOf(e.getId());
        if(!level().isClientSide()&&index>=0){
            exited=index;
            entityData.set(SEATS.get(index),-1);
            if(index==0)leaveDriver();
            cabin.depart(this,e.getId());
        }
    }
    /** 把模型局部坐标转到世界方向，模型的负 Z 为前进方向。 */
    public static Vec3 offset(double x,double y,double z,float yaw){
        return new Vec3(-x,y,-z).scale(SCALE).yRot(-yaw*Mth.DEG_TO_RAD);
    }
    /** 按车内座垫锚点定位所有乘员，客户端尚未收到编号时暂用主驾。 */
    //? if >=1.21.1 {
    @Override protected Vec3 getPassengerAttachmentPoint(Entity p,EntityDimensions d,float partial){return seatOffset(p);}
    //?} else if >=1.20.4 {
    /*@Override protected org.joml.Vector3f getPassengerAttachmentPoint(Entity p,EntityDimensions d,float partial){
        return seatOffset(p).toVector3f();
    }
    *///?} else {
    /*@Override protected void positionRider(Entity p,MoveFunction move){
        if(!hasPassenger(p))return;
        var pos=position().add(seatOffset(p)).add(0,p.getMyRidingOffset(),0);
        move.accept(p,pos.x,pos.y,pos.z);
    }
    *///?}
    /** 将同一组座椅局部锚点转换到当前车身朝向，旧版乘员偏移由各自的原生入口处理。 */
    private Vec3 seatOffset(Entity p){
        var xyz=spec().seats()[Math.max(0,seatOf(p.getId()))];
        return offset(xyz[0],xyz[1],xyz[2],getYRot());
    }
    /** 优先从本侧平地离开，再尝试另一侧和前后位置，排除墙体及无支撑点。 */
    public Vec3 getDismountLocationForPassenger(LivingEntity e){
        int side=exited==1||exited==4?1:-1;
        for(int sign:new int[]{side,-side})
            for(double x:new double[]{1.45,1.8,2.2,2.7,3.2})for(double z:new double[]{0,.8,-.8,1.6,-1.6})for(int y:new int[]{0,1,-1}){
                Vec3 pos=position().add(offset(sign*x,0,z,getYRot())).add(0,y,0);
                AABB box=e.getDimensions(Pose.STANDING).makeBoundingBox(pos);
                if(level().noCollision(e,box)&&level().getBlockCollisions(e,box.move(0,-.1,0)).iterator().hasNext())return pos;
            }
        return super.getDismountLocationForPassenger(e);
    }
    /** 外包围盒沿车身航向更新，覆盖车头和尾部。 */
    protected AABB makeBoundingBox(Vec3 pos){
        return CarBox.at(spec(),pos,getYRot());
    }
    //? if <1.21.11 {
    /*// 旧游戏更新位置时只调用无参版本，仍须重算整个旋转车身。
    @Override protected AABB makeBoundingBox(){return makeBoundingBox(position());}
    // 同车乘员由旧版原生实体碰撞过滤器剔除。
    @Override public boolean canBeCollidedWith(){return isAlive();}
    // 旧版伤害回调同样不能移除车辆或绕过回收权限。
    @Override public boolean hurt(DamageSource source,float amount){return false;}
    *///?}
    /** 专用射线负责点选，避免原版用斜向包围盒拦住空角后的方块。 */
    public boolean isPickable(){return false;}
    /** 同车乘员不与自己的车辆碰撞。 */
    public boolean canBeCollidedWith(Entity other){return isAlive()&&(other==null||!isPassengerOfSameVehicle(other));}
    /** 普通伤害不能绕过回收器的权限判断。 */
    public boolean hurtServer(ServerLevel l,DamageSource source,float amount){return false;}
    /** 客户端平滑过渡服务端发送的位置与角度。 */
    //? if >=1.21.11 {
    public InterpolationHandler getInterpolation(){return interpolation;}
    //?} else {
    /*//? if >=1.20.4 {
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int steps){
    //?} else {
    /^@Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int steps,boolean teleport){
    ^///?}
        interpolation.target(x,y,z,yaw,pitch,steps);
    }
    *///?}
    /** 服务端在停车早退前推进电窗、回正检测和制动灯。倒车时反向踩油门也会制动，滑行不会点亮高位灯。 */
    public void tick(){
        super.tick();
        if(level().isClientSide())pose.remember(opening);
        for(int i=0;i<spec().panels();i++)opening[i]=Mth.clamp(opening[i]+(open(i)?.085f:-.085f),0,1);
        if(level().isClientSide()){interpolation.interpolate();pose.update(this);return;}
        cabin.tick(this);
        ServerPlayer driver=level().getEntity(seat(0)) instanceof ServerPlayer p&&p.getVehicle()==this?p:null;
        boolean waiting=run!=null&&run.update(this,driver);
        var input=DriverInput.read(driver);
        int throttle=input.throttle(),wheel=input.wheel();
        drive.step(tune(),speed(),throttle,wheel,input.jump(),onGround(),waiting||driver==null||entityData.get(PARTS)!=0);
        if((input.jump()||Math.abs(drive.slip)>6)&&Math.abs(speed())>.52f&&tickCount%12==0)CarAudio.play(this,"brake",1f);
        entityData.set(STEER,drive.steer);
        controls.tick(drive.steer,input.jump()||speed()*throttle<0);
        float old=getYRot();
        if(drive.speed==0&&speed()==0&&onGround()&&tickCount%5!=0)return;
        float v=motion.advance(this,drive.speed,drive.rotation,drive.slip,driver);
        if(v==0)drive.stop();
        entityData.set(SLIP,drive.slip);
        entityData.set(SPEED,v);
        for(var p:getPassengers()){
            p.setYRot(p.getYRot()+getYRot()-old);
            p.setYHeadRot(p.getYRot());
        }
    }
    /** 按座位保存乘员稳定身份和车型。车辆设置与灯窗一起保存，不保存运行时编号。 */
    //? if >=1.21.11 {
    protected void addAdditionalSaveData(ValueOutput o){
    //?} else {
    /*protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){
        var o=new top.nanhaiblog.slcatcityfacilities.storage.TagValues(tag);
    *///?}
        o.putInt("Tuning",tune().bits());o.putString("Owner",owner);o.putInt("Paint",paint());o.putInt("Panels",entityData.get(PARTS));
        o.putString("Model",spec().id());
        for(var p:getPassengers())o.putString("Rider"+seatOf(p.getId()),p.getStringUUID());
        controls.save(o);
    }
    /** 读取车身和灯窗设置，保留原乘客侧别供原版紧接着恢复骑乘，不提前占座。 */
    //? if >=1.21.11 {
    protected void readAdditionalSaveData(ValueInput i){
    //?} else {
    /*protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){
        var i=new top.nanhaiblog.slcatcityfacilities.storage.TagValues(tag);
    *///?}
        var type=VehicleSpec.find(i.getStringOr("Model",""));
        model(type==null?VehicleSpec.DEFAULT:type);
        tune(Tune.load(i.getIntOr("Tuning",0)));owner=i.getStringOr("Owner","");paint(i.getIntOr("Paint",0));entityData.set(PARTS,i.getIntOr("Panels",0)&((1<<spec().panels())-1));
        savedSeats.clear();
        for(int n=0;n<spec().seats().length;n++){
            String rider=i.getStringOr("Rider"+n,"");
            if(!rider.isBlank())savedSeats.put(rider,n);
        }
        controls.load(i);
    }
}
