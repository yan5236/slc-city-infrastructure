package top.nanhaiblog.slcatcityfacilities.roadsign;

import com.google.common.collect.Iterables;
import java.util.ArrayList;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.*;

/** 给原生碰撞遍历补充跨格部件；直接读取现有实体，旧存档无需生成占位方块。 */
public final class SignCollisions {
    /** 碰撞工具不缓存世界或部件，拆除及角度同步后立即使用新边界。 */
    private SignCollisions(){}

    /** 保留原生形状并追加与查询区域相交部件的实际分段形状；不填满悬臂空隙，不加载区块或改变普通方块碰撞。 */
    public static Iterable<VoxelShape> append(Level level,AABB box,Iterable<VoxelShape> original){
        var extra=new ArrayList<VoxelShape>();var query=Shapes.create(box);
        // 与跨格射线采用相同的原点搜索范围；shortcut: 超过 36 格的结构位移需改用部件空间索引。
        int minX=(int)Math.floor(box.minX-36)>>4,maxX=(int)Math.floor(box.maxX+36)>>4;
        int minZ=(int)Math.floor(box.minZ-36)>>4,maxZ=(int)Math.floor(box.maxZ+36)>>4;
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++){
            //? if >=1.21.1 {
            var chunk=level.getChunkSource().getChunk(x,z,net.minecraft.world.level.chunk.status.ChunkStatus.FULL,false);
            //?} else {
            /*var chunk=level.getChunkSource().getChunk(x,z,net.minecraft.world.level.chunk.ChunkStatus.FULL,false);
            *///?}
            if(!(chunk instanceof net.minecraft.world.level.chunk.LevelChunk loaded))continue;
            for(var entity:loaded.getBlockEntities().values())if(entity instanceof SignEntity sign){
                var bounds=sign.bounds(sign.yaw,sign.pitch);
                if(bounds.intersects(box)){var shape=sign.shape();if(Shapes.joinIsNotEmpty(shape,query,BooleanOp.AND))extra.add(shape);}
            }
        }
        return extra.isEmpty()?original:Iterables.concat(original,extra);
    }
}
