package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.nio.ByteBuffer;
//? if >=1.21.11 {
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
//?} else {
/*import static org.lwjgl.opengl.GL32C.*;
*///?}

/** 模型静态顶点和索引都按原始字节上传一次，两个后端不转换拓扑。 */
final class VehicleBuffer implements AutoCloseable {
    //? if >=1.21.11 {
    final GpuBuffer buffer;
    /** 根据缓冲用途创建设备对象，保持曲面原有索引次序。 */
    VehicleBuffer(ByteBuffer data,boolean indices){
        buffer=RenderSystem.getDevice().createBuffer(()->"Vehicle",indices?GpuBuffer.USAGE_INDEX:GpuBuffer.USAGE_VERTEX,data);
    }
    /** 退出客户端时归还设备内存。 */
    public void close(){buffer.close();}
    //?} else {
    /*final int buffer=glGenBuffers();
    final int size;
    // 使用复制目标上传以免更改游戏当前 VAO 的索引绑定。
    VehicleBuffer(ByteBuffer data,boolean indices){
        size=data.remaining();
        int previous=glGetInteger(GL_COPY_WRITE_BUFFER);
        glBindBuffer(GL_COPY_WRITE_BUFFER,buffer);
        glBufferData(GL_COPY_WRITE_BUFFER,data,GL_STATIC_DRAW);
        glBindBuffer(GL_COPY_WRITE_BUFFER,previous);
    }
    // 网格随渲染器结束释放，释放后禁止再次绘制。
    public void close(){glDeleteBuffers(buffer);}
    *///?}
}
