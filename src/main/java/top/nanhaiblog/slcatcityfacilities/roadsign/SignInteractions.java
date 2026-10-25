package top.nanhaiblog.slcatcityfacilities.roadsign;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import top.nanhaiblog.slcatcityfacilities.control.ControlAccess;
import top.nanhaiblog.slcatcityfacilities.control.InteractionRange;

/** 跨格部件的服务端命中校验：重算实际视线、触及范围和遮挡，仅适配登记格与显示位置分离的标牌交互。 */
public final class SignInteractions {
    /** 校验不保存跨请求状态，不信任客户端提供的端口、位移或新方块坐标。 */
    private SignInteractions(){}
    /** 仅真实标牌物品或扳手可使用跨格适配；包内位置须与服务端最近射线命中一致，拒绝远距、遮挡和伪造坐标。 */
    public static boolean valid(ServerPlayer player,InteractionHand hand,BlockHitResult supplied){
        var pos=supplied.getBlockPos();var level=player.level();
        if(!ControlAccess.allowed(player,pos,false)||!(level.getBlockEntity(pos) instanceof SignEntity))return false;
        var stack=player.getItemInHand(hand);boolean signItem=stack.getItem() instanceof net.minecraft.world.item.BlockItem item&&item.getBlock() instanceof SignBlock;
        if(!signItem&&!stack.is(top.nanhaiblog.slcatcityfacilities.registry.TrafficItems.CONFIGURATION_WRENCH.get()))return false;
        var point=supplied.getLocation();if(!Double.isFinite(point.x)||!Double.isFinite(point.y)||!Double.isFinite(point.z))return false;
        var hit=player.pick(InteractionRange.reach(player),1,false);
        return hit.getType()==HitResult.Type.BLOCK&&hit instanceof BlockHitResult actual&&actual.getBlockPos().equals(pos)&&actual.getDirection()==supplied.getDirection()&&actual.getLocation().distanceToSqr(point)<.015625;
    }
}
