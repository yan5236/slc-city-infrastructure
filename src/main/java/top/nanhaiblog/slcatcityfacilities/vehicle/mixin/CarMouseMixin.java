package top.nanhaiblog.slcatcityfacilities.vehicle.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import top.nanhaiblog.slcatcityfacilities.vehicle.CarClient;

@Mixin(net.minecraft.client.MouseHandler.class)
abstract class CarMouseMixin {
    /** 乘车时仅拦截世界内的滚轮选格，不影响曲库或普通玩家。 */
    @Inject(method="onScroll",at=@At("HEAD"),cancellable=true)
    private void slcatScroll(CallbackInfo ci){
        if(Minecraft.getInstance().screen==null&&CarClient.seated())ci.cancel();
    }
}
