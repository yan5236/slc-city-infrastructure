package top.nanhaiblog.slcatcityfacilities.parking;

import com.google.gson.*;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import top.nanhaiblog.slcatcityfacilities.storage.SavedDataTypes;

/** 主世界停车档案；物品只保存档案标识，日志不进入物品或方块同步包。 */
public final class ParkingStorage extends SavedData {
    private static final Codec<ParkingLot> LOT = Codec.PASSTHROUGH.xmap(
            value -> ParkingLot.decode(value.convert(com.mojang.serialization.JsonOps.INSTANCE).getValue().getAsJsonObject()),
            lot -> new com.mojang.serialization.Dynamic<>(com.mojang.serialization.JsonOps.INSTANCE,lot.encode()));
    public static final Codec<ParkingStorage> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codec.STRING,LOT).fieldOf("archives").forGetter(s -> s.lots)).apply(i, ParkingStorage::decode));
    private static final SavedDataTypes<ParkingStorage> TYPE = SavedDataTypes.create("slcatcityfacilities_parking", ParkingStorage::new, CODEC);
    private final Map<String, ParkingLot> lots = new LinkedHashMap<>();
    private long savedRevision = -1;
    /** 建立空档案库，不创建任何默认停车场。 */
    private ParkingStorage() {}
    /** 返回本服务器档案库；已存在但损坏时拒绝新建以避免丢失停车记录。 */
    public static ParkingStorage get(ServerLevel level) {
        var world = level.getServer().overworld(); var storage = world.getDataStorage();
        var found = TYPE.get(storage); if (found != null) return found;
        if (Files.exists(TYPE.filePath(world))) throw new IllegalStateException("Parking archives are damaged");
        return TYPE.computeIfAbsent(storage);
    }
    /** 只查询已存在档案，伪造或过期物品标识不能隐式创建旧身份。 */
    public ParkingLot find(String id) { return lots.get(id); }
    /** 创建独立停车场档案，并立即标记磁盘保存。 */
    public String create() { String id = UUID.randomUUID().toString(); lots.put(id, new ParkingLot()); setDirty(); return id; }
    /** 汇总业务修订和档案数量，使任一记账入口都会触发保存。 */
    private long revision() { return lots.size() + lots.values().stream().mapToLong(l -> l.revision).sum(); }
    /** 检测档案规则产生的新修订，保持无遗漏的脏标记。 */
    @Override public boolean isDirty() { return super.isDirty() || savedRevision != revision(); }
    /** 只有成功保存时更新修订基线。 */
    @Override public void setDirty(boolean dirty) { super.setDirty(dirty); if (!dirty) savedRevision = revision(); }
    /** 解码结构化档案字典，日志逐条保存，避免触及 NBT 单字符串长度上限。 */
    private static ParkingStorage decode(Map<String,ParkingLot> data) {
        ParkingStorage storage = new ParkingStorage();
        data.forEach((id,lot) -> storage.lots.put(UUID.fromString(id).toString(),lot));
        return storage;
    }
    //? if <1.21.11 {
    /*// 旧版仍使用同一 Codec 写入复合标签，避免双份业务序列化。
    @Override
    //? if >=1.21.1 {
    public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
    //?} else {
    /^public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag) {
    ^///?}
        return tag.merge((net.minecraft.nbt.CompoundTag) CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, this).result().orElseThrow());
    }
    *///?}
}
