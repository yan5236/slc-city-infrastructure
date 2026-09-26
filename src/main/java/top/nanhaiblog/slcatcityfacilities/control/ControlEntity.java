package top.nanhaiblog.slcatcityfacilities.control;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** 共用小体积方块实体的存档同步，不持有业务状态。 */
public abstract class ControlEntity extends BlockEntity {
    /** 绑定实际注册类型及位置，实体生命周期交给游戏管理。 */
    protected ControlEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }
    /** 标记存档并通知观察此区块的客户端，避免全服广播。 */
    public void changed() {
        setChanged();
        LoadedControlReferences.track(this);
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }
    //? if neoforge {
    /** 登记实际加载实例，仅用于准确的删除确认提示。 */
    @Override
    public void onLoad() { super.onLoad(); LoadedControlReferences.track(this); }
    //?}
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
