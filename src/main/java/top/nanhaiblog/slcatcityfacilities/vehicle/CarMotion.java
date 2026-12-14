package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.*;

/** 车辆按朝向扫过真实方块碰撞形状，不把外接盒交给原版长方体移动解算。 */
final class CarMotion {
    private final Map<Integer,Integer> cooldown=new HashMap<>();
    private int nextCrash;
    private static final double EPS=1e-5;

    /** 收集本刻扫过的方块实际形状和附近车辆截面。忽略空气、草丛等无碰撞方块。 */
    private static List<AABB> obstacles(Car car,AABB area){
        var level=car.level();
        var boxes=new ArrayList<AABB>();
        for(var shape:level.getBlockCollisions(car,area))boxes.addAll(shape.toAabbs());
        for(Car other:level.getEntitiesOfClass(Car.class,area,c->c!=car)){
            if(other.getBoundingBox() instanceof CarBox body)
                for(var part:body.slices())if(part.bounds().intersects(area))boxes.add(part.bounds());
        }
        return boxes;
    }
    /** 部署使用与驾驶相同的车身轮廓，斜角附近的方块和玩家不会误挡生成。 */
    static boolean fits(Car car){
        CarBox body=CarBox.at(car.spec(),car.position(),car.getYRot());
        if(!car.level().getWorldBorder().isWithinBounds(body))return false;
        for(var box:obstacles(car,body))if(body.touches(box))return false;
        return car.level().getEntities(car,body,e->!(e instanceof Car)&&e.isPickable()&&body.touches(e.getBoundingBox())).isEmpty();
    }
    /** 返回排除重叠需要的最小上升高度。超过一格或者头部受阻时不可通过。 */
    private static double rise(CarBox body,List<AABB> boxes){
        double result=0;
        for(var box:boxes)if(body.touches(box)){
            result=Math.max(result,box.maxY-body.minY);
            if(result>1+EPS)break;
        }
        return result;
    }
    /** 单次平移或旋转的候选位置。先检查原高度，跨台阶时再检查抬升全过程和车顶净空。 */
    private static CarBox attempt(Car car,CarBox from,Vec3 to,float yaw,List<AABB> boxes,boolean step){
        var next=CarBox.at(car.spec(),to,yaw);
        if(!car.level().getWorldBorder().isWithinBounds(next))return null;
        double up=rise(next,boxes);
        if(up==0)return next;
        if(!step||up>1+EPS)return null;
        var raised=CarBox.at(car.spec(),to.add(0,up,0),yaw);
        if(rise(raised,boxes)>0||rise(CarBox.at(car.spec(),from.center.add(0,up,0),car.getYRot()),boxes)>0)return null;
        return raised;
    }
    /** 分段处理重力，车底触地时精确贴合支撑面，不因外接盒的一角悬停在空中。 */
    private static CarBox descend(CarBox body,float yaw,double distance,List<AABB> boxes){
        int count=Math.max(1,(int)Math.ceil(distance/.2));
        for(int i=0;i<count;i++){
            var next=CarBox.at(body.spec,body.center.add(0,-distance/count,0),yaw);
            double lift=rise(next,boxes);
            if(lift>0)return lift>distance/count+EPS?body:CarBox.at(body.spec,next.center.add(0,lift,0),yaw);
            body=next;
        }
        return body;
    }
    /** 按车头角检查车身，按车头角减侧滑角推进，每步限制平移与车角弧长，接墙时允许沿墙滑动，硬碰撞仅播一次声音。 */
    float advance(Car car,float speed,float yawChange,float slip,ServerPlayer driver){
        var level=(ServerLevel)car.level();
        float angle=car.getYRot();
        var body=CarBox.at(car.spec(),car.position(),angle);
        double fall=Math.min(3,Math.max(0,-car.getDeltaMovement().y)+.08);
        var area=body.inflate(Math.abs(speed)+.85,0,Math.abs(speed)+.85).expandTowards(0,-fall-.05,0).expandTowards(0,1.05,0);
        var boxes=obstacles(car,area);
        cooldown.values().removeIf(until->until<=car.tickCount);
        boolean grounded=rise(CarBox.at(car.spec(),body.center.add(0,-.025,0),angle),boxes)>0;
        var people=speed==0?List.<LivingEntity>of():level.getEntitiesOfClass(LivingEntity.class,area,
            e->e.isAlive()&&!e.isSpectator()&&!car.isPassengerOfSameVehicle(e)&&!(e instanceof net.minecraft.world.entity.decoration.ArmorStand));
        int steps=Math.max(1,(int)Math.ceil((Math.abs(speed)+Math.abs(yawChange)*.07)/.14));
        float rotation=yawChange/steps;
        boolean blocked=false;
        Vec3 start=body.center;
        for(int i=0;i<steps&&speed!=0;i++){
            float yaw=angle+rotation;
            var delta=Car.offset(0,0,-speed/(Car.SCALE*steps),yaw-slip);
            boolean canStep=grounded&&body.minY<=start.y+EPS;
            var next=attempt(car,body,body.center.add(delta),yaw,boxes,canStep);
            if(next==null&&rotation!=0){
                yaw=angle;
                delta=Car.offset(0,0,-speed/(Car.SCALE*steps),yaw-slip);
                next=attempt(car,body,body.center.add(delta),yaw,boxes,canStep);
            }
            if(next==null){
                Vec3 slide=Math.abs(delta.x)>Math.abs(delta.z)?new Vec3(delta.x,0,0):new Vec3(0,0,delta.z);
                if(slide.lengthSqr()>.65*delta.lengthSqr())
                    next=attempt(car,body,body.center.add(slide),angle,boxes,canStep);
                yaw=angle;
            }
            if(next==null){blocked=true;break;}
            angle=yaw;
            for(var target:people)if(next.touches(target.getBoundingBox())&&!cooldown.containsKey(target.getId()))
                impact(car,driver,target,speed,next.center.subtract(body.center).multiply(1,0,1).normalize());
            body=next;
        }
        var settled=descend(body,angle,fall,boxes);
        boolean floor=settled.minY>body.minY-fall+EPS;
        Vec3 movement=settled.center.subtract(start);
        car.setYRot(angle);
        if(!settled.center.equals(start)||angle!=car.yRotO)car.setPos(settled.center);
        car.setOnGround(floor);
        car.setDeltaMovement(movement.x,floor?0:-fall,movement.z);
        if(blocked&&Math.abs(speed)>.075f&&car.tickCount>=nextCrash){
            CarAudio.play(car,"crash",.84f+Math.min(.32f,Math.abs(speed)*.21f));
            nextCrash=car.tickCount+14;
        }
        return blocked?0:Math.copySign((float)movement.horizontalDistance(),speed);
    }
    /** 旧版仅提供分量形式的击退接口，各版本共用同一个方向与速度结果。 */
    private static void push(LivingEntity target,Vec3 delta){target.push(delta.x,delta.y,delta.z);}
    /** 先检查驾驶权、PvP 和队伍友伤，再结算撞击。免伤或被事件取消的目标不追加击飞。 */
    void impact(Car car,ServerPlayer driver,LivingEntity target,float speed,Vec3 direction){
        if(driver==null||car.isPassengerOfSameVehicle(target)||!target.isAlive()||target.isSpectator())return;
        if(target instanceof Player player&&(player.isCreative()||!driver.canHarmPlayer(player)||!player.canHarmPlayer(driver)))return;
        float v=Math.abs(speed);
        var level=(ServerLevel)car.level();
        if(v<.14f){
            push(target,direction.scale(.13));
        }else{
            var source=level.damageSources().playerAttack(driver);
            float damage=Math.min(16,1+v*8);
            //? if >=1.21.11 {
            if(!target.hurtServer(level,source,damage))return;
            //?} else {
            /*if(!target.hurt(source,damage))return;
            *///?}
            push(target,direction.scale(.4+v*.92).add(0,.23+v*.36,0));
        }
        target.hurtMarked=true;
        cooldown.put(target.getId(),car.tickCount+14);
    }
}
