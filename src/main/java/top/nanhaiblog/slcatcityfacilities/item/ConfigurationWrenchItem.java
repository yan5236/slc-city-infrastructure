package top.nanhaiblog.slcatcityfacilities.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import top.nanhaiblog.slcatcityfacilities.control.ControlAccess;
import top.nanhaiblog.slcatcityfacilities.control.ControllerEntity;
import top.nanhaiblog.slcatcityfacilities.control.SignalEntity;
import top.nanhaiblog.slcatcityfacilities.network.ControllerNetworking;
import top.nanhaiblog.slcatcityfacilities.network.SignalNetworking;

/** 扳手唯一用途是打开配置面板，不旋转、拆除或直接修改设备。 */
public final class ConfigurationWrenchItem extends Item {
    /** 沿用普通物品属性与原素材外观。 */
    public ConfigurationWrenchItem(Properties properties) { super(properties); }
    /** 由服务端按设备类型打开 GUI，点击其他方块不执行动作。 */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        var pos = ControlAccess.base(context.getLevel(), context.getClickedPos());
        var entity = context.getLevel().getBlockEntity(pos);
        if (!(entity instanceof SignalEntity) && !(entity instanceof ControllerEntity)) return InteractionResult.PASS;
        if (context.getPlayer() instanceof ServerPlayer player) {
            if (entity instanceof SignalEntity) SignalNetworking.open(player, pos);
            else ControllerNetworking.open(player, pos);
        }
        return InteractionResult.SUCCESS;
    }
}
