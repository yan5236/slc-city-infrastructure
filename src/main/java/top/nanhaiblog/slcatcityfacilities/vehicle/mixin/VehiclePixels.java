//? if <1.21.11 {
/*package top.nanhaiblog.slcatcityfacilities.vehicle.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// 提供旧版动态纹理缺少的像素地址读取入口。
@Mixin(NativeImage.class)
public interface VehiclePixels {
    // 只用于未释放的本车画布，地址不跨帧缓存。
    @Accessor("pixels") long slcatPixels();
}
*///?}
