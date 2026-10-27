package top.nanhaiblog.slcatcityfacilities.roadsign;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 对跨格显示的标牌部件补充原生射线命中，返回真实归属格，继续使用原生拆除和物品流程。 */
public final class SignPicking {
    /** 射线工具不缓存世界或实体。 */
    private SignPicking(){}

    /** 只读射线附近已加载部件，先筛外包围盒再命中分段形状；空隙不阻挡射线，普通实心方块仍可遮挡。 */
    public static BlockHitResult pick(Level level,Vec3 eye,Vec3 end,BlockHitResult original){
        var result=original;double nearest=original.getType()==HitResult.Type.MISS?eye.distanceToSqr(end):eye.distanceToSqr(original.getLocation());
        // shortcut: 补查原点距射线 36 格内的部件；超长杆架旋转超过此范围时需改为已加载部件空间索引。
        int minX=(int)Math.floor(Math.min(eye.x,end.x)-36)>>4,maxX=(int)Math.floor(Math.max(eye.x,end.x)+36)>>4;
        int minZ=(int)Math.floor(Math.min(eye.z,end.z)-36)>>4,maxZ=(int)Math.floor(Math.max(eye.z,end.z)+36)>>4;
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++){
            //? if >=1.21.1 {
            var chunk=level.getChunkSource().getChunk(x,z,net.minecraft.world.level.chunk.status.ChunkStatus.FULL,false);
            //?} else {
            /*var chunk=level.getChunkSource().getChunk(x,z,net.minecraft.world.level.chunk.ChunkStatus.FULL,false);
            *///?}
            if(!(chunk instanceof net.minecraft.world.level.chunk.LevelChunk loaded))continue;
            for(var entity:loaded.getBlockEntities().values())if(entity instanceof SignEntity sign){
                var bounds=sign.bounds(sign.yaw,sign.pitch);if(!bounds.contains(eye)&&bounds.clip(eye,end).isEmpty())continue;
                var hit=sign.shape().clip(eye,end,BlockPos.ZERO);
                if(hit!=null&&eye.distanceToSqr(hit.getLocation())<nearest){
                    nearest=eye.distanceToSqr(hit.getLocation());result=new BlockHitResult(hit.getLocation(),hit.getDirection(),sign.getBlockPos(),hit.isInside());
                }
            }
        }
        return result;
    }
}
