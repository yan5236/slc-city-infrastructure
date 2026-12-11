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

/** 配置扳手打开设施配置；选区会话期间优先处理地面两角、预览确认及取消。 */
public final class ConfigurationWrenchItem extends Item {
    /** 沿用普通物品属性与原素材外观。 */
    public ConfigurationWrenchItem(Properties properties) { super(properties); }
    /** 由服务端先处理选区，再按设备类型打开 GUI；普通状态点击其他方块不执行动作。 */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        var selection=ParkingSelection.use(context);if(selection!=InteractionResult.PASS)return selection;
        var pos = ControlAccess.base(context.getLevel(), context.getClickedPos());
        var entity = context.getLevel().getBlockEntity(pos);
        if (!(entity instanceof top.nanhaiblog.slcatcityfacilities.roadsign.SignEntity) && !(entity instanceof SignalEntity) && !(entity instanceof ControllerEntity) && !(entity instanceof top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity) && !(entity instanceof top.nanhaiblog.slcatcityfacilities.parking.ParkingServerEntity)) return InteractionResult.PASS;
        if (context.getPlayer() instanceof ServerPlayer player) {
            if (entity instanceof SignalEntity) SignalNetworking.open(player, pos);
            else top.nanhaiblog.slcatcityfacilities.network.ConfigNetworking.open(player,pos);
        }
        return InteractionResult.SUCCESS;
    }
}
