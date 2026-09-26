package top.nanhaiblog.slcatcityfacilities;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks;

/** 通过真实方块物品放置路径验证杆件续接和灯体贴合。 */
@EventBusSubscriber(modid = SLCatCityFacilities.MODID)
public final class PlacementGameTests {
    /** 测试类不创建实例，由事件总线发现入口。 */
    private PlacementGameTests() {}

    /** 为两种独立回归场景注册测试函数。 */
    @SubscribeEvent
    public static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, registry -> {
            registry.register(id("arm_placement"), PlacementGameTests::verifyArm);
            registry.register(id("signal_mount"), PlacementGameTests::verifyMount);
            registry.register(id("controller_placement"), PlacementGameTests::verifyController);
        });
    }

    /** 在空结构中运行，避免依赖用户世界。 */
    @SubscribeEvent
    public static void registerTests(RegisterGameTestsEvent event) {
        for (String name : new String[]{"arm_placement", "signal_mount", "controller_placement"}) {
            var environment = event.registerEnvironment(id(name));
            ResourceKey<Consumer<GameTestHelper>> function = ResourceKey.create(Registries.TEST_FUNCTION, id(name));
            event.registerTest(id(name), new FunctionGameTestInstance(function,
                    new TestData<>(environment, Identifier.withDefaultNamespace("empty"), 100, 0, true)));
        }
    }

    /** 返回本模组命名空间内的测试标识。 */
    private static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath(SLCatCityFacilities.MODID, name);
    }

    /** 面对四个端面续接横杆，新杆的长轴必须沿端面法线延伸。 */
    private static void verifyArm(GameTestHelper helper) {
        BlockPos support = helper.absolutePos(new BlockPos(4, 2, 4));
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        for (Direction face : Direction.Plane.HORIZONTAL) {
            Direction facing = face.getAxis() == Direction.Axis.X ? Direction.NORTH : Direction.EAST;
            BlockState previous = TrafficBlocks.ARM_SEGMENT.get().defaultBlockState().setValue(FacilityBlock.FACING, facing);
            helper.getLevel().setBlock(support, previous, Block.UPDATE_ALL);
            player.setYRot(face.getOpposite().toYRot());
            BlockPos placed = place(helper, player, support, face, TrafficBlocks.ARM_SEGMENT.get());
            AABB shape = helper.getLevel().getBlockState(placed).getShape(helper.getLevel(), placed).bounds();
            double length = shape.max(face.getAxis()) - shape.min(face.getAxis());
            helper.assertTrue(Math.abs(length - 1) < 0.0001, "点击端面续接横杆必须保持原轴线");
            helper.getLevel().setBlock(placed, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        helper.succeed();
    }

    /** 横竖灯在各种杆件四个侧面安装后，背面碰撞边界须贴合支撑且可被射线选中。 */
    private static void verifyMount(GameTestHelper helper) {
        BlockPos support = helper.absolutePos(new BlockPos(4, 2, 4));
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        for (var holder : TrafficBlocks.ALL) {
            if (holder.get() instanceof top.nanhaiblog.slcatcityfacilities.block.DoublePoleBlock) continue;
            if (!(holder.get() instanceof FacilityBlock)
                    || holder.get() instanceof top.nanhaiblog.slcatcityfacilities.block.MountedSignalBlock) continue;
            for (Direction supportFacing : Direction.Plane.HORIZONTAL) {
                BlockState structure = holder.get().defaultBlockState().setValue(FacilityBlock.FACING, supportFacing);
                helper.getLevel().setBlock(support, structure, Block.UPDATE_ALL);
                AABB pole = structure.getShape(helper.getLevel(), support).bounds().move(support);
                for (Direction face : Direction.Plane.HORIZONTAL) {
                    for (Block light : new Block[]{TrafficBlocks.VERTICAL.get(), TrafficBlocks.HORIZONTAL.get(),
                            TrafficBlocks.PEDESTRIAN.get(), TrafficBlocks.COUNTDOWN.get()}) {
                        player.setYRot(face.toYRot());
                        BlockPos placed = place(helper, player, support, face, light);
                        BlockState state = helper.getLevel().getBlockState(placed);
                        helper.assertValueEqual(face, state.getValue(FacilityBlock.FACING), "灯面应背离安装杆件");
                        AABB lamp = state.getShape(helper.getLevel(), placed).bounds().move(placed);
                        double gap = face.getAxisDirection() == Direction.AxisDirection.POSITIVE
                                ? lamp.min(face.getAxis()) - pole.max(face.getAxis())
                                : pole.min(face.getAxis()) - lamp.max(face.getAxis());
                        helper.assertTrue(Math.abs(gap) < 0.0001, "灯背必须贴住杆件边界，不能隔着一格空气");
                        Vec3 center = lamp.getCenter();
                        Vec3 outward = new Vec3(face.getStepX(), 0, face.getStepZ());
                        var hit = helper.getLevel().clip(new ClipContext(center.add(outward.scale(2)),
                                center.subtract(outward), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
                        helper.assertValueEqual(placed, hit.getBlockPos(), "偏移后的灯体必须能被实际射线选中：" + holder.get().getDescriptionId() + "/" + supportFacing + "/" + face + "/" + light.getDescriptionId() + "/" + hit.getType() + "/" + helper.getLevel().getBlockState(hit.getBlockPos()).getBlock().getDescriptionId());
                        helper.getLevel().setBlock(placed, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
        helper.succeed();
    }

    /** 真实物品放置检查双格朝向、上半碰撞、空间拒绝及上下拆除只掉落一个柜体。 */
    private static void verifyController(GameTestHelper helper) {
        BlockPos support = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos lower = support.above();
        BlockPos upper = lower.above();
        var level = helper.getLevel();
        var cabinet = TrafficBlocks.TRAFFIC_CONTROLLER.get();
        var player = GameTestPlayers.create(helper);
        var half = net.minecraft.world.level.block.DoublePlantBlock.HALF;
        var upperHalf = net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER;
        try {
            player.setGameMode(GameType.SURVIVAL);
            player.setPos(lower.getX() + 2, lower.getY(), lower.getZ() + 2);
            level.setBlock(support, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            int index = 0;
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                player.setYRot(facing.getOpposite().toYRot());
                var context = new UseOnContext(level, player, InteractionHand.MAIN_HAND, new ItemStack(cabinet),
                        new BlockHitResult(Vec3.atBottomCenterOf(lower), Direction.UP, support, false));
                helper.assertTrue(((BlockItem) cabinet.asItem()).useOn(context).consumesAction(), "双格柜体放置成功");
                helper.assertValueEqual(facing, level.getBlockState(lower).getValue(FacilityBlock.FACING), "下半朝向");
                helper.assertValueEqual(facing, level.getBlockState(upper).getValue(FacilityBlock.FACING), "上半朝向");
                helper.assertValueEqual(upperHalf, level.getBlockState(upper).getValue(half), "上半身份");
                helper.assertTrue(Math.abs(level.getBlockState(upper).getCollisionShape(level, upper).bounds().maxY
                        - 11.4 / 16) < 0.0001, "上半碰撞高度匹配原模型");
                helper.assertTrue(player.gameMode.destroyBlock(index++ % 2 == 0 ? upper : lower), "可拆除任意半部");
                helper.assertTrue(level.isEmptyBlock(lower) && level.isEmptyBlock(upper), "两半联动拆除");
                var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new AABB(lower).inflate(2));
                int count = drops.stream().filter(item -> item.getItem().is(cabinet.asItem()))
                        .mapToInt(item -> item.getItem().getCount()).sum();
                helper.assertValueEqual(1, count, "拆除一次只能掉落一个控制柜");
                drops.forEach(net.minecraft.world.entity.Entity::discard);
            }
            level.setBlock(upper, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            var blocked = new UseOnContext(level, player, InteractionHand.MAIN_HAND, new ItemStack(cabinet),
                    new BlockHitResult(Vec3.atBottomCenterOf(lower), Direction.UP, support, false));
            helper.assertTrue(!((BlockItem) cabinet.asItem()).useOn(blocked).consumesAction(), "上方被占用时拒绝放置");
            helper.assertTrue(level.isEmptyBlock(lower) && level.getBlockState(upper).is(Blocks.STONE), "拒绝后不覆盖方块");
            helper.succeed();
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
    }

    /** 模拟点击杆件的真实表面，走方块物品的放置流程并返回新方块位置。 */
    private static BlockPos place(GameTestHelper helper, Player player, BlockPos support, Direction face, Block block) {
        AABB bounds = helper.getLevel().getBlockState(support).getShape(helper.getLevel(), support).bounds().move(support);
        Vec3 center = bounds.getCenter();
        double surface = face.getAxisDirection() == Direction.AxisDirection.POSITIVE
                ? bounds.max(face.getAxis()) : bounds.min(face.getAxis());
        Vec3 point = face.getAxis() == Direction.Axis.X ? new Vec3(surface, center.y, center.z)
                : new Vec3(center.x, center.y, surface);
        var context = new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new ItemStack(block), new BlockHitResult(point, face, support, false));
        helper.assertTrue(((BlockItem) block.asItem()).useOn(context).consumesAction(), "方块物品应成功放置");
        return support.relative(face);
    }
}
