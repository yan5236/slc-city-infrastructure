package top.nanhaiblog.slcatcityfacilities.block;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 提供杆件和信号灯共用的水平朝向与碰撞体。 */
public class FacilityBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    private final Map<Direction, VoxelShape> shapes;

    /** 按北向模型的包围形状预计算四个方向，避免每次碰撞查询重复旋转。 */
    public FacilityBlock(Properties properties, VoxelShape northShape) {
        super(properties);
        shapes = Shapes.rotateHorizontal(northShape);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    /** 声明水平朝向，使放置方向可随区块存档和同步。 */
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** 默认放置时使模型正面朝向玩家；特殊杆件可覆盖此放置规则。 */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /** 返回当前方向的轮廓；默认碰撞查询复用相同形状。 */
    //? if <=1.20.4 {
    /*// 旧版以弃用标记限制直接调用，但仍要求子类覆写此原生入口。
    @SuppressWarnings("deprecation")
    *///?}
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state.getValue(FACING));
    }

    /** 结构旋转仅更新朝向，不改变其他方块属性。 */
    //? if <=1.20.4 {
    /*// 旧版以弃用标记限制直接调用，但仍要求子类覆写此原生入口。
    @SuppressWarnings("deprecation")
    *///?}
    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    /** 结构镜像通过原生朝向规则计算旋转结果。 */
    //? if <=1.20.4 {
    /*// 旧版以弃用标记限制直接调用，但仍要求子类覆写此原生入口。
    @SuppressWarnings("deprecation")
    *///?}
    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }
}
