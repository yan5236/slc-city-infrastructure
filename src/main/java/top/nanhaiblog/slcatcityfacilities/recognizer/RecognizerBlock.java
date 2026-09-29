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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
//? if >=1.21.11 {
import org.jspecify.annotations.Nullable;
//?}

/** 双格识别器复用原生空间检查和联动拆除，外观状态仅保存在下半部。 */
//? if >=1.21.11 {
@org.jspecify.annotations.NullMarked
//?}
public final class RecognizerBlock extends DoublePlantBlock implements net.minecraft.world.level.block.EntityBlock {
    //? if >=1.20.4 {
    public static final MapCodec<RecognizerBlock> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec(instance -> instance.group(
            propertiesCodec(), com.mojang.serialization.Codec.BOOL.optionalFieldOf("card_reader",false).forGetter(block -> block.cardReader)
    ).apply(instance,RecognizerBlock::new));
    //?}
    public final boolean cardReader;
    private static final Map<Direction, VoxelShape> LOWER = Shapes.rotateHorizontal(Block.box(3, 0, 3, 13, 16, 13));
    private static final Map<Direction, VoxelShape> UPPER = Shapes.rotateHorizontal(Block.box(3, 0, 3, 13, 16, 13));
    private static final VoxelShape CARD_SHAPE = Block.box(2, 0, 2, 14, 16, 14);

    /** 初始化朝北的下半设备；上下半部共享同一个注册方块和物品。 */
    public RecognizerBlock(Properties properties) {
        this(properties,false);
    }

    /** 注册时固定读取方式；构造完成即可查询碰撞，不依赖尚未初始化完成的全局注册表。 */
    public RecognizerBlock(Properties properties, boolean cardReader) {
        super(properties);
        this.cardReader=cardReader;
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
    //? if >=1.21.11 {
    @Nullable
    //?}
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(FacilityBlock.FACING, context.getHorizontalDirection().getOpposite());
    }

    /** 放置上半设备时复制下半朝向；原生 placer 可为空，不影响方块状态。 */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
            //? if >=1.21.11 {
            @Nullable
            //?}
            LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    /** 下半设备需要坚实地面，上半设备沿用原生的下半完整性检查。 */
    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? super.canSurvive(state, level, pos)
                : level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    /** 上下半部均可选中；读卡器包围盒覆盖三款外观在五度旋转下的最大横向范围。 */
    //? if <=1.20.4 {
    /*// 旧版以弃用标记限制直接调用，但仍要求子类覆写此原生入口。
    @SuppressWarnings("deprecation")
    *///?}
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if(cardReader)return CARD_SHAPE;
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
    /** 仅下半部创建识别器实体；上半部返回空并将交互定位到下半部。 */
    //? if >=1.21.11 {
    @Nullable
    //?}
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new RecognizerEntity(pos, state) : null;
    }
    /** 普通交互不修改运行状态，配置与外观操作交给对应工具入口。 */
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
        return net.minecraft.world.InteractionResult.PASS;
    }
    /** 服务端每秒扫描未接入主机的区域并显示离线车牌；客户端返回空 ticker，不记账。 */
    @SuppressWarnings("SequencedCollectionMethodCanBeUsed") // 旧版目标仍使用 Java 17，没有 List.getFirst。
    @Override
    public <T extends BlockEntity>
            //? if >=1.21.11 {
            @Nullable
            //?}
            BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type) {
        return level.isClientSide()?null:(world,pos,current,entity)->{
            if(world.getGameTime()%20!=0 || !(entity instanceof RecognizerEntity reader))return;
            var p=reader.parking;
            if(p.gate!=null && top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks.contains(world,p.gate)
                    && world.getBlockEntity(p.gate) instanceof top.nanhaiblog.slcatcityfacilities.barrier.BarrierEntity gate && gate.identity.equals(p.gateId))return;
            String plate="";
            if(!reader.cardReader() && p.recognition!=null && p.recognition.loaded((net.minecraft.server.level.ServerLevel)world)) {
                var cars=world.getEntities((net.minecraft.world.entity.Entity)null,p.recognition.bounds(),e->e.isAlive()&&!e.isSpectator()&&!top.nanhaiblog.slcatcityfacilities.parking.VehiclePlates.read(e).isEmpty());
                if(!cars.isEmpty())plate=top.nanhaiblog.slcatcityfacilities.parking.VehiclePlates.read(cars.get(0));
            }
            reader.display(plate.isEmpty()?0:2,plate,"offline",null);
        };
    }
}
