package top.nanhaiblog.slcatcityfacilities.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import top.nanhaiblog.slcatcityfacilities.control.ControlAccess;
import top.nanhaiblog.slcatcityfacilities.parking.CardAccess;
import top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity;

/** 一张物理卡保存停车场档案与独立卡号；是否有效始终以服务器登记册为准。 */
//? if >=1.21.11 {
@org.jspecify.annotations.NullMarked
//?}
public final class ParkingCardItem extends Item {
    /** 每张卡独立绑定且不可堆叠，发卡直接修改背包中的实际物品，不额外发放或掉落。 */
    public ParkingCardItem(Properties properties) { super(properties.stacksTo(1)); }

    /** 从现有跨版本物品数据读取绑定卡号；空字符串代表空白卡。 */
    public static String id(ItemStack stack) { return PlateConfiguratorItem.value(stack, "parkingCard"); }

    /** 提示事件共用入口；仅为绑定的停车卡追加一行说明，空白卡和其他物品保持原提示，旧卡无需重写数据。 */
    public static void appendTooltip(ItemStack stack, java.util.List<Component> tooltip) {
        if (stack.getItem() instanceof ParkingCardItem && !id(stack).isEmpty()) {
            tooltip.add(Component.translatable("parking.slcatcityfacilities.card_bound"));
        }
    }

    /** 上下半部均定位到设备实体；仅服务端执行刷卡，普通方块不吞物品交互。 */
    @Override public InteractionResult useOn(UseOnContext context) {
        var pos = ControlAccess.base(context.getLevel(), context.getClickedPos());
        if (!(context.getLevel().getBlockEntity(pos) instanceof RecognizerEntity reader) || !reader.cardReader()) return InteractionResult.PASS;
        if (context.getPlayer() instanceof ServerPlayer player) CardAccess.swipe(player, context.getHand(), reader);
        return InteractionResult.SUCCESS;
    }
}
