package top.nanhaiblog.slcatcityfacilities.vehicle.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import top.nanhaiblog.slcatcityfacilities.vehicle.CarClient;

@Mixin(value=Minecraft.class,priority=1050)
abstract class CarInputMixin {
    /** 把一次完整的使用操作交给车辆，避免主副手各提交一份订单。 */
    @Inject(method="startUseItem",at=@At("HEAD"),cancellable=true)
    private void slcatUse(CallbackInfo ci){if(CarClient.use())ci.cancel();}
    /** 乘员不能穿过车体攻击或采掘方块。 */
    @Inject(method="startAttack",at=@At("HEAD"),cancellable=true)
    private void slcatAttack(CallbackInfoReturnable<Boolean> ci){if(CarClient.seated())ci.setReturnValue(false);}
    /** 按住攻击键上车时停止后续采掘。 */
    @Inject(method="continueAttack",at=@At("HEAD"),cancellable=true)
    private void slcatHold(CallbackInfo ci){if(CarClient.seated())ci.cancel();}
    /** 切换画面时取消部署草稿，乘车时拦截背包类页面。 */
    @Inject(method="setScreen",at=@At("HEAD"),cancellable=true)
    private void slcatScreen(net.minecraft.client.gui.screens.Screen screen,CallbackInfo ci){
        if(CarClient.screen(screen))ci.cancel();
    }
    /** 在游戏消费按键前清除乘车禁用的物品操作。 */
    @Inject(method="handleKeybinds",at=@At("HEAD"))
    private void slcatBeforeKeys(CallbackInfo ci){CarClient.pre();}
    /** 在本刻世界和玩家已更新后驱动车机、跟车视角和漂移音画。 */
    @Inject(method="tick",at=@At("TAIL"))
    private void slcatTick(CallbackInfo ci){CarClient.tick();}
    /** 关闭游戏设备前释放车辆缓冲、屏幕与车灯投影。 */
    @Inject(method="close",at=@At("HEAD"))
    private void slcatRelease(CallbackInfo ci){top.nanhaiblog.slcatcityfacilities.vehicle.CarRender.release();}
}
