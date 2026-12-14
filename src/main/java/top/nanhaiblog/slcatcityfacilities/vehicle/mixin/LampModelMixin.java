//? if >=1.21.11 {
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
//?} else {
/*package top.nanhaiblog.slcatcityfacilities.vehicle.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.nanhaiblog.slcatcityfacilities.vehicle.RoadLights;

@Mixin(LivingEntityRenderer.class)
abstract class LampModelMixin {
    @Shadow protected EntityModel<?> model;
    // 骨骼已摆好且矩阵尚未弹出，直接复用主模型绘制所用的位置。
    //? if >=1.21.1 {
    @Inject(method="render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",at=@At(value="INVOKE",target="Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
    //?} else {
    /^@Inject(method="render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",at=@At(value="INVOKE",target="Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V"))
    ^///?}
    private void slcatCastShadow(LivingEntity entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light,CallbackInfo ci){
        RoadLights.capture(entity.getId(),pose,model);
    }
}
*///?}
