package top.nanhaiblog.slcatcityfacilities.vehicle.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import top.nanhaiblog.slcatcityfacilities.vehicle.CarClient;

@Mixin(net.minecraft.client.gui.Gui.class)
abstract class CarHudMixin {
    /** 无论驾驶还是乘坐，仅取消底部物品格，保留生命值和聊天图层。 */
    //? if >=26.1 {
    /*@Inject(method="extractItemHotbar",at=@At("HEAD"),cancellable=true)
    *///?} else if >=1.21.1 {
    @Inject(method="renderItemHotbar",at=@At("HEAD"),cancellable=true)
    //?} else {
    /*@Inject(method="renderHotbar",at=@At("HEAD"),cancellable=true)
    *///?}
    private void slcatHotbar(CallbackInfo ci){if(CarClient.seated())ci.cancel();}

    /** 在原生界面最后一层追加部署按键提示或主驾圆表。 */
    //? if >=26.1 {
    /*@Inject(method="extractRenderState",at=@At("TAIL"))
    *///?} else {
    @Inject(method="render",at=@At("TAIL"))
    //?}
    //? if >=1.21.1 {
    private void slcatHud(net.minecraft.client.gui.GuiGraphics g,net.minecraft.client.DeltaTracker time,CallbackInfo ci){
    //?} else {
    /*private void slcatHud(net.minecraft.client.gui.GuiGraphics g,float time,CallbackInfo ci){
    *///?}
        CarClient.hud(g);
    }
}
