package top.nanhaiblog.slcatcityfacilities.control;

import top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks;
import java.util.*;
import com.mojang.serialization.Codec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import top.nanhaiblog.slcatcityfacilities.storage.SavedDataTypes;

/** 仅用于删除提示的已加载实体弱引用集合；不参与灯态控制或持久引用计数。 */
public final class LoadedControlReferences extends SavedData {
    private static final SavedDataTypes<LoadedControlReferences> TYPE = top.nanhaiblog.slcatcityfacilities.storage.SavedDataTypes.create("slcatcityfacilities_loaded_references",
            LoadedControlReferences::new, Codec.INT.xmap(ignored -> new LoadedControlReferences(), ignored -> 0));
    private final Set<ControlEntity> entities = Collections.newSetFromMap(new WeakHashMap<>());
    /** 临时索引没有跨存档静态实体引用。 */
    private LoadedControlReferences() {}
    /** 主世界持有本服务器的临时索引，不写磁盘。 */
    private static LoadedControlReferences get(ServerLevel level) { return TYPE.computeIfAbsent(level.getServer().overworld().getDataStorage()); }
    /** 由实体加载及变更入口登记，卸载后弱引用允许自然释放。 */
    public static void track(ControlEntity entity) {
        if (entity.getLevel() instanceof ServerLevel level) get(level).entities.add(entity);
    }
    /** 只检查仍然加载且身份匹配的实体；无法证明无引用时由历史标志保守提示。 */
    public static boolean contains(ServerLevel level, UUID group) {
        for (ControlEntity entity : get(level).entities) {
            if (entity.isRemoved() || !(entity.getLevel() instanceof ServerLevel owner)
                    || !LoadedChunks.contains(owner, entity.getBlockPos()) || owner.getBlockEntity(entity.getBlockPos()) != entity) continue;
            if (entity instanceof SignalEntity s && Objects.equals(s.groupId(), group)) return true;
            if (entity instanceof ControllerEntity c && c.plan().groups().contains(group)) return true;
        }
        return false;
    }
    /** 重启后只根据实际加载设备重新登记，临时数据不进入存档。 */
    @Override public boolean isDirty() { return false; }
    //? if <1.21.11 {
    /*// 旧版要求显式返回存档标签，沿用同一 Codec 的字段布局。
    @Override
    //? if >=1.21.1 {
    public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
    //?} else {
    /^public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag) {
    ^///?}
        return tag;
    }
    *///?}
}
