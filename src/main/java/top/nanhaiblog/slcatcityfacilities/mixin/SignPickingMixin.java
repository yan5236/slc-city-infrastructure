package top.nanhaiblog.slcatcityfacilities.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.nanhaiblog.slcatcityfacilities.roadsign.SignPicking;

/** 原生视线查询结束后补充跨格标牌，客户端选择和服务端视线校验使用同一边界。 */
@Mixin(Entity.class)
public abstract class SignPickingMixin {
    /** 保留原生距离、液体选择与遮挡，仅用更近的标牌命中替换原结果。 */
    @Inject(method="pick",at=@At("RETURN"),cancellable=true)
    private void signPick(double distance,float partialTick,boolean fluids,CallbackInfoReturnable<HitResult> callback){
        var entity=(Entity)(Object)this;var eye=entity.getEyePosition(partialTick);
        if(callback.getReturnValue() instanceof BlockHitResult block)
            callback.setReturnValue(SignPicking.pick(entity.level(),eye,eye.add(entity.getViewVector(partialTick).scale(distance)),block));
    }
}
