package top.nanhaiblog.slcatcityfacilities.item;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
//? if >=1.21.1 {
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
//?}

/** 每个连接仪自己的端点存储，旧 NBT 使用独立子标签以保留原生物品属性。 */
public final class LinkerSelection {
    /** 仅转换存储形式，不持有玩家选点。 */
    private LinkerSelection() {}
    /** 返回独立副本，读取阶段不意外改写物品。 */
    public static CompoundTag read(ItemStack stack) {
        //? if >=1.21.1 {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        //?} else {
        /*var tag = stack.getTagElement("slcatcityfacilities_link");
        return tag == null ? new CompoundTag() : tag.copy();
        *///?}
    }
    /** 清除当前选择，保留物品名称、附魔等其他元数据。 */
    public static void clear(ItemStack stack) {
        //? if >=1.21.1 {
        stack.remove(DataComponents.CUSTOM_DATA);
        //?} else {
        /*stack.removeTagKey("slcatcityfacilities_link");
        *///?}
    }
    /** 只保存原有端点字段，两个存储后端使用同一份内容。 */
    public static void write(ItemStack stack, CompoundTag selection) {
        //? if >=1.21.1 {
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(selection));
        //?} else {
        /*stack.getOrCreateTag().put("slcatcityfacilities_link", selection.copy());
        *///?}
    }
}
