package top.nanhaiblog.slcatcityfacilities.vehicle.mixin;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.nanhaiblog.slcatcityfacilities.vehicle.RoadLights;

/** 复用本帧模型的实际姿态，不再调用实体渲染器或触发第二轮动画、粒子与渲染事件。 */
@Mixin(ModelFeatureRenderer.class)
abstract class LampModelMixin {
    /** 主模型完成后立即读取仍然有效的骨骼变换。只在车灯采集期间接收光束中的实体。 */
    @Inject(method="renderModel",at=@At("TAIL"))
    private void slcatCastShadow(SubmitNodeStorage.ModelSubmit<?> submit,RenderType type,VertexConsumer vertices,
                                 OutlineBufferSource outline,MultiBufferSource.BufferSource extra,CallbackInfo ci){
        RoadLights.capture(submit);
    }
}
