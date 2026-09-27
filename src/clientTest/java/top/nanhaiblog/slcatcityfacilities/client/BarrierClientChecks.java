package top.nanhaiblog.slcatcityfacilities.client;

import java.nio.ByteOrder;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import top.nanhaiblog.slcatcityfacilities.barrier.*;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks;

/** 在真实客户端顶点缓冲里验证 656 个道闸姿态的 UV、法线和显示/碰撞一致性。 */
public final class BarrierClientChecks {
    /** 测试仅由现有客户端验收入口调用，不创建对象。 */
    private BarrierClientChecks() {}
    /** 枚举两款、左右伸杆、四向和全部 41 档姿态，真实执行生产渲染提交回调。 */
    public static void verify() {
        try {
            var renderer = new BarrierRenderer(null);
            var extract = BarrierRenderer.class.getDeclaredMethod("extract", BarrierEntity.class, BarrierRenderer.State.class, float.class);
            extract.setAccessible(true);
            for (var block : java.util.List.of(TrafficBlocks.STRAIGHT_BARRIER.get(), TrafficBlocks.FOLDING_BARRIER.get())) {
                for (boolean mirrored : new boolean[]{false,true}) for (Direction facing : Direction.Plane.HORIZONTAL) for (int step = 0; step <= 40; step++) {
                    var entity = new BarrierEntity(BlockPos.ZERO, block.defaultBlockState().setValue(FacilityBlock.FACING, facing).setValue(BarrierBlock.STEP, step));
                    var empty = renderer.createRenderState();
                    extract.invoke(renderer, entity, empty, 0F);
                    var emptyCollector = new Collector(entity.assembly(), facing, step);
                    renderer.submit(empty, new PoseStack(), emptyCollector, new CameraRenderState());
                    if (emptyCollector.batches != 0) throw new AssertionError("Empty motor rendered a fixed arm");
                    entity.configure(9, block == TrafficBlocks.FOLDING_BARRIER.get() ? 4 : 0);
                    // 等价于载入服务端保存的左右侧标记，不旋转机箱方块朝向。
                    var reversed = BarrierEntity.class.getDeclaredField("reversed"); reversed.setAccessible(true); reversed.setBoolean(entity,mirrored);
                    var assembly = BarrierEntity.class.getDeclaredField("assembly"); assembly.setAccessible(true); assembly.set(entity,null);
                    var rod = TrafficBlocks.BARRIER_ROD.get().defaultBlockState().setValue(FacilityBlock.FACING,entity.armFacing())
                            .setValue(BarrierRodBlock.MIRRORED,mirrored);
                    var center = rod.getShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,BlockPos.ZERO).bounds().getCenter();
                    if ((center.x-.5)*facing.getStepX()+(center.z-.5)*facing.getStepZ()<.3)
                        throw new AssertionError("Static rod collision moved behind motor");
                    var state = renderer.createRenderState();
                    extract.invoke(renderer, entity, state, 0F);
                    state.light = 0x00B00090;
                    var bounds = renderer.getRenderBoundingBox(entity);
                    for (var entry : entity.shapes().entrySet()) {
                        var p = entry.getKey(); var box = entry.getValue().bounds().move(p.getX(),p.getY(),p.getZ());
                        if (!bounds.contains(box.minX,box.minY,box.minZ) || !bounds.contains(box.maxX,box.maxY,box.maxZ))
                            throw new AssertionError("Render culling bounds exclude visible arm");
                    }
                    var collector = new Collector(entity.assembly(), entity.armFacing(), step, facing);
                    renderer.submit(state, new PoseStack(), collector, new CameraRenderState());
                    if (collector.batches != (entity.assembly().joint > 0 ? 2 : 1)) throw new AssertionError("Barrier must submit one shared arm batch");
                }
            }
            // 摄像机只看见高处杆身，机箱格在视锥外；实际 NeoForge 边界仍须通过裁剪。
            var raised = new BarrierEntity(BlockPos.ZERO,TrafficBlocks.STRAIGHT_BARRIER.get().defaultBlockState().setValue(BarrierBlock.STEP,40));
            raised.configure(13,0);
            var frustum = new net.minecraft.client.renderer.culling.Frustum(new org.joml.Matrix4f(),new org.joml.Matrix4f().ortho(-2,2,-2,2,-20,20));
            frustum.prepare(0,8,0);
            if (frustum.isVisible(new net.minecraft.world.phys.AABB(BlockPos.ZERO))
                    || !frustum.isVisible(renderer.getRenderBoundingBox(raised)))
                throw new AssertionError("Raised arm culled when motor leaves the frustum");
            var meshType = Class.forName(BarrierRenderer.class.getName() + "$Mesh");
            var constructor = meshType.getDeclaredConstructor(BarrierAssembly.class);
            constructor.setAccessible(true);
            var meshField = BarrierRenderer.State.class.getDeclaredField("mesh");
            meshField.setAccessible(true);
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                var state = renderer.createRenderState();
                state.facing = facing; state.light = 0x00B00090;
                meshField.set(state, constructor.newInstance(BarrierAssembly.CONNECTOR));
                renderer.submit(state, new PoseStack(), new Collector(BarrierAssembly.CONNECTOR, facing, 0), new CameraRenderState());
            }
            // 内侧平行杆任何姿态都须留在机箱 3.7..12.3 外，独立检查柜体而非仅比较渲染与自身碰撞。
            var clearance = new BarrierAssembly(9,4);
            for (var bone : clearance.bones) if (bone.name().equals("linkage")) for (var rail : bone.cubes())
                for (int step=0;step<=40;step++) for (Direction facing : Direction.Plane.HORIZONTAL) {
                    var point = BarrierAssembly.world(clearance.transform(bone,rail,rail.to(),step),facing);
                    double depth = facing.getAxis()==Direction.Axis.Z ? point.z : point.x;
                    if (depth > 3.7/16 && depth < 12.3/16) throw new AssertionError("Linkage intersects cabinet thickness");
                }
            var mount = clearance.bones.stream().filter(b -> b.name().equals("linkage_mount")).findFirst().orElseThrow();
            var axle = mount.cubes().get(0);
            for (var bone : clearance.bones) if (bone.name().equals("linkage")) for (var rail : bone.cubes())
                for (int step=0;step<=40;step++) {
                    var end = clearance.transform(bone,new net.minecraft.world.phys.Vec3(0,19,(rail.from().z+rail.to().z)/2),step);
                    if (end.x < axle.from().x || end.x > axle.to().x || end.y < axle.from().y || end.y > axle.to().y
                            || end.z < axle.from().z || end.z > axle.to().z) throw new AssertionError("Floating linkage root");
                    if (!clearance.transform(mount,axle.from(),step).equals(axle.from())) throw new AssertionError("Fixed axle moved");
                }
            var folded = new BarrierAssembly(9, 4);
            var remote = folded.bones.stream().filter(b -> b.name().equals("forearm")).reduce((a,b) -> b).orElseThrow();
            var cube = remote.cubes().get(0);
            var start = folded.transform(remote, cube.from(), 40);
            var end = folded.transform(remote, new net.minecraft.world.phys.Vec3(remote.cubes().get(remote.cubes().size()-1).to().x, cube.from().y, cube.from().z), 40);
            if (Math.abs(start.y-end.y) > 1e-8 || Math.abs(end.x-start.x-16) > 1e-8) throw new AssertionError("Folding forearm must remain horizontal");
            if (BarrierAssembly.HINGE.bones.stream().flatMap(b -> b.cubes().stream()).filter(c -> c.rotation()==-15).count()!=2)
                throw new AssertionError("Original hinge braces missing");
            var hinge = new BarrierEntity(BlockPos.ZERO,TrafficBlocks.BARRIER_HINGE.get().defaultBlockState());
            var hingeState = renderer.createRenderState(); extract.invoke(renderer,hinge,hingeState,0F); hingeState.light=0x00B00090;
            renderer.submit(hingeState,new PoseStack(),new Collector(BarrierAssembly.HINGE,Direction.NORTH,0),new CameraRenderState());
            System.out.println("PASS barrier client: 656 poses, mirrored arms stay on motor front, real buffers, UV/light/normal and collision coverage");
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }
    /** 收集原生材质缓冲，避免只验证自行重新计算的几何。 */
    private static final class Collector extends SubmitNodeStorage {
        private final BarrierAssembly geometry;
        private final java.util.Map<BlockPos, net.minecraft.world.phys.shapes.VoxelShape> shapes;
        private final Direction facing;
        private final int step;
        private final Direction front;
        private int batches;
        /** 保存当前测试姿态，所有查询都指向生产碰撞缓存。 */
        Collector(BarrierAssembly geometry, Direction facing, int step) { this(geometry,facing,step,facing); }
        /** 正面来自机箱而非杆方向，用实际顶点检查反向后仍在原轴座一侧。 */
        Collector(BarrierAssembly geometry, Direction facing, int step, Direction front) { this.front=front; this.geometry = geometry; this.facing = facing; this.step = step; this.shapes = geometry.shapes(step, facing); }
        /** 检查实际输出顶点齐全、材质参数有效且每个可见角点都落在真实碰撞内。 */
        @Override
        public void submitCustomGeometry(PoseStack poses, RenderType type, SubmitNodeCollector.CustomGeometryRenderer renderer) {
            batches++;
            try (var allocator = new ByteBufferBuilder(65536)) {
                var buffer = new BufferBuilder(allocator, type.mode(), type.format());
                renderer.render(poses.last(), buffer);
                try (var mesh = buffer.buildOrThrow()) {
                    var bytes = mesh.vertexBuffer().order(ByteOrder.nativeOrder());
                    int stride = type.format().getVertexSize();
                    int uv = type.format().getOffset(VertexFormatElement.UV0);
                    int light = type.format().getOffset(VertexFormatElement.UV2);
                    int normal = type.format().getOffset(VertexFormatElement.NORMAL);
                    int position = type.format().getOffset(VertexFormatElement.POSITION);
                    boolean metal = geometry.bones.stream().noneMatch(b -> !BarrierAssembly.metal(b)) || batches==2;
                    int cubes = geometry.bones.stream().filter(b -> BarrierAssembly.metal(b)==metal).mapToInt(b -> b.cubes().size()).sum();
                    int expected = metal ? cubes*24 : (cubes-1)*16 + 24 + (geometry.length==0 ? 4 : geometry.joint>0 ? 16 : 8);
                    if (mesh.drawState().vertexCount() != expected) throw new AssertionError("Barrier arm cubes missing");
                    var captured = new com.google.gson.JsonArray();
                    for (int i = 0; i < expected; i++) {
                        int offset = i * stride;
                        double x = bytes.getFloat(offset + position), y = bytes.getFloat(offset + position + 4), z = bytes.getFloat(offset + position + 8);
                        if ((x-.5)*front.getStepX()+(z-.5)*front.getStepZ() < -1e-5) throw new AssertionError("Arm moved behind motor");
                        if (!Double.isFinite(x + y + z)) throw new AssertionError("Non-finite barrier vertex");
                        float u = bytes.getFloat(offset + uv), v = bytes.getFloat(offset + uv + 4);
                        if (u < 0 || u > 1 || v < 0 || v > 1) throw new AssertionError("Barrier UV outside texture");
                        if (bytes.getInt(offset + light) != 0x00B00090) throw new AssertionError("Barrier lost environmental light");
                        double length = 0;
                        for (int axis = 0; axis < 3; axis++) length += Math.pow(bytes.get(offset + normal + axis) / 127.0, 2);
                        if (Math.abs(length - 1) > .025) throw new AssertionError("Invalid barrier face normal");
                        var point = new com.google.gson.JsonArray();
                        for (double value : new double[]{x,y,z,u,v,bytes.get(offset+normal)/127.0,bytes.get(offset+normal+1)/127.0,bytes.get(offset+normal+2)/127.0}) point.add(value);
                        captured.add(point);
                        if (!metal && facing==Direction.NORTH && i%4==0 && Math.abs(bytes.get(offset+normal+2))>120
                                && Math.abs(v-42F/512)<1e-6 && u>=84F/512 && u<=348F/512) {
                            int other=offset+3*stride;
                            double edge=Math.sqrt(Math.pow(x-bytes.getFloat(other+position),2)+Math.pow(y-bytes.getFloat(other+position+4),2));
                            if (Math.abs(edge*32-Math.abs(u-bytes.getFloat(other+uv))*512)>.001)
                                throw new AssertionError("Stripe texture compressed relative to original model");
                        }
                        boolean covered = false;
                        for (var entry : shapes.entrySet()) {
                            BlockPos p = entry.getKey();
                            var vertex = Shapes.box(x - p.getX() - .0001, y - p.getY() - .0001, z - p.getZ() - .0001,
                                    x - p.getX() + .0001, y - p.getY() + .0001, z - p.getZ() + .0001);
                            if (Shapes.joinIsNotEmpty(entry.getValue(), vertex, BooleanOp.AND)) { covered = true; break; }
                        }
                        if (!covered) throw new AssertionError("Rendered arm outside collision: " + geometry.length + " " + facing + " " + step + " " + x + "," + y + "," + z);
                    }
                    if (facing==Direction.NORTH && step%20==0) {
                        var output = new com.google.gson.JsonObject();
                        output.addProperty("texture",metal ? "folding_barrier" : "straight_barrier"); output.add("vertices",captured);
                        String name=geometry==BarrierAssembly.HINGE ? "hinge" : geometry.length==0 ? "connector" : geometry.joint>0 ? "folding" : "straight";
                        try { java.nio.file.Files.writeString(java.nio.file.Path.of("barrier-vertices-"+name+"-"+step+"-"+batches+".json"),output.toString()); }
                        catch (java.io.IOException error) { throw new AssertionError("Unable to export actual barrier vertices",error); }
                    }
                }
            }
        }
    }
}
