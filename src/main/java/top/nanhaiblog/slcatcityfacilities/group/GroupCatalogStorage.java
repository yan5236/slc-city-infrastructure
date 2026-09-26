package top.nanhaiblog.slcatcityfacilities.group;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.nio.file.Files;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import top.nanhaiblog.slcatcityfacilities.storage.SavedDataTypes;

/** 主世界持久化适配器；不同服务器实例通过各自数据存储隔离。 */
public final class GroupCatalogStorage extends SavedData {
    private static final Codec<UUID> ID = Codec.STRING.xmap(UUID::fromString, UUID::toString);
    private static final Codec<GroupCatalog.Category> CATEGORY = RecordCodecBuilder.create(i -> i.group(
            ID.fieldOf("id").forGetter(GroupCatalog.Category::id),
            Codec.STRING.fieldOf("name").forGetter(GroupCatalog.Category::name),
            Codec.LONG.fieldOf("revision").forGetter(GroupCatalog.Category::revision)).apply(i, GroupCatalog.Category::new));
    private static final Codec<GroupCatalog.Group> GROUP = RecordCodecBuilder.create(i -> i.group(
            ID.fieldOf("id").forGetter(GroupCatalog.Group::id),
            Codec.STRING.fieldOf("name").forGetter(GroupCatalog.Group::name),
            ID.fieldOf("categoryId").forGetter(GroupCatalog.Group::categoryId),
            Codec.LONG.fieldOf("revision").forGetter(GroupCatalog.Group::revision),
            Codec.BOOL.fieldOf("everReferenced").forGetter(GroupCatalog.Group::everReferenced)).apply(i, GroupCatalog.Group::new));
    private static final Codec<GroupCatalog.Deletion> DELETION = RecordCodecBuilder.create(i -> i.group(
            ID.fieldOf("id").forGetter(GroupCatalog.Deletion::id),
            Codec.LONG.fieldOf("time").forGetter(GroupCatalog.Deletion::time),
            Codec.LONG.fieldOf("sequence").forGetter(GroupCatalog.Deletion::sequence)).apply(i, GroupCatalog.Deletion::new));
    private static final Codec<GroupCatalog.Snapshot> SNAPSHOT = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("schemaVersion").orElse(1).forGetter(ignored -> 1),
            CATEGORY.listOf().fieldOf("categories").forGetter(GroupCatalog.Snapshot::categories),
            GROUP.listOf().fieldOf("groups").forGetter(GroupCatalog.Snapshot::groups),
            ID.listOf().fieldOf("legacyIds").forGetter(GroupCatalog.Snapshot::legacyIds),
            DELETION.listOf().fieldOf("deletions").forGetter(GroupCatalog.Snapshot::deletions),
            Codec.LONG.fieldOf("revision").forGetter(GroupCatalog.Snapshot::revision)).apply(i, (version, categories, groups, legacy, deleted, revision) -> {
                if (version != 1) throw new IllegalArgumentException("Unknown catalog schema");
                return new GroupCatalog.Snapshot(categories, groups, legacy, deleted, revision);
            }));
    public static final Codec<GroupCatalogStorage> CODEC = SNAPSHOT.xmap(
            s -> new GroupCatalogStorage(new GroupCatalog(s)), s -> s.catalog.snapshot());
    private static final SavedDataTypes<GroupCatalogStorage> TYPE = top.nanhaiblog.slcatcityfacilities.storage.SavedDataTypes.create(
            "slcatcityfacilities_groups", () -> new GroupCatalogStorage(new GroupCatalog()), CODEC);
    private GroupCatalog catalog;
    private long savedRevision;

    /** 持有目录而不复制业务规则；首次创建的脏标记由数据存储设置。 */
    private GroupCatalogStorage(GroupCatalog catalog) { this.catalog = catalog; savedRevision = catalog.revision(); }
    /** 所有维度转到主世界；已有文件无法解析时拒绝重建，原文件保持不变。 */
    public static GroupCatalogStorage get(ServerLevel level) {
        var server = level.getServer(); var storage = server.overworld().getDataStorage();
        GroupCatalogStorage existing = TYPE.get(storage);
        if (existing != null) return existing;
        if (Files.exists(TYPE.filePath(server.overworld())))
            throw new IllegalStateException("Group catalog is damaged; refusing to recreate legacy identities");
        return TYPE.computeIfAbsent(storage);
    }
    /** 返回该存档唯一目录；调用方通过目录方法变更数据。 */
    public GroupCatalog catalog() { return catalog; }
    /** 预设保存可先在副本验证，再在主线程一次替换已校验目录。 */
    public void replace(GroupCatalog value) { catalog = value; setDirty(); }
    /** 自动检测规则模块修订，避免某个变更入口遗漏持久化。 */
    @Override
    public boolean isDirty() { return super.isDirty() || savedRevision != catalog.revision(); }
    /** 写入快照后记录已保存修订，后续修改仍能重新标脏。 */
    @Override
    public void setDirty(boolean dirty) { super.setDirty(dirty); if (!dirty) savedRevision = catalog.revision(); }
    //? if <1.21.11 {
    /*// 旧版要求显式返回存档标签，沿用同一 Codec 的字段布局。
    @Override
    //? if >=1.21.1 {
    public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
    //?} else {
    /^public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag) {
    ^///?}
        var encoded = CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, this).result()
                .orElseThrow(() -> new IllegalStateException("Unable to encode group catalog"));
        if (!(encoded instanceof net.minecraft.nbt.CompoundTag compound)) throw new IllegalStateException("Expected group catalog compound");
        return tag.merge(compound);
    }
    *///?}
}
