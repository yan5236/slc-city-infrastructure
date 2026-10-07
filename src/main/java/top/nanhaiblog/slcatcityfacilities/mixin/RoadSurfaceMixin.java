package top.nanhaiblog.slcatcityfacilities.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.nanhaiblog.slcatcityfacilities.client.RoadClient;

/** 客户端路面变化只使覆盖本区块的道路网格失效，不逐帧扫描或周期重建全路网。 */
@Mixin(ClientLevel.class)
public abstract class RoadSurfaceMixin {
    /** 原生方块更新后通知对应水平区块，重建由下一次提取帧延迟合并处理。 */
    @Inject(method="setBlocksDirty",at=@At("TAIL"))
    private void roadBlockChanged(BlockPos pos, BlockState before, BlockState after, CallbackInfo callback) {
        RoadClient.invalidate(pos.getX()>>4,pos.getZ()>>4);
    }
    /** 区块重新进入客户端后重建之前因缺失而隐藏的部分，不依赖端点区块。 */
    @Inject(method="onChunkLoaded",at=@At("TAIL"))
    private void roadChunkLoaded(ChunkPos pos,CallbackInfo callback) { RoadClient.invalidate(pos.getMinBlockX()>>4,pos.getMinBlockZ()>>4); }
    /** 卸载后清除对应网格，业务快照由服务器订阅管理而不在这里删除。 */
    @Inject(method="unload",at=@At("TAIL"))
    private void roadChunkUnloaded(LevelChunk chunk,CallbackInfo callback) { var pos=chunk.getPos();RoadClient.invalidate(pos.getMinBlockX()>>4,pos.getMinBlockZ()>>4); }
}
