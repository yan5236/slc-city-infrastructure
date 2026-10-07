package top.nanhaiblog.slcatcityfacilities.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.nanhaiblog.slcatcityfacilities.roadmarking.RoadStorage;

/** 实际方块替换后更新道路依附关系，不创建实体、计划刻或全世界地形扫描。 */
@Mixin(LevelChunk.class)
public abstract class RoadSupportMixin {
    /** 原生返回的旧状态避免递归更新共用临时字段；仅服务端且实际发生替换时处理。
     * 1.21.11 起第三参数为更新标志，旧版为运动标记，业务处理不依赖其数值。
     */
    @Inject(method="setBlockState",at=@At("RETURN"))
    //? if >=1.21.11 {
    private void roadSupportChanged(BlockPos pos,BlockState state,int flags,CallbackInfoReturnable<BlockState> callback) {
    //?} else {
    /*private void roadSupportChanged(BlockPos pos,BlockState state,boolean moving,CallbackInfoReturnable<BlockState> callback) {
    *///?}
        var old=callback.getReturnValue();
        if(old!=null&&old!=state&&((LevelChunk)(Object)this).getLevel() instanceof ServerLevel level)RoadStorage.surfaceChanged(level,pos,old,state);
    }
}
