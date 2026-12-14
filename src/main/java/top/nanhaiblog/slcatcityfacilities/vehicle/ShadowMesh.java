package top.nanhaiblog.slcatcityfacilities.vehicle;

//? if >=1.21.11 {
import com.mojang.blaze3d.buffers.GpuBuffer;
//?}
import com.mojang.blaze3d.systems.*;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.world.phys.AABB;

/** 只保存投影所需的位置。方块和实体分别更新，同一批四边形可供左右前灯重复使用。 */
final class ShadowMesh implements AutoCloseable {
    //? if >=1.21.11 {
    private final ByteBufferBuilder storage=new ByteBufferBuilder(65536);
    private BufferBuilder builder;
    private GpuBuffer vertices;
    private int count;

    /** 延迟创建写入器，无投影物时不分配顶点或提交空绘制。 */
    BufferBuilder writer(){
        if(builder==null)builder=new BufferBuilder(storage,VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION);
        return builder;
    }
    //?} else {
    /*private final LegacyShadow mesh=new LegacyShadow();
    // 地形和实际实体模型向相同的旧版顶点接收器写入相机相对坐标。
    LegacyShadow writer(){return mesh;}
    *///?}
    /** 按下、上、北、南、西、东六位写入露出的面，剔除地砖间的竖面，防止深度斜率偏移不同而在平路上产生暗纹。 */
    void box(float x,float y,float z,float u,float v,float w,int faces){
        if(faces==0)return;
        var b=writer();
        if((faces&1)!=0){b.addVertex(x,y,z);b.addVertex(x,y,w);b.addVertex(u,y,w);b.addVertex(u,y,z);}
        if((faces&2)!=0){b.addVertex(x,v,z);b.addVertex(x,v,w);b.addVertex(u,v,w);b.addVertex(u,v,z);}
        if((faces&4)!=0){b.addVertex(x,y,z);b.addVertex(x,v,z);b.addVertex(u,v,z);b.addVertex(u,y,z);}
        if((faces&8)!=0){b.addVertex(x,y,w);b.addVertex(x,v,w);b.addVertex(u,v,w);b.addVertex(u,y,w);}
        if((faces&16)!=0){b.addVertex(x,y,z);b.addVertex(x,v,z);b.addVertex(x,v,w);b.addVertex(x,y,w);}
        if((faces&32)!=0){b.addVertex(u,y,z);b.addVertex(u,v,z);b.addVertex(u,v,w);b.addVertex(u,y,w);}
    }

    /** 将方块局部盒或实体世界盒偏移到小坐标空间，避免世界边界附近单精度丢失。 */
    void box(AABB a,double dx,double dy,double dz){
        box((float)(a.minX+dx),(float)(a.minY+dy),(float)(a.minZ+dz),
            (float)(a.maxX+dx),(float)(a.maxY+dy),(float)(a.maxZ+dz),63);
    }

    //? if >=1.21.11 {
    /** 结束当前批次并复用已分配的显存，空批次也要清除旧索引数，避免移除实体后留下影子。 */
    void upload(){
        count=0;
        if(builder==null)return;
        try(var mesh=builder.build()){
            builder=null;
            if(mesh==null)return;
            var data=mesh.vertexBuffer();
            int bytes=data.remaining();
            if(vertices==null||vertices.size()<bytes){
                if(vertices!=null)vertices.close();
                vertices=RenderSystem.getDevice().createBuffer(()->"S7 casters",GpuBuffer.USAGE_VERTEX|GpuBuffer.USAGE_COPY_DST,
                    Integer.highestOneBit(bytes)*2L);
            }
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(vertices.slice(0,bytes),data);
            count=mesh.drawState().indexCount();
            RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS).getBuffer(count);
        }
    }

    /** 用预先写好的原点到灯光裁剪空间矩阵提交四边形，共用原版顺序索引。 */
    void draw(RenderPass pass,com.mojang.blaze3d.buffers.GpuBufferSlice transform){
        if(count==0)return;
        var indices=RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        pass.setUniform("DynamicTransforms",transform);
        pass.setVertexBuffer(0,vertices);
        pass.setIndexBuffer(indices.getBuffer(count),indices.type());
        pass.drawIndexed(0,0,count,1);
    }
    //?} else {
    /*// 本轮全部遮挡面收集完成后再上传一次，空批次清除计数。
    void upload(){mesh.upload();}
    // 仅绑定位置数据，深度着色器和投影矩阵由调用方提供。
    void draw(){mesh.draw();}
    *///?}
    /** 客户端停止时释放原生内存和顶点缓冲。 */
    @Override public void close(){
        //? if >=1.21.11 {
        if(vertices!=null)vertices.close();
        storage.close();
        //?} else {
        /*mesh.close();
        *///?}
    }
}
