package top.nanhaiblog.slcatcityfacilities.vehicle.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import top.nanhaiblog.slcatcityfacilities.vehicle.CarClient;

@Mixin(net.minecraft.client.renderer.GameRenderer.class)
abstract class CarHandMixin {
    /** 乘车只跳过手部渲染，不修改玩家手中实际物品。 */
    @Inject(method="renderItemInHand",at=@At("HEAD"),cancellable=true)
    private void slcatHands(CallbackInfo ci){if(CarClient.seated())ci.cancel();}
}
