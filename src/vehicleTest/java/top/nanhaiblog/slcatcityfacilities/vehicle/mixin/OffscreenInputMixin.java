package top.nanhaiblog.slcatcityfacilities.vehicle.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 仅离屏回归启用。在原版切换界面或进入世界前拦下系统光标捕获和复位，测试直接调用游戏事件。 */
@Mixin(InputConstants.class)
abstract class OffscreenInputMixin {
    /** 拒绝向 GLFW 下发光标模式或屏幕位置；不会改变正常构建的玩家输入。 */
    @Inject(method="grabOrReleaseMouse",at=@At("HEAD"),cancellable=true)
    private static void skipCursor(CallbackInfo callback){
        if(Boolean.getBoolean("vehicle.offscreen"))callback.cancel();
    }
}
