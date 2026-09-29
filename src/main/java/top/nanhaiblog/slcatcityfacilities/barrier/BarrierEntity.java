package top.nanhaiblog.slcatcityfacilities.barrier;

import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficEntities;
//? if >=1.21.11 {
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
//?}

/** 主机保存拼装杆链；运动占位格只保存带身份的主机引用和需要归还的杆件，不安装 ticker。 */
//? if >=1.21.11 {
@org.jspecify.annotations.NullMarked
//?}
public final class BarrierEntity extends BlockEntity {
    public final GateTraffic traffic = new GateTraffic();
    public String identity = UUID.randomUUID().toString();
    //? if >=1.21.11 {
    @org.jspecify.annotations.Nullable
    //?}
    public BlockPos owner;
    public String ownerId = "";
    public int anchor;
    public boolean hinge;
    private boolean reversed;
    private int length;
    private int joint;
    //? if >=1.21.11 {
    @org.jspecify.annotations.Nullable
    //?}
    private BarrierAssembly assembly;
    private int cachedStep = -1;
    //? if >=1.21.11 {
    @org.jspecify.annotations.Nullable
    //?}
    private BarrierAssembly cachedAssembly;
    //? if >=1.21.11 {
    @org.jspecify.annotations.Nullable
    //?}
    private Direction cachedFacing;
    //? if >=1.21.11 {
    @org.jspecify.annotations.Nullable
    //?}
    private Map<BlockPos, VoxelShape> shapes;
    private int previous;
    private int observed;
    private long changedAt = Long.MIN_VALUE;

