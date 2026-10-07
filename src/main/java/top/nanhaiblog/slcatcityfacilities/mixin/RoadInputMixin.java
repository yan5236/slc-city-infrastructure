package top.nanhaiblog.slcatcityfacilities.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.nanhaiblog.slcatcityfacilities.client.RoadInput;

/** 在原生方块交互之前消费虚拟标记鼠标操作，避免误挖或误用其下方路面。 */
@Mixin(Minecraft.class)
public abstract class RoadInputMixin {
    /** 单次左键仅发送一次强拆请求；返回 false 禁止原生攻击分支。 */
    @Inject(method="startAttack", at=@At("HEAD"), cancellable=true)
    private void roadAttack(CallbackInfoReturnable<Boolean> callback) {
        if (RoadInput.click(true)) callback.setReturnValue(false);
    }
    /** 按住左键期间继续阻止方块挖掘，松开后才恢复原生输入。 */
    @Inject(method="continueAttack", at=@At("HEAD"), cancellable=true)
    private void roadContinue(boolean held, CallbackInfo callback) {
        if (RoadInput.blockAttack(held)) callback.cancel();
    }
    /** 右键命中虚拟点直接选点；放点物品仍使用原生路面命中。 */
    @Inject(method="startUseItem", at=@At("HEAD"), cancellable=true)
    private void roadUse(CallbackInfo callback) {
        if (RoadInput.click(false)) callback.cancel();
    }
    /** 世界内 Esc 先结束点选；普通界面有焦点时仍由该界面处理。 */
    @Inject(method="pauseGame", at=@At("HEAD"), cancellable=true)
    private void roadCancel(boolean pauseOnly, CallbackInfo callback) {
        if (RoadInput.cancel()) callback.cancel();
    }
}
