package top.nanhaiblog.slcatcityfacilities.vehicle.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import top.nanhaiblog.slcatcityfacilities.vehicle.CarClient;

@Mixin(net.minecraft.client.Camera.class)
abstract class CarCameraMixin {
    /** 在原生防穿墙检测前调整追车距离，保留非车辆相机参数。 */
    @ModifyVariable(method="getMaxZoom",at=@At("HEAD"),argsOnly=true,ordinal=0)
    //? if >=1.21.1 {
    private float slcatDistance(float distance){return CarClient.distance(distance);}
    //?} else {
    /*private double slcatDistance(double distance){return CarClient.seated()?CarClient.distance((float)distance):distance;}
    *///?}

    /** 相机的矿车与普通实体分支分别设置旋转；只在车辆后视模式叠加俯角。 */
    //? if >=26.1 {
    /*@ModifyArg(method="alignWithEntity",at=@At(value="INVOKE",target="Lnet/minecraft/client/Camera;setRotation(FF)V"),index=1)
    *///?} else {
    @ModifyArg(method="setup",at=@At(value="INVOKE",target="Lnet/minecraft/client/Camera;setRotation(FF)V"),index=1)
    //?}
    private float slcatPitch(float pitch){return CarClient.pitch(pitch);}
}
