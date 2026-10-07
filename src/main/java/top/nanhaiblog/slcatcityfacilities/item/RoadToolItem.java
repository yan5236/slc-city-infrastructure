package top.nanhaiblog.slcatcityfacilities.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** 可重复使用的标记点、连接器与拆除器；不放置原生方块、不消耗物品或耐久。 */
public final class RoadToolItem extends Item {
    public final String tool;
    /** 工具身份来自注册代码，服务器不接受客户端自报线型替代持有校验。 */
    public RoadToolItem(Properties properties, String tool) { super(properties.stacksTo(1)); this.tool = tool; }
    /** 路面点击交给服务端核验；副手只用于显现，不产生重复点选。 */
    @Override public InteractionResult useOn(UseOnContext context) {
        if (context.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (context.getPlayer() instanceof ServerPlayer player)
            top.nanhaiblog.slcatcityfacilities.network.RoadNetworking.use(player, context, tool);
        return InteractionResult.SUCCESS;
    }
}
