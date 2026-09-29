package top.nanhaiblog.slcatcityfacilities.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
//? if >=1.21.11 {
import org.jspecify.annotations.Nullable;
//?}
import top.nanhaiblog.slcatcityfacilities.barrier.BarrierBlock;
import top.nanhaiblog.slcatcityfacilities.barrier.BarrierEntity;
import top.nanhaiblog.slcatcityfacilities.barrier.BarrierAssembly;
import top.nanhaiblog.slcatcityfacilities.compat.Ids;
//? if >=1.21.11 {
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
//?}

/** 原生方块实体渲染，只提交杆件；机箱由区块批量绘制，不增加 GeckoLib 依赖。 */
//? if >=1.21.11 {
@org.jspecify.annotations.NullMarked
//?}
@SuppressWarnings("CommentedOutCode") // Stonecutter 将旧版渲染入口保存为条件注释。
//? if >=1.21.11 {
public final class BarrierRenderer implements BlockEntityRenderer<BarrierEntity, BarrierRenderer.State> {
//?} else {
/*public final class BarrierRenderer implements BlockEntityRenderer<BarrierEntity> {
*///?}
    private final java.util.Map<BarrierAssembly, Mesh> meshes = new java.util.WeakHashMap<>();
    /** 一个状态快照不持有世界引用，延迟提交阶段只读取已提取的值。 */
    //? if >=1.21.11 {
    public static final class State extends BlockEntityRenderState {
    //?} else {
    /*public static final class State {
    *///?}
        //? if >=1.21.11 {
        @Nullable
        //?}
        Mesh mesh;
        Direction facing = Direction.NORTH;
        double progress;
        int light;
        /** 每个可见实例使用独立快照，几何缓存则在渲染器内共享。 */
        public State() {}
    }
    /** 渲染器按正在使用的杆链缓存顶点；弱键允许拆除或改装后的缓存回收。 */
    public BarrierRenderer(@SuppressWarnings("unused") BlockEntityRendererProvider.Context context) {}
    /** 为新版渲染管线创建快照。 */
    //? if >=1.21.11
    @Override
    public State createRenderState() { return new State(); }
    /** 从已同步的方块状态提取方向和连续姿态，渲染阶段不查询碰撞或遍历设施。 */
    private void extract(BarrierEntity gate, State state, float partialTick) {
        state.mesh = !gate.displayAssembly().bones.isEmpty() && (!(gate.getBlockState().getBlock() instanceof BarrierBlock) || gate.assembly().length > 0)
                ? meshes.computeIfAbsent(gate.displayAssembly(), Mesh::new) : null;
        state.facing = gate.armFacing();
        state.progress = state.mesh == null ? 0 : gate.progress(partialTick);
    }
    /** 新版提取阶段保留原生环境光和离屏判定数据。 */
    //? if >=1.21.11 {
    @Override
    public void extractRenderState(BarrierEntity gate, State state, float partialTick, Vec3 camera, @Nullable CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(gate, state, partialTick, camera, overlay);
        extract(gate, state, partialTick);
        state.light = state.lightCoords;
    }
    /** 新版只提交不可变顶点缓存及本帧快照，保持渲染线程边界。 */
    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        draw(state, poses, (stack, type, emit) -> collector.submitCustomGeometry(stack, type, emit::accept));
    }
    //?} else {
    /*// 旧版直接提交相同顶点，环境光由原生方块实体渲染入口提供。
    @Override
    public void render(BarrierEntity gate, float partialTick, PoseStack poses, net.minecraft.client.renderer.MultiBufferSource buffers, int light, int overlay) {
        State state = createRenderState();
        extract(gate, state, partialTick);
        state.light = light;
        draw(state, poses, (stack, type, emit) -> emit.accept(stack.last(), buffers.getBuffer(type)));
    }
    *///?}
    /** 杆面和原折臂五金各使用源纹理批次；静止读取缓存，运动时只插值顶点。 */
    private static void draw(State state, PoseStack poses, SignalGeometrySink sink) {
        if (state.mesh == null) return;
        poses.pushPose();
        poses.translate(.5, 0, .5);
        poses.mulPose(Axis.YP.rotationDegrees(180 - state.facing.toYRot()));
        for (int material = 0; material < 2; material++) {
            final float[][] frames = material == 0 ? state.mesh.vertices : state.mesh.metalVertices;
            if (frames[0].length == 0) continue;
            var texture = material == 0 ? state.mesh.texture : state.mesh.metalTexture;
        //? if >=26.1 {
        /*var type = RenderTypes.entityCutout(texture);
        *///?} else if >=1.21.11 {
        var type = RenderTypes.entityCutoutNoCull(texture);
        //?} else {
        /*var type = net.minecraft.client.renderer.RenderType.entityCutoutNoCull(texture);
        *///?}
        sink.submitCustomGeometry(poses, type, (pose, consumer) -> {
            int step = (int) state.progress;
            float blend = (float) (state.progress - step);
            float[] a = frames[step], b = frames[Math.min(40, step + 1)];
            for (int i = 0; i < a.length; i += 8) {
                float x = a[i] + (b[i] - a[i]) * blend, y = a[i + 1] + (b[i + 1] - a[i + 1]) * blend;
                float z = a[i + 2] + (b[i + 2] - a[i + 2]) * blend;
                float nx = a[i + 5] + (b[i + 5] - a[i + 5]) * blend;
                float ny = a[i + 6] + (b[i + 6] - a[i + 6]) * blend, nz = a[i + 7];
                vertex(pose, consumer, x, y, z, a[i + 3], a[i + 4], nx, ny, nz, state.light);
            }
        });
        }
        poses.popPose();
    }
    /** 只适配顶点格式版本差异，UV、光照、法线与几何在各目标保持一致。 */
    private static void vertex(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, float u, float v,
            float nx, float ny, float nz, int light) {
        //? if >=1.21.1 {
        consumer.addVertex(pose, x, y, z).setColor(0xFFFFFFFF).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        //?} else {
        /*consumer.vertex(pose.pose(), x, y, z).color(0xFFFFFFFF).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(pose.normal(), nx, ny, nz).endVertex();
        *///?}
    }
    /** 长杆可能在机箱离屏后仍可见，因此由固定观察距离限制提交，而不只裁剪机箱格。 */
    @Override
    //? if >=1.21.11 {
    public boolean shouldRenderOffScreen() { return true; }
    //?} else {
    /*public boolean shouldRenderOffScreen(BarrierEntity gate) { return true; }
    *///?}
    /** NeoForge 独立执行视锥裁剪；包围盒覆盖整根杆的运动范围及关节，包含插值姿态。 */
    //? if neoforge
    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(BarrierEntity gate) {
        double reach = gate.assembly().length + 2;
        return new net.minecraft.world.phys.AABB(gate.getBlockPos()).inflate(reach);
    }
    /** 可见范围包含实际杆长，玩家站在长杆末端时不会因离主机超过 64 格而突然看不见。 */
    @Override
    public boolean shouldRender(BarrierEntity gate, Vec3 camera) {
        return (gate.getBlockState().getBlock() instanceof BarrierBlock || gate.getBlockState().getBlock() instanceof top.nanhaiblog.slcatcityfacilities.barrier.BarrierHingeBlock)
                && Vec3.atCenterOf(gate.getBlockPos()).closerThan(camera, getViewDistance() + gate.assembly().length + 1);
    }
    /** 沿用原生设施可视距离，不要求远处区块加载或跨维度绘制。 */
    @Override
    public int getViewDistance() { return 64; }

    /** 为实际杆链缓存 41 档顶点，成本与本机杆数成正比，不枚举所有可能长度。 */
    private static final class Mesh {
        final Identifier texture;
        final Identifier metalTexture;
        final float[][] vertices;
        final float[][] metalVertices;
        /** 按原面 UV 和关节变换烘焙所有姿态，柜体排除在动态批次外。 */
        Mesh(BarrierAssembly geometry) {
            texture = Ids.of("slcatcityfacilities", "textures/block/straight_barrier.png");
            metalTexture = Ids.of("slcatcityfacilities", "textures/block/folding_barrier.png");
            vertices = bake(geometry,false);
            metalVertices = bake(geometry,true);
        }
        /** 分别烘焙两张原始源纹理，保留夹板细节；只提交外露端面，不制造共面接缝。 */
        private static float[][] bake(BarrierAssembly geometry, boolean metal) {
            int count = 0;
            for (var bone : geometry.bones) if (BarrierAssembly.metal(bone) == metal) for (var cube : bone.cubes())
                for (int face = 0; face < 6; face++) if (geometry.visibleFace(bone,cube,face)) count++;
            float[][] vertices = new float[41][];
            for (int step = 0; step <= 40; step++) {
                float[] output = vertices[step] = new float[count * 4 * 8];
                int index = 0;
                for (var bone : geometry.bones) if (BarrierAssembly.metal(bone) == metal) for (var cube : bone.cubes()) {
                    double x = cube.from().x, y = cube.from().y, z = cube.from().z;
                    double X = cube.to().x, Y = cube.to().y, Z = cube.to().z;
                    double[][][] faces = {
                        {{X,Y,z},{X,y,z},{x,y,z},{x,Y,z}}, {{X,Y,Z},{X,y,Z},{X,y,z},{X,Y,z}},
                        {{x,Y,Z},{x,y,Z},{X,y,Z},{X,Y,Z}}, {{x,Y,z},{x,y,z},{x,y,Z},{x,Y,Z}},
                        {{x,Y,z},{x,Y,Z},{X,Y,Z},{X,Y,z}}, {{x,y,Z},{x,y,z},{X,y,z},{X,y,Z}}};
                    for (int face = 0; face < 6; face++) {
                        if (!geometry.visibleFace(bone,cube,face)) continue;
                        Vec3[] points = new Vec3[4];
                        for (int v = 0; v < 4; v++) {
                            double[] p = faces[face][v];
                            points[v] = geometry.transform(bone, cube, new Vec3(p[0], p[1], p[2]), step).scale(1.0 / 16);
                        }
                        Vec3 normal = points[1].subtract(points[0]).cross(points[2].subtract(points[0])).normalize();
                        double[] uv = cube.uv()[face];
                        for (int v = 0; v < 4; v++) {
                            Vec3 p = points[v];
                            output[index++] = (float) p.x; output[index++] = (float) p.y; output[index++] = (float) p.z;
                            output[index++] = (float) uv[v < 2 ? 0 : 2]; output[index++] = (float) uv[v == 0 || v == 3 ? 1 : 3];
                            output[index++] = (float) normal.x; output[index++] = (float) normal.y; output[index++] = (float) normal.z;
                        }
                    }
                }
            }
            return vertices;
        }
    }
}
