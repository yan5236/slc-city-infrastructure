package top.nanhaiblog.slcatcityfacilities.barrier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks;

/** 动态占位格通过持久化主机引用查询本格碰撞；仅实际杆格与原安装格占用空间。 */
//? if >=1.21.11 {
@org.jspecify.annotations.NullMarked
//?}
@SuppressWarnings("CommentedOutCode") // Stonecutter 将旧版覆写入口保存为条件注释。
public final class BarrierPartBlock extends Block implements net.minecraft.world.level.block.EntityBlock {
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty CONNECTED = net.minecraft.world.level.block.state.properties.BooleanProperty.create("connected");
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 1, BarrierGeometry.CELLS - 1);
    /** 占位格不单独掉落，不允许活塞搬移；真实形状由所属道闸当前姿态决定。 */
    public BarrierPartBlock(Properties properties) {
        super(properties.dynamicShape().strength(-1, 3600000).noLootTable().pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(CELL, 1).setValue(FacilityBlock.FACING, Direction.NORTH).setValue(CONNECTED,false).setValue(BarrierRodBlock.BRACED,false).setValue(BarrierRodBlock.MIRRORED,false));
    }
    /** 保留旧 cell 状态兼容原存档；新归属使用实体坐标，不限制杆长。 */
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(CELL, FacilityBlock.FACING, CONNECTED, BarrierRodBlock.BRACED, BarrierRodBlock.MIRRORED); }
    /** 每个运动格只保存归属，不安装逐刻实体更新。 */
    @Override
    public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new BarrierEntity(pos, state); }
    /** 从当前位置读取已验证身份的主机；缺少实体、归属不符或主机区块未加载时返回空，不触发加载。 */
    //? if >=1.21.11 {
    @org.jspecify.annotations.Nullable
    //?}
    public static BarrierEntity owner(BlockGetter level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof BarrierEntity part) || part.owner == null) return null;
        if (level instanceof Level world && !LoadedChunks.contains(world, part.owner)) return null;
        return level.getBlockEntity(part.owner) instanceof BarrierEntity gate
                && gate.getBlockState().getBlock() instanceof BarrierBlock && gate.identity.equals(part.ownerId) ? gate : null;
    }
    /** 按本格归属取得主机碰撞；无有效主机时返回空形状，运动杆格与机箱上半格返回各自精细形状。 */
    //? if <=1.20.4 {
    /*// 旧版原生入口仍要求覆写，调用者通过 BlockState 分派。
    @SuppressWarnings("deprecation")
    *///?}
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        var gate = owner(level, pos);
        if (gate == null) return Shapes.empty();
        if (pos.equals(gate.getBlockPos().above())) {
            var cabinet = ((BarrierBlock) gate.getBlockState().getBlock()).cabinet(true);
            return Shapes.or(cabinet, gate.shapes().getOrDefault(pos.subtract(gate.getBlockPos()), Shapes.empty()));
        }
        return gate.shapes().getOrDefault(pos.subtract(gate.getBlockPos()), Shapes.empty());
    }
    /** 已确认机箱被移除的孤立格允许覆盖，避免跨区块卸载留下不可编辑的空气。 */
    //? if <=1.20.4 {
    /*// 旧版原生入口仍要求覆写，调用者通过 BlockState 分派。
    @SuppressWarnings("deprecation")
    *///?}
    @Override
    public boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return false; // 孤立格先归还保存的杆件，再由玩家编辑，禁止覆盖导致物品丢失。
    }
    /** 仅机箱上半部可以开关，点击远端杆件不触发动作。 */
    //? if >=1.21.1 {
    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
    //?} else {
    /*// 旧原生入口没有替代的覆写签名。
    @SuppressWarnings("deprecation")
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
    *///?}
        var gate = owner(level, pos);
        if (gate == null || !pos.equals(gate.getBlockPos().above())) return InteractionResult.PASS;
        double x = hit.getLocation().x - pos.getX(), z = hit.getLocation().z - pos.getZ();
        if (x < 3.7 / 16 || x > 12.3 / 16 || z < 3.7 / 16 || z > 12.3 / 16
                || hit.getLocation().y - pos.getY() > 5.0 / 16) return InteractionResult.PASS;
        return ((BarrierBlock) gate.getBlockState().getBlock()).toggle(gate.getBlockState(), level, gate.getBlockPos(), player);
    }
    /** 新放置的占位格只安排一次完整性检查，不安装永久 ticker。 */
    //? if <=1.20.4 {
    /*// 旧版原生入口仍要求覆写，调用者通过 BlockState 分派。
    @SuppressWarnings("deprecation")
    *///?}
    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!level.isClientSide() && !old.is(this)) level.scheduleTick(pos, this, 1);
    }
    /** 邻居变化时延后检查，避免批量放置时观察到尚未完成的结构。 */
    //? if >=1.21.11 {
    @Override
    public BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level, net.minecraft.world.level.ScheduledTickAccess ticks,
            BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        ticks.scheduleTick(pos, this, 1);
        return connection(state,level,pos);
    }
    //?} else {
    /*// 旧原生入口没有替代的覆写签名。
    @SuppressWarnings("deprecation")
    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        level.scheduleTick(pos, this, 1);
        return connection(state,level,pos);
    }
    *///?}
    /** 上半机箱按实际安装侧定向静态连接段；完全落杆且关节连通时显示支撑与轴座，保持显示和碰撞同步。 */
    private static BlockState connection(BlockState state, BlockGetter level, BlockPos pos) {
        var gate = owner(level,pos);
        boolean connected = gate != null && pos.equals(gate.getBlockPos().above()) && gate.assembly().length == 0
                && !gate.displayAssembly().bones.isEmpty();
        if (gate != null) state = state.setValue(FacilityBlock.FACING,gate.armFacing()).setValue(BarrierRodBlock.MIRRORED,gate.mirrored());
        return state.setValue(CONNECTED,connected).setValue(BarrierRodBlock.BRACED,connected
                && BarrierRodBlock.hasBracing(level,pos.relative(state.getValue(FacilityBlock.FACING).getClockWise()),state.getValue(FacilityBlock.FACING)));
    }
    /** 刷新连接段并整链修正静止杆的支撑与镜像；显式更新每节，避免旧存档已有正确状态阻断迁移。 */
    public static void refreshConnection(Level level, BlockPos pos) {
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof BarrierPartBlock) {
            var next = connection(state,level,pos);
            if (next != state) level.setBlock(pos,next,Block.UPDATE_ALL);
            var gate = owner(level,pos);
            if (gate == null || !pos.equals(gate.getBlockPos().above()) || gate.assembly().length != 0) return;
            Direction facing = gate.armFacing();
            var rods = new java.util.ArrayList<BlockPos>();
            int joint = 0;
            for (var cursor = pos.relative(facing.getClockWise()); LoadedChunks.contains(level,cursor); cursor = cursor.relative(facing.getClockWise())) {
                var segment = level.getBlockState(cursor);
                if (!(segment.getBlock() instanceof BarrierRodBlock rod) || segment.getValue(FacilityBlock.FACING) != facing) break;
                rods.add(cursor);
                if (rod.hinge && joint == 0) joint = rods.size();
            }
            for (int i=0;i<rods.size();i++) {
                var rodPos = rods.get(i);
                var segment = level.getBlockState(rodPos);
                var supported = segment.setValue(BarrierRodBlock.BRACED,joint > 1 && i+1 < joint).setValue(BarrierRodBlock.MIRRORED,gate.mirrored());
                if (supported != segment) level.setBlock(rodPos,supported,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }
    /** 相连杆件之间去掉唯一的接合端面，外露处仍封口。 */
    //? if <=1.20.4 {
    /*@SuppressWarnings("deprecation")
    *///?}
    @Override
    public boolean skipRendering(BlockState state, BlockState neighbor, Direction direction) {
        return state.getValue(CONNECTED) && direction == state.getValue(FacilityBlock.FACING).getClockWise()
                && neighbor.getBlock() instanceof BarrierRodBlock && neighbor.getValue(BarrierRodBlock.MIRRORED) == state.getValue(BarrierRodBlock.MIRRORED)
                && neighbor.getValue(FacilityBlock.FACING) == state.getValue(FacilityBlock.FACING);
    }
    /** 每秒检查归属并刷新静态支撑；主机被移除后归还原杆件，未加载区块暂缓且不丢物品。 */
    //? if <=1.20.4 {
    /*// 旧版原生入口仍要求覆写，调用者通过 BlockState 分派。
    @SuppressWarnings("deprecation")
    *///?}
    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof BarrierEntity part)) { level.removeBlock(pos, false); return; }
        if (part.owner != null && !LoadedChunks.contains(level, part.owner)) { level.scheduleTick(pos, this, 20); return; }
        if (owner(level, pos) == null) {
            if (part.anchor > 0) level.setBlock(pos, (part.hinge
                    ? top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks.BARRIER_HINGE.get()
                    : top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks.BARRIER_ROD.get()).defaultBlockState()
                    .setValue(FacilityBlock.FACING, state.getValue(FacilityBlock.FACING)).setValue(BarrierRodBlock.PHASE,(part.anchor-1)%3)
                    .setValue(BarrierRodBlock.MIRRORED,state.getValue(BarrierRodBlock.MIRRORED)), Block.UPDATE_ALL);
            else level.removeBlock(pos, false);
        } else {
            // 利用已有归属检查刷新旧存档的连接段，状态变化会通知相邻杆去掉旧版误加的支撑。
            if (part.anchor == -1) refreshConnection(level,pos);
            level.scheduleTick(pos, this, 20);
        }
    }
}
