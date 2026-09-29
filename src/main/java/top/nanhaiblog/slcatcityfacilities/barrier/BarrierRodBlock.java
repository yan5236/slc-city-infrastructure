package top.nanhaiblog.slcatcityfacilities.barrier;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;

/** 玩家可独立放置和拆除的闸杆或折臂关节；只有连续接到主机输出轴后才会被捕获驱动。 */
//? if >=1.21.11 {
@org.jspecify.annotations.NullMarked
//?}
@SuppressWarnings("CommentedOutCode") // Stonecutter 将旧版必需的覆写入口保存为条件注释。
public class BarrierRodBlock extends Block {
    public static final net.minecraft.world.level.block.state.properties.EnumProperty<Direction> FACING = FacilityBlock.FACING;
    public static final net.minecraft.world.level.block.state.properties.IntegerProperty PHASE = net.minecraft.world.level.block.state.properties.IntegerProperty.create("phase",0,3);
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty BRACED = net.minecraft.world.level.block.state.properties.BooleanProperty.create("braced");
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty MIRRORED = net.minecraft.world.level.block.state.properties.BooleanProperty.create("mirrored");
    private final java.util.Map<Direction, net.minecraft.world.phys.shapes.VoxelShape> shapes;
    public final boolean hinge;
    /** 杆面与主机输出轴同高，关节使用相同接头尺寸；活动结构不允许活塞拆散。 */
    public BarrierRodBlock(Properties properties, boolean hinge) {
        super(properties.pushReaction(PushReaction.BLOCK));
        shapes = new java.util.EnumMap<>(Direction.class);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var shape = Shapes.rotateHorizontal(Block.box(0, 1, 1, 16, 3, 3)).get(facing);
            if (hinge) for (var entry : BarrierAssembly.HINGE.shapes(0, facing).entrySet()) {
                var pos = entry.getKey(); shape = Shapes.or(shape,entry.getValue().move(pos.getX(),pos.getY(),pos.getZ()));
            }
            shapes.put(facing, shape);
        }
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(PHASE,0).setValue(BRACED,false).setValue(MIRRORED,false));
        this.hinge = hinge;
    }
    /** 杆件独立声明方向，不继承信号灯安装杆的业务身份。 */
    @Override
    protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, PHASE, BRACED, MIRRORED); }
    /** 返回本格杆面及关节碰撞；反向安装按深度镜像保持原轴座侧，未连主机时仍有独立实体碰撞。 */
    //? if <=1.20.4 {
    /*@SuppressWarnings("deprecation")
    *///?}
    @Override
    public net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level,
            net.minecraft.core.BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
        var shape = shapes.get(state.getValue(FACING));
        if (state.getValue(BRACED)) shape = Shapes.or(shape, Shapes.rotateHorizontal(Shapes.or(
                Block.box(0,2.8,.1,16,3.2,.45),Block.box(0,2.8,3.3,16,3.2,3.65))).get(state.getValue(FACING)));
        if (state.getValue(MIRRORED)) {
            var reflected = Shapes.empty();
            for (var box : shape.toAabbs()) reflected = Shapes.or(reflected, state.getValue(FACING).getAxis() == Direction.Axis.Z
                    ? Shapes.box(box.minX,box.minY,1-box.maxZ,box.maxX,box.maxY,1-box.minZ)
                    : Shapes.box(1-box.maxX,box.minY,box.minZ,1-box.minX,box.maxY,box.maxZ));
            return reflected;
        }
        return shape;
    }
    /** 点击杆件继承方向和镜像；首节保留机箱正面，另一侧占用、运动或目标为机箱内部时拒绝，不扣物品。 */
    //? if >=1.21.11 {
    @org.jspecify.annotations.Nullable
    //?}
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // 主机上半格属于机箱，旧版被挖空时也不能塞入一整节普通杆。
        if (context.getLevel().getBlockState(context.getClickedPos().below()).getBlock() instanceof BarrierBlock) return null;
        var neighbor = context.getLevel().getBlockState(context.getClickedPos().relative(context.getClickedFace().getOpposite()));
        Direction facing = context.getHorizontalDirection().getOpposite();
        boolean mirrored = neighbor.hasProperty(MIRRORED) && neighbor.getValue(MIRRORED);
        if ((neighbor.getBlock() instanceof BarrierRodBlock || neighbor.getBlock() instanceof BarrierBlock
                || neighbor.getBlock() instanceof BarrierPartBlock) && neighbor.hasProperty(FACING)) facing = neighbor.getValue(FACING);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var cabinetPos = context.getClickedPos().relative(side.getOpposite());
            var gate = BarrierPartBlock.owner(context.getLevel(),cabinetPos);
            if (gate == null || !cabinetPos.equals(gate.getBlockPos().above())) continue;
            Direction front = gate.getBlockState().getValue(FACING);
            if (side.getAxis() != front.getClockWise().getAxis()) continue;
            Direction selected = side.getCounterClockWise();
            if (hinge || gate.assembly().length > 0 || gate.connectedRod(selected.getOpposite())) return null;
            facing = selected;
            mirrored = selected != front;
        }
        return connectedState(defaultBlockState().setValue(FACING, facing).setValue(MIRRORED,mirrored), context.getLevel(), context.getClickedPos());
    }
    /** 继承纹理相位和安装镜像，刷新旧版反向杆深度；仅在后接主机且前方存在同向关节时显示支撑。 */
    private BlockState connectedState(BlockState state, net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos) {
        Direction facing = state.getValue(FACING);
        var back = pos.relative(facing.getCounterClockWise());
        var previous = level.getBlockState(back);
        state = state.setValue(BRACED,!hinge && hasBracing(level,pos,facing));
        if (previous.getBlock() instanceof BarrierRodBlock && previous.getValue(FACING) == facing)
            return state.setValue(PHASE,(previous.getValue(PHASE)+1)%3).setValue(MIRRORED,previous.getValue(MIRRORED));
        var owner = previous.getBlock() instanceof BarrierPartBlock ? BarrierPartBlock.owner(level,back) : null;
        if (owner != null && back.equals(owner.getBlockPos().above()) && owner.armFacing() == facing)
            return state.setValue(PHASE,0).setValue(MIRRORED,owner.mirrored());
        return state;
    }
    /** 检查当前普通杆两端的真实连接：后端须到主机、前端须到关节；断链、反向或未加载区块返回 false，不加载区块。 */
    public static boolean hasBracing(net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos, Direction facing) {
        // ponytail: 编辑时逐段扫描，长链批量更新最坏 O(n²)；若实测编辑延迟再集中到主机单次刷新。
        var cursor = pos.relative(facing.getCounterClockWise());
        while (true) {
            if (level instanceof net.minecraft.world.level.Level world && !top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks.contains(world,cursor)) return false;
            var state = level.getBlockState(cursor);
            if (state.getBlock() instanceof BarrierRodBlock rod && !rod.hinge && state.getValue(FACING) == facing) {
                cursor = cursor.relative(facing.getCounterClockWise());
                continue;
            }
            var owner = state.getBlock() instanceof BarrierPartBlock ? BarrierPartBlock.owner(level,cursor) : null;
            if (owner == null || !cursor.equals(owner.getBlockPos().above()) || owner.armFacing() != facing) return false;
            break;
        }
        cursor = pos.relative(facing.getClockWise());
        while (true) {
            if (level instanceof net.minecraft.world.level.Level world && !top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks.contains(world,cursor)) return false;
            var state = level.getBlockState(cursor);
            if (!(state.getBlock() instanceof BarrierRodBlock rod) || state.getValue(FACING) != facing) return false;
            if (rod.hinge) return true;
            cursor = cursor.relative(facing.getClockWise());
        }
    }
    /** 相邻杆增删时正向传播纹理相位、双向刷新支撑状态；数值不变时原生更新自然停止。 */
    //? if >=1.21.11 {
    @Override
    public BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level, net.minecraft.world.level.ScheduledTickAccess ticks,
            net.minecraft.core.BlockPos pos, Direction direction, net.minecraft.core.BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        return connectedState(state,level,pos);
    }
    //?} else {
    /*@SuppressWarnings("deprecation")
    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, net.minecraft.world.level.LevelAccessor level,
            net.minecraft.core.BlockPos pos, net.minecraft.core.BlockPos neighborPos) { return connectedState(state,level,pos); }
    *///?}
    /** 同向紧邻的杆节不绘制相接端面；外露端面保留，避免接缝处双面重叠闪烁。 */
    //? if <=1.20.4 {
    /*@SuppressWarnings("deprecation")
    *///?}
    @Override
    public boolean skipRendering(BlockState state, BlockState neighbor, Direction direction) {
        return (neighbor.getBlock() instanceof BarrierRodBlock || (neighbor.getBlock() instanceof BarrierPartBlock
                && neighbor.getValue(BarrierPartBlock.CONNECTED) && direction == state.getValue(FACING).getCounterClockWise()))
                && neighbor.getValue(MIRRORED) == state.getValue(MIRRORED)
                && neighbor.getValue(FACING) == state.getValue(FACING)
                && direction.getAxis() == state.getValue(FACING).getClockWise().getAxis();
    }
}
