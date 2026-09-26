//? if <1.21.11 {
/*package top.nanhaiblog.slcatcityfacilities.storage;

import com.mojang.serialization.Codec;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;

// 旧版本 NBT 边界：字段名、默认值及 Codec 来自共享实体逻辑。
public final class TagValues {
    private final CompoundTag tag;
    // 仅包装调用方的当前存档标签，不持有实体或世界。
    public TagValues(CompoundTag tag) { this.tag = tag; }
    // 字符串字段类型不符或缺失时保持原默认值。
    public String getStringOr(String key, String fallback) { return tag.contains(key, Tag.TAG_STRING) ? tag.getString(key) : fallback; }
    // 数字类型沿用原生布尔读取，缺失时采用业务默认值。
    public boolean getBooleanOr(String key, boolean fallback) { return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getBoolean(key) : fallback; }
    // 整数读取沿用原生数字转换，不自行改变夹紧规则。
    public int getIntOr(String key, int fallback) { return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getInt(key) : fallback; }
    // 长整数保持完整游戏刻及修订号精度。
    public long getLongOr(String key, long fallback) { return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getLong(key) : fallback; }
    // 结构字段解码失败返回空，由共享控制柜的损坏降级逻辑处理。
    public <T> Optional<T> read(String key, Codec<T> codec) { return tag.contains(key) ? codec.parse(NbtOps.INSTANCE, tag.get(key)).result() : Optional.empty(); }
    // 使用相同 Codec 写结构，编码失败显式中止，避免保存半份方案。
    public <T> void store(String key, Codec<T> codec, T value) { tag.put(key, codec.encodeStart(NbtOps.INSTANCE, value).result().orElseThrow(() -> new IllegalStateException("Unable to encode field: " + key))); }
    // 写入字符串身份及关联键。
    public void putString(String key, String value) { tag.putString(key, value); }
    // 写入开关状态。
    public void putBoolean(String key, boolean value) { tag.putBoolean(key, value); }
    // 写入协议版本及显示数值。
    public void putInt(String key, int value) { tag.putInt(key, value); }
    // 写入游戏刻、位置编码及修订号。
    public void putLong(String key, long value) { tag.putLong(key, value); }
}
*///?}
