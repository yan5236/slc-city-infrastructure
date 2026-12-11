package top.nanhaiblog.slcatcityfacilities.control;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;

/** 保持眼睛到方块盒的原生距离规则，旧版本补齐缺失的交互范围接口。 */
public final class InteractionRange {
    /** 纯距离适配，不缓存玩家能力。 */
    private InteractionRange() {}
    /** 现代版本尊重实际属性；旧版本复现基线生存 4.5、创造 5 格及严格边界。 */
    public static boolean within(Player player, BlockPos pos, double extra) {
        if(top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks.contains(player.level(),pos)&&player.level().getBlockEntity(pos) instanceof top.nanhaiblog.slcatcityfacilities.roadsign.SignEntity sign){
            var bounds=sign.bounds(sign.yaw,sign.pitch);var eye=player.getEyePosition();double dx=eye.x-net.minecraft.util.Mth.clamp(eye.x,bounds.minX,bounds.maxX),dy=eye.y-net.minecraft.util.Mth.clamp(eye.y,bounds.minY,bounds.maxY),dz=eye.z-net.minecraft.util.Mth.clamp(eye.z,bounds.minZ,bounds.maxZ),range=reach(player)+extra;
            return dx*dx+dy*dy+dz*dz<range*range;
        }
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
    /** 返回玩家当前真实方块交互范围；旧版本沿用原生创造五格、生存四点五格，不扩大跨格部件的触及距离。 */
    public static double reach(Player player){
        //? if >=1.21.1 {
        return player.blockInteractionRange();
        //?} else {
        /*return player.isCreative()?5:4.5;
        *///?}
    }
}
