package top.nanhaiblog.slcatcityfacilities.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import top.nanhaiblog.slcatcityfacilities.control.ControlAccess;
import top.nanhaiblog.slcatcityfacilities.model.ModelVariantTarget;
import top.nanhaiblog.slcatcityfacilities.network.ConfigNetworking;

/** 通用模型工具只查询设备提供的模型列表，不包含识别器型号判断。 */
public final class ModelTransformerItem extends Item {
    /** 使用普通工具属性，无耐久消耗。 */
    public ModelTransformerItem(Properties properties) { super(properties); }
    /** 仅为支持多模型契约的设备请求服务端面板，其他道具保持原生交互。 */
    @Override public InteractionResult useOn(UseOnContext context) {
        var pos = ControlAccess.base(context.getLevel(), context.getClickedPos());
        if (!(context.getLevel().getBlockEntity(pos) instanceof ModelVariantTarget)) return InteractionResult.PASS;
        if (context.getPlayer() instanceof ServerPlayer player) ConfigNetworking.openModel(player, pos);
        return InteractionResult.SUCCESS;
    }
}
