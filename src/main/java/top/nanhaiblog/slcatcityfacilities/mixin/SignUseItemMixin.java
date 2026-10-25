package top.nanhaiblog.slcatcityfacilities.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import top.nanhaiblog.slcatcityfacilities.roadsign.SignInteractions;

/** 原生使用物品包继续负责顺序确认、传送状态、权限、物品消耗和事件；跨格标牌仅替换不适用的登记格距离校验。 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class SignUseItemMixin {
    @Shadow public ServerPlayer player;
    /** 通过服务端实际射线验证后允许命中偏离登记格；仍把原始真实命中传给物品，保证上下端口选择正确。 */
    @WrapOperation(method="handleUseItemOn",at=@At(value="INVOKE",target="Lnet/minecraft/world/phys/Vec3;subtract(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 signHitLocation(Vec3 point,Vec3 center,Operation<Vec3> original,ServerboundUseItemOnPacket packet){return SignInteractions.valid(player,packet.getHand(),packet.getHitResult())?Vec3.ZERO:original.call(point,center);}
    //? if >=1.21.1 {
    /** 现代版本的登记格触及判断改为已验证的实际部件命中；非标牌与非法包完整沿用原生判断。 */
    //? if >=1.21.11 {
    @WrapOperation(method="handleUseItemOn",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;isWithinBlockInteractionRange(Lnet/minecraft/core/BlockPos;D)Z"))
    //?} else {
    /*@WrapOperation(method="handleUseItemOn",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;canInteractWithBlock(Lnet/minecraft/core/BlockPos;D)Z"))
    *///?}
    private boolean signHitRange(ServerPlayer source,BlockPos pos,double extra,Operation<Boolean> original,ServerboundUseItemOnPacket packet){return SignInteractions.valid(source,packet.getHand(),packet.getHitResult())||original.call(source,pos,extra);}
    //?}
}
