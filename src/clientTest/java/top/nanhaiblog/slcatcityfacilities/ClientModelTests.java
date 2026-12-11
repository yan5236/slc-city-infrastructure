package top.nanhaiblog.slcatcityfacilities;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.block.SignalBlock;
import top.nanhaiblog.slcatcityfacilities.block.MountedSignalBlock;
import top.nanhaiblog.slcatcityfacilities.block.SignalMount;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks;

/** 仅在独立测试客户端中验证真实烘焙模型，完成后自动退出，不进入用户世界。 */
@EventBusSubscriber(modid = SLCatCityFacilities.MODID, value = Dist.CLIENT)
public final class ClientModelTests {
    private static boolean finished;

    /** 自动订阅类不创建实例。 */
    private ClientModelTests() {}

    /** 等待资源加载后检查模型并退出；世界渲染复核模式由独立夹具接管，不执行无世界界面测试。 */
    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) throws Exception {
        if("1".equals(System.getenv("SLCAT_SIGN_WORLD_REVIEW"))||"1".equals(System.getenv("SLCAT_SIGN_SUPPORT_REVIEW"))||"1".equals(System.getenv("SLCAT_SIGN_SHOWCASE"))||"1".equals(System.getenv("SLCAT_SIGN_LAYOUT_REVIEW")))return;
        Minecraft minecraft = Minecraft.getInstance();
        if (finished || minecraft.getOverlay() != null || minecraft.screen == null) return;
        finished = true;
        String result;
        try {
            int count = verify(minecraft);
            top.nanhaiblog.slcatcityfacilities.client.ControlClientTests.verify(minecraft);
            top.nanhaiblog.slcatcityfacilities.client.SignClientChecks.verify();
            result = "PASS: verified " + count + " baked block states, mount translations cabinet bounds, signal face emission/shading, dynamic digit/line geometry and GUI controls.";
        } catch (Throwable error) {
            result = "FAIL: " + error;
            error.printStackTrace();
        }
        Files.writeString(Path.of("client-model-test-result.txt"), result);
        System.out.println(result);
        if (result.startsWith("PASS")) top.nanhaiblog.slcatcityfacilities.client.ModernScreenCaptures.start();
        else minecraft.stop();
    }

    /** 对每个真实烘焙状态比较自由摆放与贴杆后的几何边界，检查四向变换顺序。 */
    private static int verify(Minecraft minecraft) {
        verifyUnlitDisplay(minecraft);
        int count = 0;
        for (var block : new MountedSignalBlock[]{TrafficBlocks.VERTICAL.get(), TrafficBlocks.HORIZONTAL.get(),
                TrafficBlocks.PEDESTRIAN.get(), TrafficBlocks.PEDESTRIAN_COUNTDOWN_TOP.get(),
                TrafficBlocks.PEDESTRIAN_COUNTDOWN_BOTTOM.get(), TrafficBlocks.COUNTDOWN.get()}) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                verifySignalLighting(minecraft, state);
                double[] actual = bounds(minecraft, state);
                double[] original = bounds(minecraft, state.setValue(SignalBlock.MOUNT, SignalMount.NONE));
                Direction facing = state.getValue(FacilityBlock.FACING);
                double offset = state.getValue(SignalBlock.MOUNT).blockOffset();
                double lateral = state.getValue(SignalBlock.MOUNT).lateralOffset();
                double[] delta = {-facing.getStepX() * offset + facing.getClockWise().getStepX() * lateral,
                        0, -facing.getStepZ() * offset + facing.getClockWise().getStepZ() * lateral};
                for (int i = 0; i < 6; i++) {
                    if (Math.abs(actual[i] - original[i] - delta[i % 3]) > 0.0001) {
                        throw new AssertionError("Unexpected baked translation: " + state);
                    }
                }
                count++;
            }
        }
        for (BlockState state : TrafficBlocks.TRAFFIC_CONTROLLER.get().getStateDefinition().getPossibleStates()) {
            double[] actual = bounds(minecraft, state);
            boolean upper = state.getValue(net.minecraft.world.level.block.DoublePlantBlock.HALF)
                    == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER;
            if (actual[1] < -0.0001 || Math.abs(actual[4] - (upper ? 11.4 / 16 : 1)) > 0.0001) {
                throw new AssertionError("Unexpected cabinet bounds: " + state);
            }
            count++;
        }
        String poleName = TrafficBlocks.DOUBLE_SIGNAL_POLE.get().asItem().getDescriptionId();
        if (!net.minecraft.client.resources.language.I18n.exists(poleName)
                || net.minecraft.client.resources.language.I18n.get(poleName).equals(poleName))
            throw new AssertionError("Dual pole item name must resolve through loaded language resources: " + poleName);
        for (BlockState state : TrafficBlocks.DOUBLE_SIGNAL_POLE.get().getStateDefinition().getPossibleStates()) {
            double[] actual = bounds(minecraft, state);
            var shape = state.getShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO).bounds();
            double[] expected = {shape.minX, shape.minY, shape.minZ, shape.maxX, shape.maxY, shape.maxZ};
            for (int i = 0; i < 6; i++) {
                if (Math.abs(actual[i] - expected[i]) > 0.0001)
                    throw new AssertionError("Dual pole baked model must match its half shape: " + state);
            }
            count++;
        }
        for (BlockState state : TrafficBlocks.POLE_SIGNAL.get().getStateDefinition().getPossibleStates()) {
            verifySignalLighting(minecraft, state);
            double[] actual = bounds(minecraft, state);
            var shape = state.getShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO).bounds();
            double[] expected = {shape.minX, shape.minY, shape.minZ, shape.maxX, shape.maxY, shape.maxZ};
            for (int i = 0; i < 6; i++) {
                if (Math.abs(actual[i] - expected[i]) > 0.0001)
                    throw new AssertionError("Installed pole/light geometry mismatch: " + state);
            }
            count++;
        }
        verifyCenteredPair(minecraft);
        return count;
    }

    /** 遍历真实烘焙灯面，验证亮灯满亮且不受阴影影响，熄灭贴图和外壳保持普通照明。 */
    private static void verifySignalLighting(Minecraft minecraft, BlockState state) {
        var model = minecraft.getBlockRenderer().getBlockModel(state);
        int litFaces = 0;
        for (var part : model.collectParts(net.minecraft.world.level.EmptyBlockAndTintGetter.INSTANCE, BlockPos.ZERO, state, RandomSource.create(0))) {
            var quads = new ArrayList<BakedQuad>(part.getQuads(null));
            for (Direction face : Direction.values()) quads.addAll(part.getQuads(face));
            for (BakedQuad quad : quads) {
                String path = quad.sprite().contents().name().getPath();
                boolean lit = path.matches("block/(circle|left|right|straight|uturn)_(red|yellow|green)")
                        || path.matches("block/digit_(red|yellow|green)_[0-9]")
                        || path.equals("block/stop_red") || path.equals("block/walk_green");
                if (lit) {
                    top.nanhaiblog.slcatcityfacilities.client.SignalLightingChecks.verifyPixels(quad);
                    lit = quad.lightEmission() == 15;
                }
                if (quad.lightEmission() != (lit ? 15 : 0)
                        || (lit && (quad.shade() || quad.hasAmbientOcclusion()))) {
                    throw new AssertionError("Incorrect signal lighting: " + state + " texture=" + path
                            + " emission=" + quad.lightEmission() + " shade=" + quad.shade()
                            + " ao=" + quad.hasAmbientOcclusion());
                }
                if (lit) litFaces++;
            }
        }
        boolean off = state.getBlock() instanceof top.nanhaiblog.slcatcityfacilities.block.PedestrianBlock
                ? state.getValue(top.nanhaiblog.slcatcityfacilities.block.PedestrianBlock.PHASE).getSerializedName().equals("off")
                : state.getValue(SignalBlock.PHASE).getSerializedName().equals("off");
        if ((litFaces == 0) != off) throw new AssertionError("Unexpected lit face count: " + state);
    }

    /** 验证双位屏真实烘焙后的两个数字面均使用专用灰色七段贴图，不再引用圆灯熄灭图。 */
    private static void verifyUnlitDisplay(Minecraft minecraft) {
        var state = TrafficBlocks.COUNTDOWN.get().defaultBlockState();
        var model = minecraft.getBlockRenderer().getBlockModel(state);
        int digits = 0;
        for (var part : model.collectParts(net.minecraft.world.level.EmptyBlockAndTintGetter.INSTANCE, BlockPos.ZERO, state, RandomSource.create(0))) {
            var quads = new ArrayList<BakedQuad>(part.getQuads(null));
            for (Direction face : Direction.values()) quads.addAll(part.getQuads(face));
            for (BakedQuad quad : quads) {
                String texture = quad.sprite().contents().name().toString();
                if (texture.equals("slcatcityfacilities:block/off")) throw new AssertionError("Round lamp texture on unlit digit");
                if (texture.equals("slcatcityfacilities:block/digit_off")) digits++;
            }
        }
        if (digits != 2) throw new AssertionError("Expected two gray unlit digit faces, got " + digits);
    }

    /** 从两盏灯实际烘焙的灯盘顶点检查杆轴左右等距；不从安装枚举反推预期值。 */
    private static void verifyCenteredPair(Minecraft minecraft) {
        var axis = new net.minecraft.world.phys.Vec3(0.5, 0.5, 0.5);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var right = net.minecraft.world.phys.Vec3.atLowerCornerOf(facing.getClockWise().getUnitVec3i());
            var forward = net.minecraft.world.phys.Vec3.atLowerCornerOf(facing.getUnitVec3i());
            for (boolean mirrored : new boolean[]{false, true}) {
                BlockState front = TrafficBlocks.VERTICAL.get().defaultBlockState().setValue(FacilityBlock.FACING, facing)
                        .setValue(MountedSignalBlock.MOUNT, mirrored ? SignalMount.PAIR_FRONT_RIGHT : SignalMount.PAIR_FRONT_LEFT);
                BlockState root = TrafficBlocks.POLE_SIGNAL.get().defaultBlockState().setValue(FacilityBlock.FACING, facing)
                        .setValue(MountedSignalBlock.MOUNT, mirrored ? SignalMount.PAIR_ROOT_LEFT : SignalMount.PAIR_ROOT_RIGHT);
                var first = lampFaceCenter(minecraft, front).add(forward);
                var second = lampFaceCenter(minecraft, root);
                double sign = mirrored ? 1 : -1;
                if (Math.abs(first.subtract(axis).dot(right) - sign * 3.5 / 16) > 0.0001
                        || Math.abs(second.subtract(axis).dot(right) + sign * 3.5 / 16) > 0.0001
                        || Math.abs(first.subtract(second).dot(forward)) > 0.0001 || Math.abs(first.y - second.y) > 0.0001)
                    throw new AssertionError("Lamp pair must be symmetric around the pole axis: " + facing);
            }
        }
    }

    /** 只采集熄灭灯盘贴图对应的实际顶点，排除杆体和外壳对包围中心的干扰。 */
    private static net.minecraft.world.phys.Vec3 lampFaceCenter(Minecraft minecraft, BlockState state) {
        double[] limits = {Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY};
        for (var part : minecraft.getBlockRenderer().getBlockModel(state).collectParts(net.minecraft.world.level.EmptyBlockAndTintGetter.INSTANCE, BlockPos.ZERO, state, RandomSource.create(0))) {
            var quads = new ArrayList<BakedQuad>(part.getQuads(null));
            for (Direction face : Direction.values()) quads.addAll(part.getQuads(face));
            for (var quad : quads) {
                if (!quad.sprite().contents().name().toString().equals("slcatcityfacilities:block/off")) continue;
                for (int vertex = 0; vertex < 4; vertex++) {
                    var point = quad.position(vertex);
                    double[] values = {point.x(), point.y(), point.z()};
                    for (int dimension = 0; dimension < 3; dimension++) {
                        limits[dimension] = Math.min(limits[dimension], values[dimension]);
                        limits[dimension + 3] = Math.max(limits[dimension + 3], values[dimension]);
                    }
                }
            }
        }
        if (Arrays.stream(limits).anyMatch(value -> !Double.isFinite(value))) throw new AssertionError("Missing actual lamp faces");
        return new net.minecraft.world.phys.Vec3((limits[0] + limits[3]) / 2, (limits[1] + limits[4]) / 2, (limits[2] + limits[5]) / 2);
    }

    /** 从游戏模型管理器读取最终顶点，而不是重新解释资源文件来推测结果。 */
    private static double[] bounds(Minecraft minecraft, BlockState state) {
        double[] result = {Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY};
        var model = minecraft.getBlockRenderer().getBlockModel(state);
        for (var part : model.collectParts(net.minecraft.world.level.EmptyBlockAndTintGetter.INSTANCE, BlockPos.ZERO, state, RandomSource.create(0))) {
            var quads = new ArrayList<BakedQuad>(part.getQuads(null));
            for (Direction face : Direction.values()) quads.addAll(part.getQuads(face));
            for (BakedQuad quad : quads) {
                for (int vertex = 0; vertex < 4; vertex++) {
                    var point = quad.position(vertex);
                    double[] values = {point.x(), point.y(), point.z()};
                    for (int axis = 0; axis < 3; axis++) {
                        result[axis] = Math.min(result[axis], values[axis]);
                        result[axis + 3] = Math.max(result[axis + 3], values[axis]);
                    }
                }
            }
        }
        if (Arrays.stream(result).anyMatch(value -> !Double.isFinite(value))) {
            throw new AssertionError("Empty baked model: " + state);
        }
        return result;
    }
}
