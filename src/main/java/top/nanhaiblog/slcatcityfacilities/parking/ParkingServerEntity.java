package top.nanhaiblog.slcatcityfacilities.parking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficEntities;
//? if >=1.21.11 {
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
//?}
/** 停车服务器方块仅保存档案引用和设备身份，不向客户端同步日志。 */
public final class ParkingServerEntity extends BlockEntity {
    public String identity=java.util.UUID.randomUUID().toString();
    public String archive="";
    /** 创建尚未认领档案的服务器，首次服务端访问时分配独立档案。 */
    public ParkingServerEntity(BlockPos pos, BlockState state) { super(TrafficEntities.PARKING_SERVER.get(),pos,state); }
    /** 组合当前设备身份与位置，防止复制掉落物接管仍存在的服务器。 */
    public String owner() { return level.dimension().identifier()+"|"+worldPosition.asLong()+"|"+identity; }
    /** 获取本机认领的档案；新服务器建立新档案，异常引用不自动重建。 */
    public ParkingLot lot() {
        var storage=ParkingStorage.get((ServerLevel)level);
        if(archive.isEmpty()) { archive=storage.create(); var lot=storage.find(archive); lot.owner=owner(); lot.revision++; changed(); }
        var result=storage.find(archive);
        if(result==null || !result.owner.equals(owner())) throw new IllegalArgumentException("error.slcatcityfacilities.archive_conflict");
        storage.clocks(result,(ServerLevel)level); return result;
    }
    /** 放置带档案物品时只认领已卸任档案；冲突时保持新设备为空，不共享数据。 */
    public boolean restore(String id) {
        var storage=ParkingStorage.get((ServerLevel)level); var lot=storage.find(id);
        if(lot==null) return false;
        if(!lot.owner.isEmpty()) {
            String[] fields=lot.owner.split("\\|",3);
            if(fields.length!=3) return false;
            var dimension=net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                    top.nanhaiblog.slcatcityfacilities.compat.Ids.of(fields[0].split(":",2)[0],fields[0].split(":",2)[1]));
            var oldLevel=((ServerLevel)level).getServer().getLevel(dimension); var oldPos=BlockPos.of(Long.parseLong(fields[1]));
            if(oldLevel==null || !top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks.contains(oldLevel,oldPos)) return false;
            if(oldLevel.getBlockEntity(oldPos) instanceof ParkingServerEntity old && old.identity.equals(fields[2])) return false;
        }
        archive=id; lot.owner=owner(); lot.revision++; changed(); return true;
    }
    /** 正式拆除前解除认领；区块卸载不调用此方法。 */
    public String detach() {
        var lot=ParkingStorage.get((ServerLevel)level).find(archive);
        if(lot!=null && lot.owner.equals(owner())) {lot.owner="";lot.revision++;} return archive;
    }
    //? if >=1.21.11 {
    /** 原生实际移除入口释放档案认领，区块卸载不会调用，远处重放原物品仍能恢复。 */
    @Override public void preRemoveSideEffects(BlockPos pos,BlockState state) {
        if(level instanceof ServerLevel && !archive.isEmpty())detach();
        super.preRemoveSideEffects(pos,state);
    }
    //?}
    /** 同步小身份包并标记方块存档，档案由独立存储保存。 */
    public void changed() { setChanged(); if(level!=null && !level.isClientSide()) level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2); }
    /** 读取设备身份与档案引用，旧空设备保持未认领状态。 */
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
        archive = input.getStringOr("archive", "");
    }
    /** 保存小型设备身份与档案引用，完整日志只写独立档案库。 */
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
        output.putString("archive", archive);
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
