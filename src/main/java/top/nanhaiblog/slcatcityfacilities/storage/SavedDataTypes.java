package top.nanhaiblog.slcatcityfacilities.storage;

import java.util.function.Supplier;
import com.mojang.serialization.Codec;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
//? if >=1.21.11 {
import net.minecraft.world.level.saveddata.SavedDataType;
//?}

/** 同一世界数据名称与 Codec 的版本适配，不保存跨世界的实际实例。 */
public final class SavedDataTypes<T extends SavedData> {
    private final String name;
    private final Supplier<T> factory;
    private final Codec<T> codec;
    /** 固定序列化契约，实例本身不持有世界或玩家。 */
    private SavedDataTypes(String name, Supplier<T> factory, Codec<T> codec) {
        this.name = name; this.factory = factory; this.codec = codec;
    }
    /** 建立稳定数据键，由调用方决定是否持久化。 */
    public static <T extends SavedData> SavedDataTypes<T> create(String name, Supplier<T> factory, Codec<T> codec) {
        return new SavedDataTypes<>(name, factory, codec);
    }
    /** 使用原生维度和命名空间规则定位文件，供调用方拒绝覆盖损坏数据。 */
    public java.nio.file.Path filePath(net.minecraft.server.level.ServerLevel level) {
        var root = level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
        var folder = net.minecraft.world.level.dimension.DimensionType.getStorageFolder(level.dimension(), root).resolve("data");
        //? if >=26.1 {
        /*return net.minecraft.resources.Identifier.withDefaultNamespace(name).withSuffix(".dat").resolveAgainst(folder);
        *///?} else {
        return folder.resolve(name + ".dat");
        //?}
    }
    /** 只读取已有数据；解析失败仍由游戏返回空并交给目录损坏保护判断。 */
    public T get(DimensionDataStorage storage) {
        //? if >=1.21.11 {
        return storage.get(type());
        //?} else if >=1.20.4 {
        /*return storage.get(legacyFactory(), name);
        *///?} else {
        /*return storage.get(this::decode, name);
        *///?}
    }
    /** 在指定世界存储内读取或创建，保证服务器实例隔离。 */
    public T computeIfAbsent(DimensionDataStorage storage) {
        //? if >=1.21.11 {
        return storage.computeIfAbsent(type());
        //?} else if >=1.20.4 {
        /*return storage.computeIfAbsent(legacyFactory(), name);
        *///?} else {
        /*return storage.computeIfAbsent(this::decode, this::createDirty, name);
        *///?}
    }
    //? if >=1.21.11 {
    /** 现代版本保留原生类型键，新版只将名称包装为标识符。 */
    private SavedDataType<T> type() {
        //? if >=26.1 {
        /*return new SavedDataType<>(net.minecraft.resources.Identifier.withDefaultNamespace(name), factory, codec, null);
        *///?} else {
        return new SavedDataType<>(name, factory, codec, null);
        //?}
    }
    //?} else {
    /*// 旧版存储不会自动标记新建对象；补齐现代原生语义，确保未修改的预设身份也写入磁盘。
    private T createDirty() {
        T value = factory.get(); value.setDirty(); return value;
    }
    // 用原 Codec 解析旧 NBT 数据，不静默接受部分损坏结果。
    private T decode(net.minecraft.nbt.CompoundTag tag) {
        return codec.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).result()
                .orElseThrow(() -> new IllegalStateException("Unable to decode saved data: " + name));
    }
    //? if >=1.20.4 {
    // 工厂只转换读取参数，业务数据不依赖注册表对象。
    private SavedData.Factory<T> legacyFactory() {
        //? if >=1.21.1 {
        return new SavedData.Factory<>(this::createDirty, (tag, registries) -> decode(tag), null);
        //?} else {
        /^return new SavedData.Factory<>(this::createDirty, this::decode, null);
        ^///?}
    }
    //?}
    *///?}
}
