//? if >=1.21.11 {
package top.nanhaiblog.slcatcityfacilities.vehicle.mixin;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.nanhaiblog.slcatcityfacilities.vehicle.RoadLights;

/** 新版模型在独立提交阶段才绘制，按本帧状态关联原实体。 */
@Mixin(EntityRenderer.class)
abstract class LampStateMixin {
    /** 提取时只关联编号，不在渲染状态上长期保留世界引用。 */
    @Inject(method="extractRenderState",at=@At("TAIL"))
    private void slcatIdentify(Entity entity,EntityRenderState state,float t,CallbackInfo ci){RoadLights.remember(entity,state);}
}
//?}
