package top.nanhaiblog.slcatcityfacilities.mixin;

import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.nanhaiblog.slcatcityfacilities.parking.ParkingClock;

/** 围绕原生一次服务器调用采样；涵盖单机暂停与空服暂停，避免客户端类进入专用服。 */
@Mixin(MinecraftServer.class)
public abstract class ParkingClockMixin {
    @Unique private final ParkingClock parkingClock = new ParkingClock();
    @Unique private long parkingBefore;
    /** 在虚调用前保存世界刻，暂停分支即使不调用父类 tickServer 也会经过此处。 */
    //? if >=1.21.11 {
    @Inject(method = "processPacketsAndTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;tickServer(Ljava/util/function/BooleanSupplier;)V"))
    //?} else {
    /*@Inject(method = "runServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;tickServer(Ljava/util/function/BooleanSupplier;)V"))
    *///?}
    private void parkingBeforeTick(CallbackInfo ci) { parkingBefore = ((MinecraftServer)(Object)this).overworld().getGameTime(); }
    /** 调用返回后累计真实运行时间；不使用世界日时差，因此睡觉和 time 指令不增加计费。 */
    //? if >=1.21.11 {
    @Inject(method = "processPacketsAndTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;tickServer(Ljava/util/function/BooleanSupplier;)V", shift = At.Shift.AFTER))
    //?} else {
    /*@Inject(method = "runServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;tickServer(Ljava/util/function/BooleanSupplier;)V", shift = At.Shift.AFTER))
    *///?}
    private void parkingAfterTick(CallbackInfo ci) { parkingClock.sample((MinecraftServer)(Object)this, parkingBefore, System.nanoTime()); }
}