    /** 注册类型同时包含主机和运动格；主机初次加载直接采用存档姿态。 */
    public BarrierEntity(BlockPos pos, BlockState state) {
        super(TrafficEntities.BARRIER.get(), pos, state);
        previous = observed = state.hasProperty(BarrierBlock.STEP) ? state.getValue(BarrierBlock.STEP) : 0;
    }
    /** 返回杆链的有效方向；活动时使用已保存侧别，静止时读取左右第一节，旧存档默认右侧，不改变机箱正面。 */
    public Direction armFacing() {
        Direction facing = getBlockState().getValue(FacilityBlock.FACING);
        if (!(getBlockState().getBlock() instanceof BarrierBlock)) return facing;
        if (length > 0) return reversed ? facing.getOpposite() : facing;
        if (level != null && connectedRod(facing.getOpposite())) return facing.getOpposite();
        return facing;
    }
    /** 主机的左右反向只镜像伸杆；独立杆或占位格读取状态中的镜像标记，不反转机箱前后。 */
    public boolean mirrored() {
        return getBlockState().getBlock() instanceof BarrierBlock
                ? armFacing() != getBlockState().getValue(FacilityBlock.FACING)
                : getBlockState().hasProperty(BarrierRodBlock.MIRRORED) && getBlockState().getValue(BarrierRodBlock.MIRRORED);
    }
    /** 只检查已加载的第一格普通杆及其朝向；关节不能直接连接主机，不触发区块加载。 */
    public boolean connectedRod(Direction facing) {
        if (level == null) return false;
        var pos = worldPosition.above().relative(facing.getClockWise());
        if (!top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks.contains(level,pos)) return false;
        var state = level.getBlockState(pos);
        return state.getBlock() instanceof BarrierRodBlock rod && !rod.hinge && state.getValue(FacilityBlock.FACING) == facing;
    }
    /** 返回当前捕获的连续杆链，空主机返回零长度模型；只在长度改变后重新生成。 */
    public BarrierAssembly assembly() {
        if (assembly == null) {
            assembly = new BarrierAssembly(length, joint);
            if (reversed) assembly = assembly.mirrored();
        }
        return assembly;
    }
    /** 降下且第一节确实连接时补绘轴心短连接段，空主机或断开第一节时不凭空显示杆。 */
    public BarrierAssembly displayAssembly() {
        if (getBlockState().getBlock() instanceof BarrierRodBlock rod && rod.hinge) return mirrored() ? BarrierAssembly.HINGE.mirrored() : BarrierAssembly.HINGE;
        if (length > 0 || level == null || !(getBlockState().getBlock() instanceof BarrierBlock)) return assembly();
        var facing = armFacing();
        var first = worldPosition.above().relative(facing.getClockWise());
        if (!top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks.contains(level, first)) return assembly();
        var state = level.getBlockState(first);
        return state.getBlock() instanceof BarrierRodBlock rod && !rod.hinge && state.getValue(FacilityBlock.FACING) == facing
                ? connector(state.getValue(BarrierRodBlock.BRACED),mirrored()) : assembly();
    }
    /** 为静态首节选择缓存的短连接几何，镜像只改变深度以抵消反向朝向造成的前后翻转。 */
    private static BarrierAssembly connector(boolean braced, boolean mirrored) {
        var result = braced ? BarrierAssembly.FOLD_CONNECTOR : BarrierAssembly.CONNECTOR;
        return mirrored ? result.mirrored() : result;
    }
    /** 捕获当前安装侧并原子更新已校验的杆链、同步存档；归还方块后清零长度，侧别重新由静态首节决定。 */
    public void configure(int length, int joint) {
        reversed = armFacing() != getBlockState().getValue(FacilityBlock.FACING);
        this.assembly = null;
        this.length = length;
        this.joint = joint;
        cachedStep = -1;
        changed();
        if (level != null && !level.isClientSide()) BarrierPartBlock.refreshConnection(level,worldPosition.above());
    }
    /** 将运动格绑定到确切主机身份；anchor>0 表示需归还的杆件，-1 为机箱上半部。 */
    public void bind(BarrierEntity root, int anchor, boolean hinge) {
        owner = root.getBlockPos(); ownerId = root.identity;
        this.anchor = anchor; this.hinge = hinge;
        changed();
        if (anchor == -1 && level != null && !level.isClientSide()) BarrierPartBlock.refreshConnection(level,worldPosition);
    }
    /** 查询本姿态的分格碰撞缓存，静止或同刻重复查询不重新生成几何。 */
    public Map<BlockPos, VoxelShape> shapes() {
        int step = getBlockState().getValue(BarrierBlock.STEP);
        Direction facing = armFacing();
        var current = displayAssembly();
        if (cachedStep != step || cachedFacing != facing || cachedAssembly != current || shapes == null) {
            shapes = current.shapes(step, facing);
            cachedAssembly = current;
            cachedStep = step; cachedFacing = facing;
        }
        return shapes;
    }
    /** 标记区块存档并向正在观察本区块的客户端发送小体积状态。 */
    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }
    /** 相邻两档插值；丢帧跨越多档时直接追上同步姿态，避免过期动画与碰撞脱节。 */
    public double progress(float partialTick) {
        if (!(getBlockState().getBlock() instanceof BarrierBlock) || length == 0) return 0;
        int current = getBlockState().getValue(BarrierBlock.STEP);
        if (level == null) return current;
        if (current != observed) {
            previous = Math.abs(current - observed) == 1 ? observed : current;
            observed = current;
            changedAt = level.getGameTime();
        }
        if (changedAt == Long.MIN_VALUE) return current;
        double blend = Math.max(0, Math.min(1, level.getGameTime() - changedAt + partialTick));
        return previous + (current - previous) * blend;
    }
    /** 读取杆链、安装侧及占位归属；旧存档缺侧别时沿用右侧，缺杆链时作为空主机，不赠送杆件。 */
    //? if >=1.21.11 {
    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
    //?} else if >=1.21.1 {
    /*@Override
    protected void loadAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        var input = new top.nanhaiblog.slcatcityfacilities.storage.TagValues(tag);
    *///?} else {
    /*@Override
    public void load(net.minecraft.nbt.CompoundTag tag) {
        super.load(tag);
        var input = new top.nanhaiblog.slcatcityfacilities.storage.TagValues(tag);
    *///?}
        identity = input.getStringOr("identity", identity);
        traffic.load(input.getStringOr("traffic", ""));
        owner = input.getBooleanOr("linked", false) ? BlockPos.of(input.getLongOr("owner", 0)) : null;
        ownerId = input.getStringOr("ownerId", "");
        anchor = input.getIntOr("anchor", 0);
        hinge = input.getBooleanOr("hinge", false);
        reversed = input.getBooleanOr("reversed", false);
        length = Math.max(0, input.getIntOr("length", 0));
        joint = Math.max(0, Math.min(length, input.getIntOr("joint", 0)));
        assembly = null; shapes = null; cachedStep = -1;
    }
    /** 将杆数、关节位置、安装侧及带身份的归属写入原生存档与区块同步消息。 */
    //? if >=1.21.11 {
    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
    //?} else if >=1.21.1 {
    /*@Override
    protected void saveAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        var output = new top.nanhaiblog.slcatcityfacilities.storage.TagValues(tag);
    *///?} else {
    /*@Override
    protected void saveAdditional(net.minecraft.nbt.CompoundTag tag) {
        super.saveAdditional(tag);
        var output = new top.nanhaiblog.slcatcityfacilities.storage.TagValues(tag);
    *///?}
        output.putString("identity", identity);
        output.putString("traffic", traffic.encode());
        output.putBoolean("linked", owner != null);
        if (owner != null) output.putLong("owner", owner.asLong());
        output.putString("ownerId", ownerId);
        output.putInt("anchor", anchor);
        output.putBoolean("hinge", hinge);
        output.putBoolean("reversed", reversed);
        output.putInt("length", length);
        output.putInt("joint", joint);
    }
    /** 初次加载区块时同步设备所需配置；长方案柜体另行覆盖为小快照。 */
    @Override
    //? if >=1.21.1 {
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }
    //?} else {
    /*public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }
    *///?}
    /** 运行时使用原生方块实体消息同步。 */
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
