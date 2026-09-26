package top.nanhaiblog.slcatcityfacilities.block;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 共用信号设备的四向贴杆安装、碰撞轮廓与右键入口。 */
public abstract class MountedSignalBlock extends FacilityBlock implements net.minecraft.world.level.block.EntityBlock {
    public static final EnumProperty<SignalMount> MOUNT = EnumProperty.create("mount", SignalMount.class);
    private final Map<SignalMount, Map<Direction, VoxelShape>> mountedShapes = new EnumMap<>(SignalMount.class);

    /** 根据朝北轮廓预计算安装位移；具体灯态由子类设置。 */
    protected MountedSignalBlock(Properties properties, VoxelShape northShape) {
        super(properties, northShape);
        for (SignalMount mount : SignalMount.values()) {
            mountedShapes.put(mount, Shapes.rotateHorizontal(northShape.move(mount.lateralOffset(), 0, mount.blockOffset())));
        }
        registerDefaultState(defaultBlockState().setValue(MOUNT, SignalMount.NONE));
    }

    /** 将安装位置加入原生状态，使贴杆位移参与同步和存档。 */
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MOUNT);
    }

    /** 点击杆件侧面时朝外安装，按杆件边界选择贴合位移；其他位置保留自由放置。 */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        Direction face = context.getClickedFace();
        if (face.getAxis().isHorizontal() && !context.replacingClickedOnBlock()) {
            BlockPos support = context.getClickedPos().relative(face.getOpposite());
            BlockState structure = context.getLevel().getBlockState(support);
            // 双灯杆由竖灯物品处理两个安装位，其他灯型不能退回单灯贴杆逻辑。
            if (structure.getBlock() instanceof DoublePoleBlock || structure.getBlock() instanceof PoleSignalBlock) return null;
            if (structure.getBlock() instanceof FacilityBlock && !(structure.getBlock() instanceof MountedSignalBlock)) {
                SignalMount mount = SignalMount.forSurface(structure.getShape(context.getLevel(), support).bounds(), face);
                return state.setValue(FACING, face).setValue(MOUNT, mount);
            }
        }
        return state;
    }

    /** 与模型使用同一个安装位移，保证贴杆后的轮廓、碰撞与右键命中位置一致。 */
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return mountedShapes.get(state.getValue(MOUNT)).get(state.getValue(FACING));
    }

    /** 镜像紧凑灯位时翻转横向偏移，保持灯体与镜像后横撑的安装端一致。 */
    @Override
    public BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        BlockState result = super.mirror(state, mirror);
        if (mirror == net.minecraft.world.level.block.Mirror.NONE) return result;
        return switch (state.getValue(MOUNT)) {
            case PAIR_FRONT_LEFT -> result.setValue(MOUNT, SignalMount.PAIR_FRONT_RIGHT);
            case PAIR_FRONT_RIGHT -> result.setValue(MOUNT, SignalMount.PAIR_FRONT_LEFT);
            case PAIR_ROOT_LEFT -> result.setValue(MOUNT, SignalMount.PAIR_ROOT_RIGHT);
            case PAIR_ROOT_RIGHT -> result.setValue(MOUNT, SignalMount.PAIR_ROOT_LEFT);
            case DOUBLE_LEFT -> result.setValue(MOUNT, SignalMount.DOUBLE_RIGHT);
            case DOUBLE_RIGHT -> result.setValue(MOUNT, SignalMount.DOUBLE_LEFT);
            default -> result;
        };
    }

    /** 空手不打开设置，扳手物品是唯一配置入口。 */
    //? if >=1.21.1 {
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hitResult) { return InteractionResult.PASS; }
    //?}

    /** 为已有灯型提供独立连接与显示配置，保留所有原生方块状态。 */
    @Override
    public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new top.nanhaiblog.slcatcityfacilities.control.SignalEntity(pos, state);
    }

    /** 只在服务端运行灯具计时，客户端接收同步后的显示结果。 */
    @Override
    public <T extends net.minecraft.world.level.block.entity.BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(
            Level level, BlockState state, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        return level.isClientSide() ? null : (world, pos, blockState, entity) -> {
            if (entity instanceof top.nanhaiblog.slcatcityfacilities.control.SignalEntity signal) signal.tickSignal();
        };
    }
}
