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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.control.SignalEntity;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks;

/** 从真实物品、射线、实体存档和拆卸路径验证单格中心杆的对称双灯。 */
@EventBusSubscriber(modid = SLCatCityFacilities.MODID)
public final class DoublePoleGameTests {
    /** 测试由事件总线调用。 */
    private DoublePoleGameTests() {}
    /** 返回本功能唯一的测试标识。 */
    private static Identifier id() { return Identifier.fromNamespaceAndPath(SLCatCityFacilities.MODID, "double_pole"); }
    /** 注册真实服务端测试函数。 */
    @SubscribeEvent
    public static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, registry -> registry.register(id(), DoublePoleGameTests::verify));
    }
    /** 使用独立空结构，不读取用户存档。 */
    @SubscribeEvent
    public static void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(id());
        ResourceKey<Consumer<GameTestHelper>> function = ResourceKey.create(Registries.TEST_FUNCTION, id());
        event.registerTest(id(), new FunctionGameTestInstance(function,
                new TestData<>(environment, Identifier.withDefaultNamespace("empty"), 100, 0, true)));
    }
    /** 经真实物品入口使用指定面与命中点，保留扣物品和权限路径。 */
    private static boolean place(GameTestHelper helper, ServerPlayer player, BlockPos support, Direction face, Vec3 hit, ItemStack stack) {
        return ((BlockItem) stack.getItem()).useOn(new UseOnContext(helper.getLevel(), player,
                InteractionHand.MAIN_HAND, stack, new BlockHitResult(hit, face, support, false))).consumesAction();
    }
    /** 统计指定区域内真实竖灯或杆物品掉落，排除其他测试物品。 */
    private static int drops(GameTestHelper helper, AABB area, Block block) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, area).stream()
                .filter(item -> item.getItem().is(block.asItem())).mapToInt(item -> item.getItem().getCount()).sum();
    }
    /** 在独立且清空的场地四向验证双灯安装、射线、存档与拆卸，避免空模板外的旧方块或其他测试玩家干扰原生碰撞。 */
    private static void verify(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = GameTestPlayers.create(helper);
        BlockPos root = helper.absolutePos(new BlockPos(4, 2, 4)).offset(128, 32, 128);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            level.getChunk((root.getX() >> 4) + x, (root.getZ() >> 4) + z);
        for (int x = -2; x <= 2; x++) for (int y = -1; y <= 2; y++) for (int z = -2; z <= 2; z++)
            level.setBlock(root.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
        var pole = TrafficBlocks.DOUBLE_SIGNAL_POLE.get();
        var vertical = TrafficBlocks.VERTICAL.get();
        AABB area = new AABB(root).inflate(3);
        helper.assertValueEqual("block.slcatcityfacilities.double_signal_pole", pole.asItem().getDescriptionId(), "杆名称键正确");
        try {
            player.setGameMode(GameType.SURVIVAL);
            player.setPos(root.getX() + 3, root.getY(), root.getZ() + 3);
            int index = 0;
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                player.setYRot(facing.getOpposite().toYRot());
                level.setBlock(root.below(), TrafficBlocks.POLE_SEGMENT.get().defaultBlockState(), Block.UPDATE_ALL);
                var stack = new ItemStack(pole, 2);
                helper.assertTrue(place(helper, player, root.below(), Direction.UP, Vec3.atBottomCenterOf(root), stack), "普通立柱顶面可接双灯杆");
                helper.assertTrue(stack.getCount() == 1 && level.isEmptyBlock(root.relative(facing.getClockWise()))
                        && level.isEmptyBlock(root.relative(facing.getCounterClockWise())), "只占一格，不在左右生成额外杆");
                var foot = net.minecraft.world.phys.shapes.Shapes.joinUnoptimized(level.getBlockState(root).getShape(level, root),
                        Block.box(0, 0, 0, 16, 1, 16), net.minecraft.world.phys.shapes.BooleanOp.AND).bounds();
                helper.assertTrue(Math.abs(foot.minX - 6.6 / 16) < 0.0001 && Math.abs(foot.maxX - 9.4 / 16) < 0.0001
                        && Math.abs(foot.minZ - 6.6 / 16) < 0.0001 && Math.abs(foot.maxZ - 9.4 / 16) < 0.0001, "杆轴与普通杆完全一致");
                Vec3 outward = Vec3.atLowerCornerOf(facing.getUnitVec3i());
                Vec3 right = Vec3.atLowerCornerOf(facing.getClockWise().getUnitVec3i());
                Vec3 center = Vec3.atCenterOf(root);
                double firstSide = index++ % 2 == 0 ? -1 : 1;
                var lamps = new ItemStack(vertical, 2);
                helper.assertTrue(place(helper, player, root, facing, center.add(right.scale(firstSide * 3.5 / 16)), lamps), "第一盏可单独安装");
                helper.assertTrue(place(helper, player, root, facing, center.add(right.scale(-firstSide * 3.5 / 16)), lamps), "第二盏安装不覆盖第一盏");
                helper.assertTrue(lamps.isEmpty(), "两盏灯恰好消耗两个原竖灯物品");
                BlockPos front = root.relative(facing);
                helper.assertTrue(level.getBlockState(root).is(TrafficBlocks.POLE_SIGNAL.get())
                        && level.getBlockState(front).is(vertical), "杆格与前方格分别承载独立灯实体");
                SignalEntity rootEntity = (SignalEntity) level.getBlockEntity(root);
                SignalEntity frontEntity = (SignalEntity) level.getBlockEntity(front);
                helper.assertTrue(rootEntity != null && frontEntity != null && !rootEntity.identity().equals(frontEntity.identity()), "两个独立身份");
                rootEntity.configure((java.util.UUID) null, 1, false, top.nanhaiblog.slcatcityfacilities.block.SignalPhase.RED);
                helper.assertTrue(rootEntity.flags() == 1 && frontEntity.flags() == 0, "配置一盏不影响另一盏");
                var restored = (SignalEntity) BlockEntity.loadStatic(root, level.getBlockState(root),
                        rootEntity.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
                helper.assertTrue(restored != null && restored.flags() == 1 && restored.identity().equals(rootEntity.identity()), "带杆灯保留原生实体存档");
                for (int side : new int[]{-1, 1}) {
                    // 期望点直接来自用户要求的杆轴左右等距，不从安装枚举反推。
                    Vec3 lampCenter = center.add(right.scale(side * 3.5 / 16)).add(outward.scale(5.3 / 16));
                    var hit = level.clip(new ClipContext(lampCenter.add(outward.scale(2)), lampCenter.subtract(outward),
                            ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
                    helper.assertValueEqual(side < 0 ? front : root, hit.getBlockPos(), "正面射线必须分别选中杆轴左右两盏灯");
                }
                var extra = new ItemStack(vertical);
                helper.assertTrue(!place(helper, player, root, facing, center, extra) && extra.getCount() == 1, "满位不能多放或消耗灯具");
                level.getEntitiesOfClass(ItemEntity.class, area).forEach(ItemEntity::discard);
                String frontId = frontEntity.identity();
                helper.assertTrue(player.gameMode.destroyBlock(root), "右灯可拆卸");
                helper.assertTrue(level.getBlockState(root).is(pole) && ((SignalEntity) level.getBlockEntity(front)).identity().equals(frontId), "拆右灯恢复原杆且保留左灯配置");
                helper.assertTrue(drops(helper, area, vertical) == 1 && drops(helper, area, pole) == 0, "拆一灯只掉一个灯、不复制杆");
                helper.assertTrue(player.gameMode.destroyBlock(front) && level.getBlockState(root).is(pole), "左灯也可独立拆卸");
                helper.assertTrue(drops(helper, area, vertical) == 2, "两盏灯分别掉落，没有丢失或重复");
                // 实际空间被方块占据时，已有右灯不能让新灯覆盖前方障碍。
                helper.assertTrue(place(helper, player, root, facing, center.add(right), new ItemStack(vertical)), "可重新安装右灯");
                level.setBlock(front, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                var blocked = new ItemStack(vertical);
                helper.assertTrue(!place(helper, player, root, facing, center.subtract(right), blocked)
                        && blocked.getCount() == 1 && level.getBlockState(front).is(Blocks.STONE), "前方阻挡不能覆盖或扣物品");
                player.setGameMode(GameType.CREATIVE);
                int before = drops(helper, area, vertical);
                helper.assertTrue(player.gameMode.destroyBlock(root) && level.getBlockState(root).is(pole), "创造拆灯也恢复空杆");
                helper.assertTrue(drops(helper, area, vertical) == before, "创造拆灯没有额外掉落");
                player.setGameMode(GameType.SURVIVAL);
                helper.assertTrue(player.gameMode.destroyBlock(root) && level.isEmptyBlock(root), "空杆可正常拆除");
                helper.assertTrue(drops(helper, area, pole) == 1, "整杆只掉落一个原物品");
                level.setBlock(front, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                level.getEntitiesOfClass(ItemEntity.class, area).forEach(ItemEntity::discard);
            }
            helper.succeed();
        } finally {
            level.removePlayerImmediately(player, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        }
    }
}
