//? if <1.21.11 {
/*package top.nanhaiblog.slcatcityfacilities.vehicle.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// 旧版骑乘跳跃字段在服务端收到原生输入包时更新，只读作车辆制动。
@Mixin(LivingEntity.class)
public interface RiderInputAccess {
    // 返回玩家最近提交的跳跃状态，避免额外的自定义驾驶通道。
    @Accessor("jumping") boolean slcatJumping();
}
*///?}
