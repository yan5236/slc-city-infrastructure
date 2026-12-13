package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.*;
import net.minecraft.util.Mth;

/** 双座车以座位编号同步乘员，驾驶权不依赖原版乘客列表的顺序。 */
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
    private String savedRight;
    private final Powertrain drive=new Powertrain();
    private final InterpolationHandler interpolation=new InterpolationHandler(this,3);
    public final float[] opening=new float[4];
    final CarPose pose=new CarPose();
    final Cabin cabin=new Cabin();
    CircuitHeat.Run run;
    String owner="";
    private int exited=-1;
    private final CarMotion motion=new CarMotion();
    /** 由注册表创建未部署车辆，位置由生成方决定。 */
    public Car(EntityType<? extends Car> type,Level level){super(type,level);}
    /** 初始化两侧空座、关闭的盖板、灯光和车窗，车辆保持静止。 */
    protected void defineSynchedData(SynchedEntityData.Builder b){
        b.define(DRIVER,-1).define(RIGHT,-1).define(PARTS,0).define(COLOR,0).define(SPEED,0f).define(STEER,0f).define(KIT,0).define(SLIP,0f);
        b.define(CONTROLS,0);
    }
    /** 读取服务端批准的配件组合，供物理、仪表和三维模型使用。 */
    Tune tune(){return Tune.load(entityData.get(KIT));}
    /** 仅由服务端在部署、读档和停车改装时调用。 */
    void tune(Tune kit){entityData.set(KIT,kit.bits());}
    /** 返回车头与实际行驶方向的有符号夹角，单位为度。 */
    float slip(){return entityData.get(SLIP);}
    /** 读取车身颜色索引，供模型批次选择车漆。 */
    public int paint(){return entityData.get(COLOR);}
    /** 限制存档或网络输入的车漆编号到模型提供的六种颜色。 */
    void paint(int value){entityData.set(COLOR,Mth.clamp(value,0,5));}
    /** 每刻的有符号前进距离，负值表示倒车。 */
    public float speed(){return entityData.get(SPEED);}
    /** 前轮转向比例，左负右正。 */
    public float steer(){return entityData.get(STEER);}
    /** 停稳阈值用于交互与下车权限判断。 */
    public boolean moving(){return Math.abs(speed())>.001f;}
    /** 返回指定侧的实体编号，空座返回负一。 */
    public int seat(int i){return entityData.get(i==0?DRIVER:RIGHT);}
    /** 检查指定部件的目标开合状态，依次为左右门、前盖、尾盖。 */
    public boolean open(int i){return (entityData.get(PARTS)&(1<<i))!=0;}
    /** 修改单一部件的目标状态并播放对应机械声。 */
    void toggle(int i){
        entityData.set(PARTS,entityData.get(PARTS)^(1<<i));
        CarAudio.play(this,open(i)?"open":"close",1f);
    }
    /** 仅允许从已打开的车门进入空座，失败时撤回预留。 */
    void board(ServerPlayer p,int i){
        if(!open(i)||opening[i]<.8f||seat(i)!=-1||p.isPassenger())return;
        var key=i==0?DRIVER:RIGHT;
        entityData.set(key,p.getId());
        if(!p.startRiding(this)){entityData.set(key,-1);return;}
        p.setYRot(getYRot());p.setYBodyRot(getYRot());p.setYHeadRot(getYRot());
        toggle(i);
        if(i==0)CarAudio.play(this,"start",1f);
    }
    /** 乘坐请求需有本车服务端预留的座位。 */
    protected boolean canAddPassenger(Entity e){return seat(0)==e.getId()||seat(1)==e.getId();}
    /** 原版载入 RootVehicle 会跳过 board 强制挂载玩家。只为读档时实际挂载的玩家重建座位，旧档缺少侧别时回到主驾。 */
    @Override protected void addPassenger(Entity e){
        super.addPassenger(e);
        if(savedRight==null||!(e instanceof ServerPlayer))return;
        if(seat(0)<0&&seat(1)<0)entityData.set(savedRight.equals(e.getStringUUID())?RIGHT:DRIVER,e.getId());
        savedRight=null;
    }
    /** 离座清理对应座位、驾驶计时与本人的音源，保留另一人的驾驶权限。 */
    protected void removePassenger(Entity e){
        super.removePassenger(e);
        if(!level().isClientSide()&&(seat(0)==e.getId()||seat(1)==e.getId())){
            exited=seat(0)==e.getId()?0:1;
            entityData.set(exited==0?DRIVER:RIGHT,-1);
            if(exited==0&&run!=null){run.leave();run=null;}
            cabin.depart(this,e.getId());
        }
    }
    /** 把模型局部坐标转到世界方向，模型的负 Z 为前进方向。 */
    public static Vec3 offset(double x,double y,double z,float yaw){
        return new Vec3(-x,y,-z).scale(SCALE).yRot(-yaw*Mth.DEG_TO_RAD);
    }
    /** 两侧座垫中心间距按模型同比例放大，原版玩家具有 0.6 格的乘骑锚点。 */
    protected Vec3 getPassengerAttachmentPoint(Entity p,EntityDimensions d,float partial){
        return offset(seat(1)==p.getId()?.406:-.406,.39,.18,getYRot());
    }
    /** 优先从本侧平地离开，再尝试另一侧和前后位置，排除墙体及无支撑点。 */
    public Vec3 getDismountLocationForPassenger(LivingEntity e){
        for(int sign:new int[]{exited==1?1:-1,exited==1?-1:1})
            for(double x:new double[]{1.45,1.8,2.2,2.7,3.2})for(double z:new double[]{0,.8,-.8,1.6,-1.6})for(int y:new int[]{0,1,-1}){
                Vec3 pos=position().add(offset(sign*x,0,z,getYRot())).add(0,y,0);
                AABB box=e.getDimensions(Pose.STANDING).makeBoundingBox(pos);
                if(level().noCollision(e,box)&&!level().noBlockCollision(e,box.move(0,-.1,0)))return pos;
            }
        return super.getDismountLocationForPassenger(e);
    }
    /** 外包围盒沿车身航向更新，覆盖车头和尾部。 */
    protected AABB makeBoundingBox(Vec3 pos){
        return CarBox.at(pos,getYRot());
    }
    /** 专用射线负责点选，避免原版用斜向包围盒拦住空角后的方块。 */
    public boolean isPickable(){return false;}
    /** 同车乘员不与自己的车辆碰撞。 */
    public boolean canBeCollidedWith(Entity other){return isAlive()&&(other==null||!isPassengerOfSameVehicle(other));}
    /** 普通伤害不能绕过回收器的权限判断。 */
    public boolean hurtServer(ServerLevel l,DamageSource source,float amount){return false;}
    /** 客户端平滑过渡服务端发送的位置与角度。 */
    public InterpolationHandler getInterpolation(){return interpolation;}
    /** 服务端在停车早退前推进电窗、回正检测和制动灯。倒车时反向踩油门也会制动，滑行不会点亮高位灯。 */
    public void tick(){
        super.tick();
        if(level().isClientSide())pose.remember(opening);
        for(int i=0;i<4;i++)opening[i]=Mth.clamp(opening[i]+(open(i)?.085f:-.085f),0,1);
        if(level().isClientSide()){interpolation.interpolate();pose.update(this);return;}
        cabin.tick(this);
        ServerPlayer driver=level().getEntity(seat(0)) instanceof ServerPlayer p&&p.getVehicle()==this?p:null;
        boolean waiting=run!=null&&run.update(this,driver);
        var input=driver!=null?driver.getLastClientInput():net.minecraft.world.entity.player.Input.EMPTY;
        int throttle=(input.forward()?1:0)-(input.backward()?1:0);
        int wheel=(input.right()?1:0)-(input.left()?1:0);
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
    /** 只记录副驾稳定身份以区分单人原座，主驾驶回退兼容旧档。车辆设置与灯窗一起保存，不保存运行时编号。 */
    protected void addAdditionalSaveData(ValueOutput o){
        o.putInt("Tuning",tune().bits());o.putString("Owner",owner);o.putInt("Paint",paint());o.putInt("Panels",entityData.get(PARTS));
        for(var p:getPassengers())if(p.getId()==seat(1))o.putString("RightRider",p.getStringUUID());
        controls.save(o);
    }
    /** 读取车身和灯窗设置，保留原乘客侧别供原版紧接着恢复骑乘，不提前占座。 */
    protected void readAdditionalSaveData(ValueInput i){
        tune(Tune.load(i.getIntOr("Tuning",0)));owner=i.getStringOr("Owner","");paint(i.getIntOr("Paint",0));entityData.set(PARTS,i.getIntOr("Panels",0)&15);
        savedRight=i.getStringOr("RightRider","");
        controls.load(i);
    }
}
