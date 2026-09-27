package top.nanhaiblog.slcatcityfacilities.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
//? if >=1.21.11 {
import net.minecraft.client.renderer.SubmitNodeCollector;
//?}
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
//? if >=1.21.11 {
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
//?}
//? if >=1.21.11 {
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
//?}
//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderTypes;
//?}
//? if >=1.21.11 {
import net.minecraft.client.renderer.state.CameraRenderState;
//?}
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.block.PedestrianBlock;
import top.nanhaiblog.slcatcityfacilities.block.MountedSignalBlock;
import top.nanhaiblog.slcatcityfacilities.block.SignalBlock;
import top.nanhaiblog.slcatcityfacilities.block.SignalPhase;
import top.nanhaiblog.slcatcityfacilities.control.SignalEntity;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficItems;

/** 在中间灯面固定显示原数码纹理，并在手持连接仪时显示所属控制柜连线。 */
//? if >=1.21.11 {
public final class SignalDisplayRenderer implements BlockEntityRenderer<SignalEntity, SignalDisplayRenderer.State> {
//?} else {
/*public final class SignalDisplayRenderer implements BlockEntityRenderer<SignalEntity> {
*///?}
    /** 渲染快照只保存所需值，不在提交阶段读取世界。 */
    //? if >=1.21.11 {
    public static final class State extends BlockEntityRenderState {
    //?} else {
    /*public static final class State {
        BlockPos blockPos;
    *///?}
        net.minecraft.world.level.block.state.BlockState signalState;
        int digit;
        float pedestrianY;
        SignalPhase phase = SignalPhase.OFF;
        BlockPos controller;
        /** 原生渲染器要求可创建独立快照。 */
        public State() {}
    }
    /** 无需额外模型或字体，数字复用已有贴图。 */
    public SignalDisplayRenderer(BlockEntityRendererProvider.Context context) {}
    /** 创建独立渲染快照。 */
    //? if >=1.21.11
    @Override
    public State createRenderState() { return new State(); }
    /** 提取已同步显示值，仅横竖机动车灯且最后九秒时绘制内嵌数字。 */
    //? if >=1.21.11 {
    @Override
    public void extractRenderState(SignalEntity signal, State state, float partialTick, Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(signal, state, partialTick, cameraPosition, breakProgress);
        extractSignal(signal, state);
    }
    //?} else {
    /*// 旧版直接绘制也先创建相同快照，再运行同一几何算法。
    @Override
    public void render(SignalEntity signal, float partialTick, PoseStack poses,
            net.minecraft.client.renderer.MultiBufferSource buffers, int light, int overlay) {
        State state = createRenderState();
        state.blockPos = signal.getBlockPos();
        extractSignal(signal, state);
        submitSignal(state, poses, (stack, type, draw) -> draw.accept(stack.last(), buffers.getBuffer(type)));
    }
    *///?}
    /** 同步字段只在提取阶段读取，两个渲染后端复用完全相同的显示判断。 */
    private static void extractSignal(SignalEntity signal, State state) {
        state.signalState = signal.getBlockState();
        state.digit = 0;
        state.pedestrianY = 0;
        state.phase = signal.active();
        if (state.signalState.getBlock() instanceof SignalBlock && (signal.flags() & 1) != 0
                && signal.controller() != null && signal.seconds() >= 1 && signal.seconds() <= 9
                && state.signalState.getValue(SignalBlock.PHASE) != SignalPhase.OFF
                && (state.phase == SignalPhase.RED || state.phase == SignalPhase.GREEN)) state.digit = signal.seconds();
        if (state.signalState.getBlock() instanceof PedestrianBlock pedestrian && pedestrian.countdownY() > 0
                && signal.controller() != null && signal.seconds() > 0
                && state.signalState.getValue(PedestrianBlock.PHASE) != SignalPhase.OFF
                && (state.phase == SignalPhase.RED || state.phase == SignalPhase.GREEN)) {
            state.digit = Math.min(99, signal.seconds());
            state.pedestrianY = pedestrian.countdownY();
        }
        var player = Minecraft.getInstance().player;
        state.controller = player != null && (player.getMainHandItem().is(TrafficItems.SIGNAL_LINKER.get())
                || player.getOffhandItem().is(TrafficItems.SIGNAL_LINKER.get())) ? signal.controller() : null;
    }
    /** 分别提交世界连线与灯面数字，两者都遵守原生深度测试。 */
    //? if >=1.21.11 {
    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        submitSignal(state, poses, (stack, type, draw) ->
                collector.submitCustomGeometry(stack, type, (pose, consumer) -> draw.accept(pose, consumer)));
    }
    //?}
    /** 共用数字和连线几何，仅提交方式由当前版本提供。 */
    private static void submitSignal(State state, PoseStack poses, SignalGeometrySink collector) {
        if (state.controller != null) submitLink(state, poses, collector);
        if (state.digit == 0) return;
        poses.pushPose();
        poses.translate(0.5, 0.5, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(180 - state.signalState.getValue(FacilityBlock.FACING).toYRot()));
        var mount = state.signalState.getValue(MountedSignalBlock.MOUNT);
        poses.translate(-0.5 + mount.lateralOffset(), -0.5, -0.5 + mount.blockOffset());
        if (state.pedestrianY > 0) {
            submitPedestrianDigits(state, poses, collector);
            poses.popPose();
            return;
        }
        // 复用内嵌倒计时源模型的 digit_0：中心 (8,8)，宽 2.4、高 3.9；红绿状态只改变颜色。
        float x = 8F / 16;
        float y = 8F / 16;
        float halfWidth = 1.2F / 16;
        float halfHeight = 1.95F / 16;
        // 内嵌数字仅显示彩色笔画，透明区域露出原来的圆形灯盘。
        Identifier texture = top.nanhaiblog.slcatcityfacilities.compat.Ids.of("slcatcityfacilities", "textures/block/embedded_digit_" + state.phase.getSerializedName() + "_" + state.digit + ".png");
        collector.submitCustomGeometry(poses, SignalDigitRenderType.forTexture(texture), (pose, consumer) -> {
            // 灯面朝北时，玩家正面视角的左侧是模型正 X，U 必须从正 X 向负 X 增长。
            vertex(pose, consumer, x - halfWidth, y + halfHeight, 1, 0);
            vertex(pose, consumer, x + halfWidth, y + halfHeight, 0, 0);
            vertex(pose, consumer, x + halfWidth, y - halfHeight, 0, 1);
            vertex(pose, consumer, x - halfWidth, y - halfHeight, 1, 1);
        });
        poses.popPose();
    }
    /** 在人行灯独立窗口绘制十位和个位，坐标沿用两款源模型；正面左侧为正 X。 */
    private static void submitPedestrianDigits(State state, PoseStack poses, SignalGeometrySink collector) {
        for (int index = 0; index < 2; index++) {
            int digit = index == 0 ? state.digit / 10 : state.digit % 10;
            float x = (index == 0 ? 9.025F : 6.975F) / 16;
            float y = state.pedestrianY / 16;
            float halfWidth = 0.995F / 16;
            float halfHeight = 1.7F / 16;
            Identifier texture = top.nanhaiblog.slcatcityfacilities.compat.Ids.of("slcatcityfacilities", "textures/block/digit_" + state.phase.getSerializedName() + "_" + digit + ".png");
            collector.submitCustomGeometry(poses, SignalDigitRenderType.forTexture(texture), (pose, consumer) -> {
                vertex(pose, consumer, x - halfWidth, y + halfHeight, 1, 0, 5.51F);
                vertex(pose, consumer, x + halfWidth, y + halfHeight, 0, 0, 5.51F);
                vertex(pose, consumer, x + halfWidth, y - halfHeight, 0, 1, 5.51F);
                vertex(pose, consumer, x - halfWidth, y - halfHeight, 1, 1, 5.51F);
            });
        }
    }
    /** 数字前表面沿用源模型深度 5.55，位于中间灯面前方，使用满亮度防止夜间无法辨认，并关闭实体受伤颜色叠加。 */
    private static void vertex(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float u, float v) {
        vertex(pose, consumer, x, y, u, v, 5.55F);
    }
    /** 按模型单位指定前表面深度，人行数字略前移以避免与熄灭底图重叠闪烁。 */
    private static void vertex(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float u, float v, float depth) {
        //? if >=1.21.1 {
        consumer.addVertex(pose, x, y, depth / 16).setColor(0xFFFFFFFF).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(net.minecraft.client.renderer.LightTexture.FULL_BRIGHT).setNormal(pose, 0, 0, -1);
        //?} else {
        /*consumer.vertex(pose.pose(), x, y, depth / 16).color(0xFFFFFFFF).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(net.minecraft.client.renderer.LightTexture.FULL_BRIGHT)
                .normal(pose.normal(), 0, 0, -1).endVertex();
        *///?}
    }
    /** 绘制灯体实际安装中心到柜体中部的连线，不扫描其他设备。 */
    private static void submitLink(State state, PoseStack poses, SignalGeometrySink collector) {
        var facing = state.signalState.getValue(FacilityBlock.FACING);
        double mount = state.signalState.getValue(MountedSignalBlock.MOUNT).blockOffset();
        double lateral = state.signalState.getValue(MountedSignalBlock.MOUNT).lateralOffset();
        var right = facing.getClockWise();
        float x = (float) (0.5 - facing.getStepX() * mount + right.getStepX() * lateral);
        float z = (float) (0.5 - facing.getStepZ() * mount + right.getStepZ() * lateral);
        float dx = state.controller.getX() - state.blockPos.getX() + 0.5F;
        float dy = state.controller.getY() - state.blockPos.getY() + 0.9F;
        float dz = state.controller.getZ() - state.blockPos.getZ() + 0.5F;
        submitLink(poses, collector, x, .5F, z, dx, dy, dz);
    }
    /** 复用原生连线材质绘制两个局部世界端点；供信号灯和停车识别器共享，不旋转端点。 */
    static void submitLink(PoseStack poses, SignalGeometrySink collector, float x, float y, float z, float dx, float dy, float dz) {
        if(x==dx && y==dy && z==dz)return;
        Vector3f direction = new Vector3f(dx - x, dy - y, dz - z).normalize();
        collector.submitCustomGeometry(poses, RenderTypes.lines(), (pose, consumer) -> {
            lineVertex(pose, consumer, x, y, z, direction);
            lineVertex(pose, consumer, dx, dy, dz, direction);
        });
    }
    /** 版本边界只转换顶点提交格式，连线颜色、法线和位置不变。 */
    private static void lineVertex(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, Vector3f direction) {
        //? if >=1.21.1 {
        consumer.addVertex(pose, x, y, z).setColor(0xFF45D9FF).setNormal(pose, direction.x(), direction.y(), direction.z())
                //? if >=1.21.11
                .setLineWidth(2)
                ;
        //?} else {
        /*consumer.vertex(pose.pose(), x, y, z).color(0xFF45D9FF)
                .normal(pose.normal(), direction.x(), direction.y(), direction.z()).endVertex();
        *///?}
    }
    /** 连线可能跨越视锥边界，因此允许灯体离屏时提交；仍受观察距离限制。 */
    @Override
    //? if >=1.21.11 {
    public boolean shouldRenderOffScreen() { return true; }
    //?} else {
    /*public boolean shouldRenderOffScreen(SignalEntity signal) { return true; }
    *///?}
    /** 与连接上限一致，远处未加载设备不强制渲染或加载。 */
    @Override
    public int getViewDistance() { return 128; }
}
