package top.nanhaiblog.slcatcityfacilities.mixin;

import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.nanhaiblog.slcatcityfacilities.roadsign.SignCollisions;

/** 双端补齐原生世界碰撞查询，覆盖角色移动、空间检查及新版移动前的形状收集。 */
@Mixin(CollisionGetter.class)
public interface SignCollisionMixin {
    /** 原生结果仍参与碰撞求解；仅真实世界追加跨格部件，非世界视图保持原行为。 */
    //? if >=1.21.11 {
    @Inject(method="getBlockCollisionsFromContext",at=@At("RETURN"),cancellable=true)
    private void signCollisions(net.minecraft.world.phys.shapes.CollisionContext context,AABB box,CallbackInfoReturnable<Iterable<VoxelShape>> callback){
    //?} else {
    /*@Inject(method="getBlockCollisions",at=@At("RETURN"),cancellable=true)
    private void signCollisions(net.minecraft.world.entity.Entity entity,AABB box,CallbackInfoReturnable<Iterable<VoxelShape>> callback){
    *///?}
        if((Object)this instanceof Level level)callback.setReturnValue(SignCollisions.append(level,box,callback.getReturnValue()));
    }
}
