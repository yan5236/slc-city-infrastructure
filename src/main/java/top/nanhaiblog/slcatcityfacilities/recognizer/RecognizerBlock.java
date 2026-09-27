package top.nanhaiblog.slcatcityfacilities.recognizer;

import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;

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

/** 双格识别器复用原生空间检查和联动拆除，外观状态仅保存在下半部。 */
public final class RecognizerBlock extends DoublePlantBlock implements net.minecraft.world.level.block.EntityBlock {
    //? if >=1.20.4
    public static final MapCodec<RecognizerBlock> CODEC = simpleCodec(RecognizerBlock::new);
    private static final Map<Direction, VoxelShape> LOWER = Shapes.rotateHorizontal(Block.box(3, 0, 3, 13, 16, 13));
    private static final Map<Direction, VoxelShape> UPPER = Shapes.rotateHorizontal(Block.box(3, 0, 3, 13, 16, 13));

    /** 初始化朝北的下半设备；上下半部共享同一个注册方块和物品。 */
    public RecognizerBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FacilityBlock.FACING, Direction.NORTH));
    }

    /** 为原生方块编解码返回识别器自身类型。 */
    //? if >=1.20.4 {
    @Override
    public MapCodec<RecognizerBlock> codec() {
        return CODEC;
    }
    //?}

    /** 在原生上下半部属性之外记录识别器朝向。 */
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FacilityBlock.FACING);
    }

    /** 先由原生逻辑检查上方空间和世界高度，再让识别器朝向玩家。 */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(FacilityBlock.FACING, context.getHorizontalDirection().getOpposite());
    }

    /** 放置上半设备时复制下半朝向，避免原生默认状态丢失旋转。 */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    /** 下半设备需要坚实地面，上半设备沿用原生的下半完整性检查。 */
    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? super.canSurvive(state, level, pos)
                : level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    /** 每半部仅占用本格内的模型高度，支持上半识别器的选中与碰撞。 */
    //? if <=1.20.4 {
    /*// 旧版以弃用标记限制直接调用，但仍要求子类覆写此原生入口。
    @SuppressWarnings("deprecation")
    *///?}
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(HALF) == DoubleBlockHalf.LOWER ? LOWER : UPPER).get(state.getValue(FacilityBlock.FACING));
    }

    /** 结构旋转仅修改识别器朝向，保持上下半部身份。 */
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
    /** 下半部创建识别器实体，上半部交互统一定位到下半部。 */
    @Override
    public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new RecognizerEntity(pos, state) : null;
    }
    /** 两半部空手右键统一修改主实体；持工具时让物品入口处理，避免同时切换状态。 */
    //? if >=1.21.1 {
    @Override
    public net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
    //?} else {
    /*@SuppressWarnings("deprecation")
    @Override
    public net.minecraft.world.InteractionResult use(BlockState state, Level level, BlockPos pos,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
    *///?}
        var items = top.nanhaiblog.slcatcityfacilities.registry.TrafficItems.ANGLE_ROTATOR.get();
        var transformer = top.nanhaiblog.slcatcityfacilities.registry.TrafficItems.MODEL_TRANSFORMER.get();
        if (player.getMainHandItem().is(items) || player.getOffhandItem().is(items)
                || player.getMainHandItem().is(transformer) || player.getOffhandItem().is(transformer)) return net.minecraft.world.InteractionResult.PASS;
        var root = top.nanhaiblog.slcatcityfacilities.control.ControlAccess.base(level, pos);
        if (player instanceof net.minecraft.server.level.ServerPlayer server
                && top.nanhaiblog.slcatcityfacilities.control.ControlAccess.allowed(server, root, true)
                && level.getBlockEntity(root) instanceof RecognizerEntity device) device.cycleStatus();
        return net.minecraft.world.InteractionResult.SUCCESS;
    }
}
