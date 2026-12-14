package top.nanhaiblog.slcatcityfacilities.vehicle.mixin;

import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.nanhaiblog.slcatcityfacilities.vehicle.Car;

/** 在两端原版主动下车判断处拦截，死亡、传送和实体移除仍可强制解除骑乘。 */
@Mixin(Player.class)
abstract class RiderMixin {
    /** 只阻止活着的乘员从行驶中的车主动离开，停车后恢复原版判断。 */
    @Inject(method="wantsToStopRiding",at=@At("HEAD"),cancellable=true)
    private void slcatMoving(CallbackInfoReturnable<Boolean> callback){
        var player=(Player)(Object)this;
        if(player.isAlive()&&player.getVehicle() instanceof Car car&&car.isAlive()&&car.moving())callback.setReturnValue(false);
    }
}
