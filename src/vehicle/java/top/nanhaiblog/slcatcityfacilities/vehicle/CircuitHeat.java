package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** 任意地图的一圈计时赛，车手主动报名。只在参赛车辆上保留本场起点和计时，不依赖赛道文件或全局玩家引用。 */
final class CircuitHeat {
    private static final int WAIT=120;
    private final Vec3 line,forward;
    final long start;
    private int entrants,finishers;

    /** 以发起车停靠位置为计时线中心，正向为车头朝向，六秒后统一放行。 */
    private CircuitHeat(Car car){
        line=car.position();
        forward=Car.offset(0,0,-1,car.getYRot()).normalize();
        start=car.level().getGameTime()+WAIT;
    }

    /** 再按取消自己的报名；同向停在邻近位置可加入同一倒计时，否则开新场。 */
    static void toggle(ServerPlayer player){
        if(!player.isAlive()||player.isSpectator()||!(player.getVehicle() instanceof Car car)||car.seat(0)!=player.getId())return;
        if(car.run!=null){
            car.run.leave();car.run=null;Workshop.info(player,"已退出计时赛");return;
        }
        if(car.moving()||!car.onGround()){Workshop.info(player,"请在起跑线停稳后报名");return;}
        CircuitHeat heat=null;
        for(Car other:car.level().getEntitiesOfClass(Car.class,car.getBoundingBox().inflate(26))){
            if(other.run==null)continue;
            var h=other.run.heat;
            if(h.start>car.level().getGameTime()&&h.line.distanceToSqr(car.position())<=24*24
                &&Math.abs(h.line.y-car.getY())<3&&h.forward.dot(Car.offset(0,0,-1,car.getYRot()).normalize())>.866){
                heat=h;break;
            }
        }
        if(heat==null)heat=new CircuitHeat(car);
        car.run=new Run(heat,car);
    }

    /** 单车进度，退出或换驾驶员时清空。前后两次投影异号才可能越线，不能停车反复计次。 */
    static final class Run {
        final CircuitHeat heat;
        private double previous,distance;
        private boolean away;

        /** 从当前相对位置开始跟踪，首排和后排使用相同的发车时刻。 */
        private Run(CircuitHeat heat,Car car){
            this.heat=heat;heat.entrants++;
            previous=car.position().subtract(heat.line).dot(heat.forward);
        }

        /** 退赛时更新其他车手看到的报名人数，不保留玩家或车辆的强引用。 */
        void leave(){heat.entrants--;}

        /** 倒计时内锁止油门；离开百格并行驶至少 250 格后，同向跨回虚拟起点线才记录圈速和顺位。 */
        boolean update(Car car,ServerPlayer driver){
            long elapsed=car.level().getGameTime()-heat.start;
            if(driver==null||elapsed>36000){leave();car.run=null;return false;}
            if(elapsed<0){
                if(elapsed%10==0)Workshop.info(driver,"计时赛    /    "+heat.entrants+" 辆    /    "+((-elapsed+19)/20));
                return true;
            }
            var delta=car.position().subtract(heat.line);
            double along=delta.dot(heat.forward);
            distance+=Math.abs(car.speed());
            away|=delta.horizontalDistanceSqr()>10000;
            double lateral=delta.x*heat.forward.z-delta.z*heat.forward.x;
            if(away&&distance>=250&&previous<0&&along>=0&&Math.abs(lateral)<=25&&Math.abs(delta.y)<4&&car.speed()>0){
                int place=++heat.finishers;
                Workshop.info(driver,"冲线    P"+place+" / "+heat.entrants+"    "+time(elapsed));
                car.run=null;
            }else if(elapsed%5==0){
                Workshop.info(driver,elapsed<20?"GO !":"LAP  1 / 1     "+time(elapsed)+"     "+heat.entrants+" 辆");
            }
            previous=along;return false;
        }

        /** 以服务端游戏刻换算分、秒、百分秒，服务器暂停或降速时与物理模拟保持一致。 */
        private static String time(long t){return "%d:%02d.%02d".formatted(t/1200,t/20%60,t%20*5);}
    }
}
