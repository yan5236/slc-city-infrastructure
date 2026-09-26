package top.nanhaiblog.slcatcityfacilities.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.function.BiConsumer;
import net.minecraft.client.renderer.rendertype.RenderType;

/** 只隔离立即绘制与延迟提交，数字坐标、纹理和连线几何保持一份。 */
@FunctionalInterface
interface SignalGeometrySink {
    /** 在指定姿态与材质下提交同一组顶点；后端负责决定执行时机。 */
    void submitCustomGeometry(PoseStack poses, RenderType type, BiConsumer<PoseStack.Pose, VertexConsumer> draw);
}
