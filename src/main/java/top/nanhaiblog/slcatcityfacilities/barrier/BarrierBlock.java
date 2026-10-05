package top.nanhaiblog.slcatcityfacilities.barrier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks;
//? if >=1.21.11 {
import org.jspecify.annotations.Nullable;
//?}

/** 可拼装道闸主机；方块状态保存姿态，实体保存实际捕获的杆链和关节位置。 */
//? if >=1.21.11 {
@org.jspecify.annotations.NullMarked
//?}
@SuppressWarnings("CommentedOutCode") // Stonecutter 将旧版必需的覆写入口保存为条件注释。
public final class BarrierBlock extends Block implements EntityBlock {
    public static final IntegerProperty STEP = IntegerProperty.create("step", 0, BarrierGeometry.LAST_STEP);
    public static final BooleanProperty OPEN = BooleanProperty.create("open");
    public final BarrierGeometry geometry;

    /** 绑定款式并禁用形状静态缓存、活塞搬移，避免拆散多格机械结构。 */
    public BarrierBlock(Properties properties, BarrierGeometry geometry) {
        super(properties.dynamicShape().pushReaction(PushReaction.BLOCK));
        this.geometry = geometry;
        registerDefaultState(defaultBlockState().setValue(FacilityBlock.FACING, Direction.NORTH).setValue(STEP, 0).setValue(OPEN, false));
    }
    /** 注册方向、动画进度和目标端点；进度只有 41 档，不随实例数量增加类型。 */
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FacilityBlock.FACING, STEP, OPEN); }
    /** 按放置上下文检查机箱两格、权限与实体空间；不能放置时返回空，杆件由玩家另行拼装。 */
    //? if >=1.21.11 {
    @org.jspecify.annotations.Nullable
    //?}
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        Level level = context.getLevel();
        BlockPos root = context.getClickedPos();
        for (int y = 0; y <= 1; y++) {
            BlockPos pos = root.above(y);
            if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos) || !LoadedChunks.contains(level, pos)) return null;
            if (context.getPlayer() != null && (!context.getPlayer().mayBuild() || !level.mayInteract(context.getPlayer(), pos))) return null;
            if (y > 0 && !level.getBlockState(pos).isAir()) return null;
            if (!level.getFluidState(pos).isEmpty() || !level.isUnobstructed(null,
                    cabinet(y > 0).move(pos.getX(), pos.getY(), pos.getZ()))) return null;
        }
        return defaultBlockState().setValue(FacilityBlock.FACING, facing);
    }
    /** 成功放置后仅建立机箱上半部；placer 可为空，杆链仍由玩家另行拼装。 */
    @Override
    public void setPlacedBy(Level level, BlockPos root, BlockState state,
            //? if >=1.21.11 {
            @org.jspecify.annotations.Nullable
            //?}
            LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide() && level.getBlockEntity(root) instanceof BarrierEntity gate)
            putPart(level, root.above(), gate, -1, false);
    }
    /** 机箱实体保存杆链与联动状态，动画步数保存在方块状态。 */
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new BarrierEntity(pos, state); }
    /** 返回主机真实裁切形状；原生进度检查可能以邻格坐标查询旧状态，仅匹配主机实体时读取动画碰撞。 */
    //? if <=1.20.4 {
    /*// 旧版原生入口仍要求覆写，调用者通过 BlockState 分派。
    @SuppressWarnings("deprecation")
    *///?}
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        var base = cabinet(false);
        return level.getBlockEntity(pos) instanceof BarrierEntity gate && gate.getBlockState().getBlock() instanceof BarrierBlock
                ? net.minecraft.world.phys.shapes.Shapes.or(base, gate.shapes().getOrDefault(BlockPos.ZERO, net.minecraft.world.phys.shapes.Shapes.empty())) : base;
    }
    /** 原生右键入口只允许有编辑权限的玩家操作，潜行时让出交互。 */
    //? if >=1.21.1 {
    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
    //?} else {
    /*// 旧原生入口没有替代的覆写签名。
    @SuppressWarnings("deprecation")
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
    *///?}
        return toggle(state, level, pos, player);
    }
    /** 机箱上下部共用切换入口；持连接仪时让出物品交互，避免连接操作触发升降。 */
    public InteractionResult toggle(BlockState state, Level level, BlockPos pos, Player player) {
        if (player.getMainHandItem().getItem() instanceof top.nanhaiblog.slcatcityfacilities.item.SignalLinkerItem
                || player.getOffhandItem().getItem() instanceof top.nanhaiblog.slcatcityfacilities.item.SignalLinkerItem) return InteractionResult.PASS;
        if (player.isShiftKeyDown() || !player.mayBuild() || !level.mayInteract(player, pos)) return InteractionResult.PASS;
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof BarrierEntity gate) {
            if (!gate.traffic.readers.isEmpty()) return InteractionResult.FAIL;
            if (upperBlocked(level,pos,gate)) return InteractionResult.PASS;
            if (gate.assembly().length == 0 && assemblyBlocked(level, pos, gate, player)) return InteractionResult.PASS;
            level.setBlock(pos, state.cycle(OPEN), Block.UPDATE_CLIENTS);
            level.scheduleTick(pos, this, 1);
        }
        return InteractionResult.SUCCESS;
    }
    /** 联动主机空闲时每五刻扫描，开闸及运动中每刻判断过杆以立即下降；客户端返回空 ticker，未连接设备不扫描。 */
    @Override
    public <T extends BlockEntity>
            //? if >=1.21.11 {
            @Nullable
            //?}
            BlockEntityTicker<T> getTicker(Level level, BlockState state, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        return level.isClientSide() ? null : (world,pos,current,entity) -> {
            if((world.getGameTime()%5==0 || current.getValue(OPEN) || current.getValue(STEP)>0)
                    && entity instanceof BarrierEntity gate) gate.traffic.tick((ServerLevel)world,pos,gate);
        };
    }
    /** 服务端联动显式设定目标；捕获杆链失败返回 false，调用方不得先行扣位。 */
    public boolean remote(ServerLevel level, BlockPos pos, BarrierEntity gate, boolean open) {
        var state=level.getBlockState(pos);
        if(upperBlocked(level,pos,gate)) return false;
        if(open && gate.assembly().length==0 && assemblyBlocked(level,pos,gate,null)) return false;
        if(state.getValue(OPEN)!=open) level.setBlock(pos,state.setValue(OPEN,open),Block.UPDATE_CLIENTS);
        level.scheduleTick(pos,this,1);return true;
    }
    /** 每次仅推进一档；缺失区块暂停，不强制加载；下降遇到实体时自动抬杆防夹。 */
    //? if <=1.20.4 {
    /*// 旧版原生入口仍要求覆写，调用者通过 BlockState 分派。
    @SuppressWarnings("deprecation")
    *///?}
    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos root, RandomSource random) {
        if (!(level.getBlockEntity(root) instanceof BarrierEntity gate)) return;
        if (upperBlocked(level,root,gate)) return;
        if(!state.getValue(OPEN) && state.getValue(STEP)>0 && gate.traffic.blocksClosing(level)) {
            level.setBlock(root,state.setValue(OPEN,true),Block.UPDATE_CLIENTS);level.scheduleTick(root,this,1);return;
        }
        int step = state.getValue(STEP), target = state.getValue(OPEN) ? BarrierGeometry.LAST_STEP : 0;
        if (step == target) {
            if (step == 0 && gate.assembly().length > 0) release(level, root, gate);
            return;
        }
        if (gate.assembly().length == 0) { level.setBlock(root, state.setValue(STEP, 0).setValue(OPEN, false), Block.UPDATE_CLIENTS); return; }
        int next = step + Integer.signum(target-step);
        Direction facing = gate.armFacing();
        var before = gate.shapes();
        var after = gate.assembly().shapes(next, facing);
        // ponytail: 极长杆的防穿透细分开销随长度增加；需要更大规模时改用连续旋转扫掠求交。
        int samples = Math.max(1, (int) Math.ceil((gate.assembly().length + 1) * Math.abs(geometry.angle(next)-geometry.angle(step)) * Math.PI / 180 * 8));
        for (var pos : occupied(root, gate, before)) {
            if (!LoadedChunks.contains(level, pos)) { level.scheduleTick(root, this, 20); return; }
            if (!pos.equals(root) && BarrierPartBlock.owner(level, pos) != gate) { level.scheduleTick(root, this, 20); return; }
        }
        for (int i = 1; i <= samples; i++) {
            var swept = i == samples ? after : gate.assembly().shapes(step + (next-step) * (double)i/samples, facing);
            int blocked = obstruction(level, root, gate, swept);
            if (blocked != 0) {
                if (blocked == 2 && target == 0) level.setBlock(root, state.setValue(OPEN, true), Block.UPDATE_CLIENTS);
                level.scheduleTick(root, this, blocked == 3 ? 20 : 5);
                return;
            }
        }
        var needed = occupied(root, gate, after);
        for (var pos : needed) if (!pos.equals(root) && BarrierPartBlock.owner(level, pos) != gate) putPart(level, pos, gate, 0, false);
        level.setBlock(root, state.setValue(STEP, next), Block.UPDATE_CLIENTS);
        for (var pos : occupied(root, gate, before)) if (!needed.contains(pos) && BarrierPartBlock.owner(level, pos) == gate) level.removeBlock(pos, false);
        if (next == 0) release(level, root, gate);
        else if (next != target) level.scheduleTick(root, this, 1);
    }

    /** 尝试补齐机箱上半格；已连接或补齐成功返回 false，被其他方块占用时返回 true。 */
    private static boolean upperBlocked(Level level, BlockPos root, BarrierEntity gate) {
        if (BarrierPartBlock.owner(level,root.above()) == gate) return false;
        if (!level.getBlockState(root.above()).isAir()) return true;
        putPart(level,root.above(),gate,-1,false);
        return false;
    }
    /** 上半机箱邻居变化时安排完整性检查，空洞在下一计划刻恢复。 */
    //? if >=1.21.11 {
    @Override
    public BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level, net.minecraft.world.level.ScheduledTickAccess ticks,
            BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        if (direction == Direction.UP) ticks.scheduleTick(pos,this,1);
        return state;
    }
    //?} else {
    /*@SuppressWarnings("deprecation")
    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, net.minecraft.world.level.LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        if (direction == Direction.UP) level.scheduleTick(pos,this,1);
        return state;
    }
    *///?}
    /** 根据 upper 选择机箱上半格或底座碰撞；固定杆不参与空载机箱形状。 */
    public VoxelShape cabinet(boolean upper) {
        return upper ? Block.box(3.7, 0, 3.7, 12.3, 5, 12.3) : Block.box(3.7, 0, 3.7, 12.3, 16, 12.3);
    }

    /** 从安装侧尝试捕获连续同向杆链；player 为空时由联动操作；校验失败返回 true 且不捕获杆件。 */
    private boolean assemblyBlocked(Level level, BlockPos root, BarrierEntity gate,
            //? if >=1.21.11 {
            @org.jspecify.annotations.Nullable
            //?}
            Player player) {
        Direction facing = gate.armFacing(), arm = facing.getClockWise();
        if (gate.connectedRod(facing.getOpposite())) return true;
        int length = 0, joint = 0;
        while (true) {
            BlockPos pos = root.above().relative(arm, length + 1);
            if (!LoadedChunks.contains(level, pos)) return true;
            var rod = level.getBlockState(pos);
            if (!(rod.getBlock() instanceof BarrierRodBlock segment) || rod.getValue(FacilityBlock.FACING) != facing) break;
            if ((player != null && !level.mayInteract(player, pos)) || !level.getWorldBorder().isWithinBounds(pos)) return true;
            length++;
            if (segment.hinge) {
                if (joint != 0 || length == 1) return true;
                joint = length;
            }
        }
        if (length == 0) return true;
        var chain = new BarrierAssembly(length, joint);
        var closed = (gate.mirrored() ? chain.mirrored() : chain).shapes(0, facing);
        for (var offset : closed.keySet()) {
            var pos = root.offset(offset);
            if (!LoadedChunks.contains(level, pos) || (player != null && !level.mayInteract(player, pos))) return true;
            var existing = level.getBlockState(pos);
            if (!pos.equals(root) && !pos.equals(root.above()) && !existing.isAir()
                    && !(existing.getBlock() instanceof BarrierRodBlock)) return true;
        }
        gate.configure(length, joint);
        for (int i = 1; i <= length; i++) putPart(level, root.above().relative(arm, i), gate, i, i == joint);
        for (var offset : closed.keySet()) {
            var pos = root.offset(offset);
            if (!pos.equals(root) && BarrierPartBlock.owner(level, pos) != gate) putPart(level, pos, gate, 0, false);
        }
        return false;
    }

    /** 结合 root、当前杆链和碰撞形状返回世界占用格，保留杆件安装格以便落杆后还原。 */
    private static java.util.Set<BlockPos> occupied(BlockPos root, BarrierEntity gate,
            java.util.Map<BlockPos, VoxelShape> shapes) {
        var positions = new java.util.HashSet<BlockPos>();
        positions.add(root); positions.add(root.above());
        for (var offset : shapes.keySet()) positions.add(root.offset(offset));
        for (int i = 1; i <= gate.assembly().length; i++) positions.add(root.above().relative(gate.armFacing().getClockWise(), i));
        return positions;
    }

    /** 验证下一段扫掠体；返回 1 表示方块，2 表示实体，3 表示区块或边界，不穿墙、不强制加载。 */
    private static int obstruction(Level level, BlockPos root, BarrierEntity gate, java.util.Map<BlockPos, VoxelShape> shapes) {
        for (var entry : shapes.entrySet()) {
            var pos = root.offset(entry.getKey());
            if (!LoadedChunks.contains(level, pos) || level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)) return 3;
            if (!pos.equals(root) && BarrierPartBlock.owner(level, pos) != gate
                    && (!level.getBlockState(pos).isAir() || !level.getFluidState(pos).isEmpty())) return 1;
            var shape = entry.getValue().move(pos.getX(), pos.getY(), pos.getZ());
            for (var entity : level.getEntities((net.minecraft.world.entity.Entity)null, shape.bounds(), e -> e.isAlive() && !e.isSpectator()
                    && !(e instanceof net.minecraft.world.entity.item.ItemEntity)))
                if (net.minecraft.world.phys.shapes.Shapes.joinIsNotEmpty(shape,
                        net.minecraft.world.phys.shapes.Shapes.create(entity.getBoundingBox()), net.minecraft.world.phys.shapes.BooleanOp.AND)) return 2;
        }
        return 0;
    }

    /** 建立带伸杆方向和镜像标记的运动格并绑定归属；保留来源信息，保证落杆和拆除后的还原位置。 */
    private static void putPart(Level level, BlockPos pos, BarrierEntity gate, int anchor, boolean hinge) {
        level.setBlock(pos, TrafficBlocks.BARRIER_PART.get().defaultBlockState()
                .setValue(FacilityBlock.FACING, gate.armFacing()).setValue(BarrierRodBlock.MIRRORED,gate.mirrored()), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof BarrierEntity part) part.bind(gate, anchor, hinge);
    }

    /** 完全降下后按主机与占用格还原杆件；实体缺失的格跳过并交给占位格完整性检查，不生成额外掉落。 */
    private static void release(Level level, BlockPos root, BarrierEntity gate) {
        var occupied = occupied(root, gate, gate.shapes());
        Direction facing = gate.armFacing();
        for (var pos : occupied) if (!pos.equals(root) && !pos.equals(root.above()) && BarrierPartBlock.owner(level, pos) == gate) {
            if (!(level.getBlockEntity(pos) instanceof BarrierEntity part)) continue;
            if (part.anchor > 0) level.setBlock(pos, (part.hinge ? TrafficBlocks.BARRIER_HINGE.get() : TrafficBlocks.BARRIER_ROD.get())
                    .defaultBlockState().setValue(FacilityBlock.FACING, facing).setValue(BarrierRodBlock.MIRRORED,gate.mirrored()).setValue(BarrierRodBlock.PHASE,(part.anchor-1)%3)
                    .setValue(BarrierRodBlock.BRACED, !part.hinge
                            && gate.assembly().joint > 0 && part.anchor < gate.assembly().joint), Block.UPDATE_ALL);
            else level.removeBlock(pos, false);
        }
        gate.configure(0, 0);
    }
}
