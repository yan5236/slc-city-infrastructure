package top.nanhaiblog.slcatcityfacilities.control;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;

/** 保持眼睛到方块盒的原生距离规则，旧版本补齐缺失的交互范围接口。 */
public final class InteractionRange {
    /** 纯距离适配，不缓存玩家能力。 */
    private InteractionRange() {}
    /** 现代版本尊重实际属性；旧版本复现基线生存 4.5、创造 5 格及严格边界。 */
    public static boolean within(Player player, BlockPos pos, double extra) {
        //? if >=1.21.1 {
        return player.isWithinBlockInteractionRange(pos, extra);
        //?} else {
        /*var eye = player.getEyePosition();
        double dx = eye.x - net.minecraft.util.Mth.clamp(eye.x, pos.getX(), pos.getX() + 1.0);
        double dy = eye.y - net.minecraft.util.Mth.clamp(eye.y, pos.getY(), pos.getY() + 1.0);
        double dz = eye.z - net.minecraft.util.Mth.clamp(eye.z, pos.getZ(), pos.getZ() + 1.0);
        double range = (player.isCreative() ? 5.0 : 4.5) + extra;
        return dx * dx + dy * dy + dz * dz < range * range;
        *///?}
    }
}
