package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraft.util.Mth;

/** 两端共用放置、视线及车身分区计算，客户端只请求动作。 */
public final class CarUse {
    public record Hit(Car car,int part,double distance){}
    /** 以玩家朝向前方五格的地面为轴心，未找到地面时返回空。 */
    public static Vec3 placement(Player p){
        Vec3 center=p.position().add(Car.offset(0,0,-3.45,p.getYRot()));
        var hit=p.level().clip(new ClipContext(center.add(0,1.5,0),center.add(0,-3,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        return hit.getType()==HitResult.Type.MISS?null:hit.getLocation();
    }
    /** 将射线转入车身空间并绕 R3 门轴反旋转，使用与渲染一致的缓动角度，避免门在转动时选中旧位置。 */
    public static Hit target(Player p){
        Vec3 eye=p.getEyePosition(),end=eye.add(p.getLookAngle().scale(p.entityInteractionRange()+1));
        end=p.level().clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getLocation();
        Hit near=null;
        for(Car c:p.level().getEntitiesOfClass(Car.class,new AABB(eye,end).inflate(1))){
            Vec3 a=local(c,eye),b=local(c,end);
            for(int i=0;i<2;i++){
                int side=i==0?-1:1;
                double amount=c.opening[i];
                double angle=amount*amount*(3-2*amount)*1.1*side;
                Vec3 hinge=new Vec3(side*.977,0,-.809);
                Vec3 u=a.subtract(hinge).yRot((float)-angle),v=b.subtract(hinge).yRot((float)-angle);
                near=check(near,c,i,new AABB(-.12,.21,0,.12,1.09,1.42),u,v);
                if(c.open(i))near=check(near,c,4+i,new AABB(side*.12,.22,-.35,side*.76,1.09,.57),a,b);
            }
            near=check(near,c,2,new AABB(-1,.11,-2.36,1,c.open(2)?1.7:.82,-.78),a,b);
            near=check(near,c,3,new AABB(-1,.11,.83,1,c.open(3)?1.95:.86,2.31),a,b);
            if(p.getMainHandItem().is(Vehicles.REMOVE.get())||p.getMainHandItem().is(Vehicles.TUNER.get()))near=check(near,c,6,new AABB(-1,.08,-2.35,1,1.25,2.3),a,b);
        }
        return near;
    }
    /** 将世界点逆旋转并去除缩放，得到原始模型米制坐标。 */
    private static Vec3 local(Car c,Vec3 v){
        return v.subtract(c.position()).yRot(c.getYRot()*Mth.DEG_TO_RAD).multiply(-1,1,-1).scale(1/Car.SCALE);
    }
    /** 在同一条射线上仅保留最靠近眼睛的部件。 */
    private static Hit check(Hit old,Car c,int part,AABB box,Vec3 a,Vec3 b){
        var point=box.clip(a,b);
        if(point.isEmpty())return old;
        double d=point.get().distanceToSqr(a);
        return old==null||old.distance()>d?new Hit(c,part,d):old;
    }
    /** 车主与管理员才能改装或回收，管理员代收时仍退给原车主。 */
    static boolean authorized(ServerPlayer p,Car car){
        return car.owner.equals(p.getStringUUID())||p.level().getServer().getPlayerList().isOp(p.nameAndId());
    }
    /** 新车和车库复用同一套放置检查，仅在实体确实加入世界时返回成功。 */
    static boolean deploy(ServerPlayer p,int paint,Tune kit){
        var pos=placement(p);
        if(pos==null)return false;
        Car c=new Car(Vehicles.CAR.get(),p.level());
        c.setYRot(p.getYRot());c.setPos(pos);c.paint(paint);c.owner=p.getStringUUID();c.tune(kit);
        return CarMotion.fits(c)&&p.level().addFreshEntity(c);
    }
    /** 计时赛单独验证驾驶权，其余操作由服务端重新判断手持工具、空间和所有权，拒绝行驶中开门与载人回收。 */
    public static void act(ServerPlayer p,int action){
        if(action==-2){CircuitHeat.toggle(p);return;}
        if(p.isPassenger()||p.isSpectator()||!p.isAlive())return;
        var held=p.getMainHandItem();
        if(action>=0&&action<6&&held.is(Vehicles.SPAWN.get())){
            if(!deploy(p,action,Tune.STOCK))Workshop.info(p,"请在前方留出完整车位");
            return;
        }
        if(action!=-1)return;
        Hit h=target(p);
        if(h==null||h.car.moving())return;
        Car c=h.car;
        if(held.is(Vehicles.REMOVE.get())){
            if(c.isVehicle()||!authorized(p,c))return;
            if(c.tune().bits()!=0){
                var pool=MotorPool.get(p);
                if(pool==null||!pool.store(c)){Workshop.info(p,"车库已满或不可用，车辆保留在原地");return;}
                Workshop.info(p,"已存入车主的「我的车辆」");
            }
            c.discard();
        }else if(held.is(Vehicles.TUNER.get())||held.is(Vehicles.SPAWN.get()))return;
        else if(h.part<4)c.toggle(h.part);
        else if(h.part<6)c.board(p,h.part-4);
    }
}
