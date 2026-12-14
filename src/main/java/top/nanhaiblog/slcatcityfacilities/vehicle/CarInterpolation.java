//? if <1.21.11 {
/*package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

// 旧客户端追赶服务端位置，保持与现代实体相同的三刻插值和最短角度旋转。
final class CarInterpolation {
    private final Car car;
    private Vec3 end;
    private float yaw,pitch;
    private int remaining;

    // 每个插值器只绑定一个客户端实体，卸载后不会保留在全局表。
    CarInterpolation(Car car){this.car=car;}

    // 保存最新目标，直接传送时立即到达，普通移动最多摊到三刻。
    void target(double x,double y,double z,float yaw,float pitch,int steps){
        end=new Vec3(x,y,z);
        this.yaw=yaw;this.pitch=pitch;
        remaining=Mth.clamp(steps,1,3);
        if(steps<=0)interpolate();
    }

    // 每刻用剩余距离除以剩余刻数，先更新航向，确保旋转碰撞盒也随之刷新。
    void interpolate(){
        if(remaining==0)return;
        car.setYRot(car.getYRot()+Mth.wrapDegrees(yaw-car.getYRot())/remaining);
        car.setXRot(Mth.lerp(1f/remaining,car.getXRot(),pitch));
        car.setPos(car.position().lerp(end,1d/remaining--));
    }
}
*///?}
