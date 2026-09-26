package top.nanhaiblog.slcatcityfacilities.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;

/** 适配原区块可用性查询，服务端校验不加载远处区块，客户端保留原生预测语义。 */
public final class LoadedChunks {
    /** 无状态适配不创建实例。 */
    private LoadedChunks() {}

    /** 客户端原生 hasChunk 恒为真；服务端按原区块坐标查询，保留高度范围语义。 */
    public static boolean contains(Level level, BlockPos pos) {
        return level.isClientSide() || level.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
    }
}
