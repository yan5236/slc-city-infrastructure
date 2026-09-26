package top.nanhaiblog.slcatcityfacilities.block;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 双格控制柜复用原生空间检查和联动拆除，配时状态仅保存在下半部。 */
public final class ControllerBlock extends DoublePlantBlock implements net.minecraft.world.level.block.EntityBlock {
    //? if >=1.20.4
    public static final MapCodec<ControllerBlock> CODEC = simpleCodec(ControllerBlock::new);
    private static final Map<Direction, VoxelShape> LOWER = Shapes.rotateHorizontal(Block.box(0, 0, 1, 16, 16, 15));
    private static final Map<Direction, VoxelShape> UPPER = Shapes.rotateHorizontal(Block.box(0, 0, 1, 16, 11.4, 15));

    /** 初始化朝北的下半柜体；上下半部共享同一个注册方块和物品。 */
    public ControllerBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FacilityBlock.FACING, Direction.NORTH));
    }

    /** 为原生方块编解码返回控制柜自身类型。 */
    //? if >=1.20.4 {
    @Override
    public MapCodec<ControllerBlock> codec() {
        return CODEC;
    }
    //?}

    /** 在原生上下半部属性之外记录柜门朝向。 */
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FacilityBlock.FACING);
    }

    /** 先由原生逻辑检查上方空间和世界高度，再让柜门朝向玩家。 */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(FacilityBlock.FACING, context.getHorizontalDirection().getOpposite());
    }

    /** 放置上半柜体时复制下半朝向，避免原生默认状态丢失旋转。 */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    /** 下半柜体需要坚实地面，上半柜体沿用原生的下半完整性检查。 */
    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? super.canSurvive(state, level, pos)
                : level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    /** 每半部仅占用本格内的模型高度，支持上半柜门的选中与碰撞。 */
    //? if <=1.20.4 {
    /*// 旧版以弃用标记限制直接调用，但仍要求子类覆写此原生入口。
    @SuppressWarnings("deprecation")
    *///?}
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(HALF) == DoubleBlockHalf.LOWER ? LOWER : UPPER).get(state.getValue(FacilityBlock.FACING));
    }

    /** 结构旋转仅修改柜门朝向，保持上下半部身份。 */
    //? if <=1.20.4 {
    /*// 旧版以弃用标记限制直接调用，但仍要求子类覆写此原生入口。
    @SuppressWarnings("deprecation")
    *///?}
    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FacilityBlock.FACING, rotation.rotate(state.getValue(FacilityBlock.FACING)));
    }

    /** 结构镜像复用四向旋转规则。 */
    //? if <=1.20.4 {
    /*// 旧版以弃用标记限制直接调用，但仍要求子类覆写此原生入口。
    @SuppressWarnings("deprecation")
    *///?}
    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FacilityBlock.FACING)));
    }
    /** 下半部创建控制实体，上半部交互统一定位到下半部。 */
    @Override
    public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new top.nanhaiblog.slcatcityfacilities.control.ControllerEntity(pos, state) : null;
    }
}
