package top.nanhaiblog.slcatcityfacilities.parking;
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

/** 双格控制柜复用原生空间检查和联动拆除，配时状态仅保存在下半部。 */
public final class ParkingServerBlock extends DoublePlantBlock implements net.minecraft.world.level.block.EntityBlock {
    //? if >=1.20.4
    public static final MapCodec<ParkingServerBlock> CODEC = simpleCodec(ParkingServerBlock::new);
    private static final Map<Direction, VoxelShape> LOWER = Shapes.rotateHorizontal(Block.box(0, 0, 1, 16, 16, 15));
    private static final Map<Direction, VoxelShape> UPPER = Shapes.rotateHorizontal(Block.box(0, 0, 1, 16, 11.4, 15));

    /** 初始化朝北的下半柜体；上下半部共享同一个注册方块和物品。 */
    public ParkingServerBlock(Properties properties) {
        super(properties.pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(FacilityBlock.FACING, Direction.NORTH));
    }

    /** 为原生方块编解码返回控制柜自身类型。 */
    //? if >=1.20.4 {
    @Override
    public MapCodec<ParkingServerBlock> codec() {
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
        if(!level.isClientSide() && level.getBlockEntity(pos) instanceof ParkingServerEntity server) {
            var tag=top.nanhaiblog.slcatcityfacilities.item.LinkerSelection.read(stack);
            //? if >=1.21.11 {
            String archive=tag.getStringOr("parkingArchive", "");
            //?} else {
            /*String archive=tag.getString("parkingArchive");
            *///?}
            boolean restored=!archive.isEmpty() && server.restore(archive);
            if(!archive.isEmpty() && !restored && placer instanceof net.minecraft.server.level.ServerPlayer player)
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("error.slcatcityfacilities.archive_conflict"),true);
            var lot=server.lot();
            if(!restored && placer!=null) { lot.proprietor=placer.getUUID().toString(); lot.revision++; }
        }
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
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new ParkingServerEntity(pos, state) : null;
    }
    /** 掉落物携带小档案引用；查询掉落本身不改变档案认领，防止预览意外释放数据。 */
    @Override
    @SuppressWarnings("deprecation")
    public java.util.List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder builder) {
        var drops=super.getDrops(state,builder);
        var entity=builder.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY);
        if(entity instanceof ParkingServerEntity server) for(var stack:drops) {
            var tag=top.nanhaiblog.slcatcityfacilities.item.LinkerSelection.read(stack);
            tag.putString("parkingArchive",server.archive); top.nanhaiblog.slcatcityfacilities.item.LinkerSelection.write(stack,tag);
        }
        return drops;
    }
    //? if <1.21.11 {
    /*// 旧版原生移除先释放档案，区块卸载不走这个入口。
    @SuppressWarnings("deprecation")
    @Override public void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moved) {
        if(!state.is(next.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof ParkingServerEntity server && !server.archive.isEmpty())server.detach();
        super.onRemove(state,level,pos,next,moved);
    }
    *///?}

}
