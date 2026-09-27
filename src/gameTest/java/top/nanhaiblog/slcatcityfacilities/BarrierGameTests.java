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
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import top.nanhaiblog.slcatcityfacilities.barrier.*;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks;

/** 真实游戏世界验证四向放置、远端实体碰撞、反向、防夹与拆除，不使用模拟世界。 */
@EventBusSubscriber(modid = SLCatCityFacilities.MODID)
public final class BarrierGameTests {
    /** 事件类无需创建实例。 */
    private BarrierGameTests() {}
    /** 测试身份不复用其他设施的回归入口。 */
    private static Identifier id() { return Identifier.fromNamespaceAndPath(SLCatCityFacilities.MODID, "barrier_gates"); }
    /** 将测试函数注册到原生测试表。 */
    @SubscribeEvent
    public static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, registry -> registry.register(id(), BarrierGameTests::verify));
    }
    /** 使用隔离空结构，测试结束后由测试服务器退出，不触碰玩家存档。 */
    @SubscribeEvent
    public static void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(id());
        ResourceKey<Consumer<GameTestHelper>> function = ResourceKey.create(Registries.TEST_FUNCTION, id());
        event.registerTest(id(), new FunctionGameTestInstance(function, new TestData<>(environment, Identifier.withDefaultNamespace("empty"), 200, 0, true)));
    }
    /** 使用真实放置入口验证空主机、任意长度、折臂、断链、碰撞、存档及还原。 */
    private static void verify(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = GameTestPlayers.create(helper);
        BlockPos root = helper.absolutePos(new BlockPos(5, 20, 5));
        var forced = new java.util.HashSet<Long>();
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            int cx = (root.getX() >> 4) + x, cz = (root.getZ() >> 4) + z;
            if (level.setChunkForced(cx, cz, true)) forced.add(net.minecraft.world.level.ChunkPos.asLong(cx, cz));
            level.getChunk(cx, cz);
        }
        try {
            player.setGameMode(GameType.SURVIVAL);
            player.setPos(root.getX() + 22, root.getY(), root.getZ() + 22);
            for (var gate : java.util.List.of(TrafficBlocks.STRAIGHT_BARRIER.get(), TrafficBlocks.FOLDING_BARRIER.get())) {
                for (Direction facing : Direction.Plane.HORIZONTAL) for (int length : new int[]{1, 7, 13})
                        for (int joint : length == 1 ? new int[]{0} : new int[]{0,3}) {
                    player.setYRot(facing.getOpposite().toYRot());
                    level.setBlock(root.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                    place(helper, player, gate, root.below(), Direction.UP);
                    var entity = (BarrierEntity)level.getBlockEntity(root);
                    helper.assertTrue(entity.assembly().length == 0, "放主机不赠送固定杆");
                    helper.assertTrue(level.isEmptyBlock(root.above().relative(facing.getClockWise())), "输出侧未放杆时为空");
                    interact(level, root, player);
                    helper.assertTrue(!level.getBlockState(root).getValue(BarrierBlock.OPEN), "空主机没有虚构杆动画");
                    for (int i = 1; i <= length; i++) place(helper, player,
                            i == joint ? TrafficBlocks.BARRIER_HINGE.get() : TrafficBlocks.BARRIER_ROD.get(),
                            root.above().relative(facing.getClockWise(), i-1), facing.getClockWise());
                    helper.assertTrue(entity.displayAssembly() == (joint > 0 ? BarrierAssembly.FOLD_CONNECTOR : BarrierAssembly.CONNECTOR), "第一节连接后补齐主机轴心短杆");
                    helper.assertTrue(level.getBlockState(root.above()).getValue(BarrierPartBlock.CONNECTED), "静止连接段使用区块模型");
                    for (int i=1;i<=length;i++) helper.assertTrue(level.getBlockState(root.above().relative(facing.getClockWise(),i)).getValue(BarrierRodBlock.PHASE)==(i-1)%3,"杆节贴图相位连续");
                    supports(helper,root,facing,length,joint);
                    if (joint == 0 && length == 7) {
                        // 模拟上一版存下的全链误支撑，既有占位格计划刻应自动清理，无需拆杆。
                        for (int i=1;i<=length;i++) {
                            var savedPos = root.above().relative(facing.getClockWise(),i);
                            level.setBlock(savedPos,level.getBlockState(savedPos).setValue(BarrierRodBlock.BRACED,true),Block.UPDATE_CLIENTS);
                        }
                        level.setBlock(root.above(),level.getBlockState(root.above()).setValue(BarrierRodBlock.BRACED,true),Block.UPDATE_CLIENTS);
                        TrafficBlocks.BARRIER_PART.get().tick(level.getBlockState(root.above()),level,root.above(),level.random);
                        supports(helper,root,facing,length,0);
                    }
                    if (joint > 0) {
                        var elbow = root.above().relative(facing.getClockWise(),joint);
                        var elbowState = level.getBlockState(elbow);
                        level.removeBlock(elbow,false);
                        supports(helper,root,facing,length,0);
                        level.setBlock(elbow,elbowState,Block.UPDATE_ALL);
                        supports(helper,root,facing,length,joint);
                        var gapPos = root.above().relative(facing.getClockWise(),2);
                        var gapState = level.getBlockState(gapPos);
                        level.removeBlock(gapPos,false);
                        supports(helper,root,facing,length,0);
                        level.setBlock(gapPos,gapState,Block.UPDATE_ALL);
                        supports(helper,root,facing,length,joint);
                    }
                    var first = root.above().relative(facing.getClockWise());
                    var firstState = level.getBlockState(first);
                    level.removeBlock(first, false);
                    helper.assertTrue(entity.displayAssembly().bones.isEmpty(), "拆掉第一节后主机不残留悬空短杆");
                    level.setBlock(first, firstState, Block.UPDATE_ALL);
                    var detached = root.above().relative(facing.getClockWise(), length+2);
                    level.setBlock(detached, TrafficBlocks.BARRIER_ROD.get().defaultBlockState().setValue(FacilityBlock.FACING, facing), Block.UPDATE_ALL);
                    interact(level, root, player);
                    helper.assertTrue(entity.assembly().length == length && entity.assembly().joint == joint, "长度及关节由实际杆链决定");
                    for (int i = 0; i < 20; i++) gate.tick(level.getBlockState(root), level, root, level.random);
                    helper.assertTrue(level.getBlockState(root).getValue(BarrierBlock.STEP) == 20, "可变长度杆升到半程");
                    var saved = entity.saveWithFullMetadata(level.registryAccess());
                    var loaded = (BarrierEntity)net.minecraft.world.level.block.entity.BlockEntity.loadStatic(root, level.getBlockState(root), saved, level.registryAccess());
                    helper.assertTrue(loaded.assembly().length == length && loaded.assembly().joint == joint && loaded.identity.equals(entity.identity), "活动杆链和身份可存档恢复");
                    level.setBlockEntity(loaded);
                    entity = loaded;
                    interact(level, root, player);
                    gate.tick(level.getBlockState(root), level, root, level.random);
                    helper.assertTrue(level.getBlockState(root).getValue(BarrierBlock.STEP) == 19, "途中反向不跳姿态");
                    for (int i = 0; i < 19; i++) gate.tick(level.getBlockState(root), level, root, level.random);
                    helper.assertTrue(entity.assembly().length == 0, "完全降下后释放杆件");
                    helper.assertTrue(level.getBlockState(root.above()).getValue(BarrierPartBlock.CONNECTED), "降下后恢复静态连接段且无插值错位");
                    for (int i = 1; i <= length; i++) helper.assertTrue(level.getBlockState(root.above().relative(facing.getClockWise(), i))
                            .is(i == joint ? TrafficBlocks.BARRIER_HINGE.get() : TrafficBlocks.BARRIER_ROD.get()), "原位归还杆或关节");
                    helper.assertTrue(level.getBlockState(detached).is(TrafficBlocks.BARRIER_ROD.get()), "断链外的独立杆没有被驱动");
                    supports(helper,root,facing,length,joint);
                    if (facing == Direction.NORTH && length == 7 && joint == 0) collision(helper, gate, root, player);
                    player.setGameMode(GameType.ADVENTURE);
                    interact(level, root, player);
                    helper.assertTrue(!level.getBlockState(root).getValue(BarrierBlock.OPEN), "无编辑权限不捕获杆链");
                    player.setGameMode(GameType.SURVIVAL);
                    // 第二次启动后拆主机，逐格检查孤立占位归还，不能凭空消失或重复生成杆件。
                    interact(level, root, player);
                    for (int i = 0; i < 40; i++) gate.tick(level.getBlockState(root), level, root, level.random);
                    helper.assertTrue(level.getBlockState(root).getValue(BarrierBlock.STEP) == 40, "长杆和折杆都能完整升起");
                    var parts = new java.util.HashSet<BlockPos>();
                    for (var off : entity.shapes().keySet()) parts.add(root.offset(off));
                    parts.add(root.above());
                    for (int i = 1; i <= length; i++) parts.add(root.above().relative(facing.getClockWise(), i));
                    level.destroyBlock(root, false);
                    for (var pos : parts) if (level.getBlockState(pos).is(TrafficBlocks.BARRIER_PART.get()))
                        TrafficBlocks.BARRIER_PART.get().tick(level.getBlockState(pos), level, pos, level.random);
                    for (int i = 1; i <= length; i++) {
                        var pos = root.above().relative(facing.getClockWise(), i);
                        helper.assertTrue(level.getBlockState(pos).is(i == joint ? TrafficBlocks.BARRIER_HINGE.get() : TrafficBlocks.BARRIER_ROD.get()), "拆主机后归还所有杆件");
                        level.removeBlock(pos, false);
                    }
                    for (var pos : parts) helper.assertTrue(!level.getBlockState(pos).is(TrafficBlocks.BARRIER_PART.get()), "不遗留运动碰撞格");
                    level.removeBlock(detached, false);
                }
            }
            // 最后一次通过真正的计划刻完成长折臂，避免全部测试只手动调用 tick。
            var gate = TrafficBlocks.FOLDING_BARRIER.get();
            var state = gate.defaultBlockState();
            level.setBlock(root, state, Block.UPDATE_ALL);
            gate.setPlacedBy(level, root, state, player, ItemStack.EMPTY);
            for (int i = 1; i <= 9; i++) level.setBlock(root.above().east(i),
                    (i == 4 ? TrafficBlocks.BARRIER_HINGE.get() : TrafficBlocks.BARRIER_ROD.get()).defaultBlockState(), Block.UPDATE_ALL);
            var extraJoint = root.above().east(7);
            level.setBlock(extraJoint, TrafficBlocks.BARRIER_HINGE.get().defaultBlockState(), Block.UPDATE_ALL);
            interact(level, root, player);
            helper.assertTrue(((BarrierEntity)level.getBlockEntity(root)).assembly().length == 0, "第二个关节拒绝启动且保留原方块");
            level.setBlock(extraJoint, TrafficBlocks.BARRIER_ROD.get().defaultBlockState(), Block.UPDATE_ALL);
            var gap = root.above().east(3);
            level.removeBlock(gap, false);
            interact(level, root, player);
            helper.assertTrue(((BarrierEntity)level.getBlockEntity(root)).assembly().length == 2, "拆掉中间杆后只驱动仍连接的近端两格");
            interact(level, root, player);
            gate.tick(level.getBlockState(root), level, root, level.random);
            helper.assertTrue(level.getBlockState(root.above().east(2)).is(TrafficBlocks.BARRIER_ROD.get()), "首个运动刻前取消也归还可编辑方块");
            level.setBlock(gap, TrafficBlocks.BARRIER_ROD.get().defaultBlockState(), Block.UPDATE_ALL);
            var obstacle = root.above(3).east(2);
            level.setBlock(obstacle, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            interact(level, root, player);
            for (int i = 0; i < 40; i++) gate.tick(level.getBlockState(root), level, root, level.random);
            helper.assertTrue(level.getBlockState(root).getValue(BarrierBlock.STEP) < 40 && level.getBlockState(obstacle).is(Blocks.STONE), "抬升被建筑阻挡时暂停且不覆盖建筑");
            level.removeBlock(obstacle, false);
            for (int i = 0; i < 40; i++) gate.tick(level.getBlockState(root), level, root, level.random);
            helper.assertTrue(level.getBlockState(root).getValue(BarrierBlock.STEP) == 40, "移除障碍后长折臂继续升起");
            interact(level, root, player);
            for (int i = 0; i < 40; i++) gate.tick(level.getBlockState(root), level, root, level.random);
            interact(level, root, player);
            helper.runAfterDelay(50, () -> {
                try {
                    helper.assertTrue(level.getBlockState(root).getValue(BarrierBlock.STEP) == 40, "九格折臂经原生计划刻完成升起");
                    helper.assertTrue(!level.getBlockTicks().hasScheduledTick(root, gate), "主机端点无持续动画刻");
                    System.out.println("PASS modular barriers: 40 item-built chains, both legacy motors accept straight and folding chains, lengths 1/7/13, four facings, joint, detached rods, reload, collision and native scheduled motion");
                    helper.succeed();
                } finally {
                    level.removeBlock(root, false);
                    for (long chunk : forced) { var pos = new net.minecraft.world.level.ChunkPos(chunk); level.setChunkForced(pos.x, pos.z, false); }
                }
            });
        } finally { level.getServer().getPlayerList().remove(player); }
    }
    /** 检查主机连接段和全部静态杆：支撑只覆盖真实关节前的连续杆段，删除关节或断链后须同步清除。 */
    private static void supports(GameTestHelper helper, BlockPos root, Direction facing, int length, int joint) {
        var level = helper.getLevel();
        helper.assertTrue(level.getBlockState(root.above()).getValue(BarrierRodBlock.BRACED) == (joint > 0), "主机连接段按关节显示支撑");
        for (int i=1;i<=length;i++) {
            var state = level.getBlockState(root.above().relative(facing.getClockWise(),i));
            if (state.getBlock() instanceof BarrierRodBlock)
                helper.assertTrue(state.getValue(BarrierRodBlock.BRACED) == (joint > 0 && i < joint), "支撑必须随接入、移除及断链更新: " + i + " joint=" + joint);
        }
    }
    /** 以玩家手持真实方块物品调用原生 useOn，并验证恰好消耗一件物品。 */
    private static void place(GameTestHelper helper, net.minecraft.server.level.ServerPlayer player, Block block, BlockPos support, Direction face) {
        var stack = new ItemStack(block, 2);
        var hit = new BlockHitResult(Vec3.atCenterOf(support).add(face.getStepX()*.5, face.getStepY()*.5, face.getStepZ()*.5), face, support, false);
        var use = new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stack, hit);
        helper.assertTrue(((BlockItem)stack.getItem()).useOn(use).consumesAction() && stack.getCount() == 1, "实际物品成功放置并扣一件: " + block);
    }
    /** 经真实空手右键入口操作机箱，覆盖权限和捕获杆链逻辑。 */
    private static void interact(net.minecraft.server.level.ServerLevel level, BlockPos pos, net.minecraft.server.level.ServerPlayer player) {
        level.getBlockState(pos).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
    }
    /** 用真实实体验证第七格阻挡、升起通行，以及下降进入实体时自动反向。 */
    private static void collision(GameTestHelper helper, BarrierBlock gate, BlockPos root, net.minecraft.server.level.ServerPlayer player) {
        var level = helper.getLevel();
        var entity = new ArmorStand(level, root.getX()+6.5, root.getY(), root.getZ()+2);
        entity.setNoGravity(true); level.addFreshEntity(entity);
        helper.assertTrue(level.getEntitiesOfClass(ArmorStand.class, entity.getBoundingBox().inflate(1)).contains(entity), "防夹测试实体已进入世界空间索引");
        try {
            entity.move(MoverType.SELF, new Vec3(0,0,-3));
            helper.assertTrue(entity.getZ() > root.getZ(), "第七格静态杆真实阻挡实体");
            entity.setPos(root.getX()+6.5, root.getY(), root.getZ()+2);
            interact(level, root, player);
            for (int i = 0; i < 40; i++) gate.tick(level.getBlockState(root), level, root, level.random);
            entity.move(MoverType.SELF, new Vec3(0,0,-3));
            helper.assertTrue(entity.getZ() < root.getZ()-.9, "长杆升起后车辆位置可通过");
            entity.setPos(root.getX()+6.5, root.getY(), root.getZ()+.15);
            interact(level, root, player);
            for (int i = 0; i < 40 && !level.getBlockState(root).getValue(BarrierBlock.OPEN); i++) gate.tick(level.getBlockState(root), level, root, level.random);
            helper.assertTrue(level.getBlockState(root).getValue(BarrierBlock.OPEN), "下降到实体时自动反向: " + level.getBlockState(root) + " entity=" + entity.getBoundingBox());
            entity.discard();
            level.setBlock(root, level.getBlockState(root).setValue(BarrierBlock.OPEN, false), Block.UPDATE_CLIENTS);
            for (int i = 0; i < 40; i++) gate.tick(level.getBlockState(root), level, root, level.random);
        } finally { entity.discard(); }
    }
}
