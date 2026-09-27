package top.nanhaiblog.slcatcityfacilities.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import top.nanhaiblog.slcatcityfacilities.control.ControlAccess;
import top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity;

/** 小角度旋转工具；与普通右键切换显示状态分离。 */
public final class AngleRotatorItem extends Item {
    /** 使用已有工具贴图，无耐久消耗。 */
    public AngleRotatorItem(Properties properties) { super(properties); }
    /** 上下半部均归一到主实体；服务端校验权限后顺时针转五度，潜行时反转。 */
    @Override public InteractionResult useOn(UseOnContext context) {
        var pos = ControlAccess.base(context.getLevel(), context.getClickedPos());
        if (!(context.getLevel().getBlockEntity(pos) instanceof RecognizerEntity device)) return InteractionResult.PASS;
        if (context.getPlayer() instanceof ServerPlayer player && ControlAccess.allowed(player, pos, true))
            device.rotate(player.isShiftKeyDown() ? -1 : 1);
        return InteractionResult.SUCCESS;
    }
}
