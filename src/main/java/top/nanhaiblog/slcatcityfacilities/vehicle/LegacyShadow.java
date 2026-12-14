//? if <1.21.11 {
/*package top.nanhaiblog.slcatcityfacilities.vehicle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.nio.FloatBuffer;
import org.lwjgl.system.MemoryUtil;
import static org.lwjgl.opengl.GL32C.*;

// 旧版没有统一的 GPU 缓冲接口，复用原生模型输出的位置流，四边形按原版对角线拆分。
final class LegacyShadow implements VertexConsumer, AutoCloseable {
    private FloatBuffer data=MemoryUtil.memAllocFloat(16384);
    private int buffer,count;
    private final float[] quad=new float[12];
    private int cursor;
    // 每四个位置构成一个面，显式拆为两个三角形以兼容核心上下文。
    public LegacyShadow addVertex(float x,float y,float z){
        quad[cursor++]=x;quad[cursor++]=y;quad[cursor++]=z;
        if(cursor==12){
            if(data.remaining()<18)data=MemoryUtil.memRealloc(data,data.capacity()*2);
            data.put(quad,0,9).put(quad,6,6).put(quad,0,3);
            cursor=0;
        }
        return this;
    }
    //? if >=1.21.1 {
    // 深度通道忽略顶点颜色。
    public VertexConsumer setColor(int r,int g,int b,int a){return this;}
    // 深度通道不采样表面纹理。
    public VertexConsumer setUv(float u,float v){return this;}
    // 受击叠色不改变轮廓。
    public VertexConsumer setUv1(int u,int v){return this;}
    // 亮度贴图不影响深度。
    public VertexConsumer setUv2(int u,int v){return this;}
    // 双面深度不使用法线。
    public VertexConsumer setNormal(float x,float y,float z){return this;}
    //?} else {
    /^// 旧版以双精度提交相机相对位置，转为和车身相同的单精度。
    public VertexConsumer vertex(double x,double y,double z){return addVertex((float)x,(float)y,(float)z);}
    // 深度通道忽略颜色。
    public VertexConsumer color(int r,int g,int b,int a){return this;}
    // 不采样表面纹理。
    public VertexConsumer uv(float u,float v){return this;}
    // 不采样受击叠色。
    public VertexConsumer overlayCoords(int u,int v){return this;}
    // 不采样亮度贴图。
    public VertexConsumer uv2(int u,int v){return this;}
    // 双面深度不使用法线。
    public VertexConsumer normal(float x,float y,float z){return this;}
    // 位置已在 vertex 中立即写入。
    public void endVertex(){}
    // 深度专用接收器无需记忆默认颜色。
    public void defaultColor(int r,int g,int b,int a){}
    // 接收器未设置默认颜色，无须清理。
    public void unsetDefaultColor(){}
    ^///?}
    // 复用缓冲名，保留当前游戏绑定，供两侧前灯重复绘制。
    void upload(){
        cursor=0;count=data.position()/3;
        if(count==0)return;
        if(buffer==0)buffer=glGenBuffers();
        int previous=glGetInteger(GL_COPY_WRITE_BUFFER);
        glBindBuffer(GL_COPY_WRITE_BUFFER,buffer);
        glBufferData(GL_COPY_WRITE_BUFFER,data.flip(),GL_DYNAMIC_DRAW);
        glBindBuffer(GL_COPY_WRITE_BUFFER,previous);
        data.clear();
    }
    // 使用当前灯光矩阵绘制三角面，不改变材质和摄像机状态。
    void draw(){
        if(count==0)return;
        glBindBuffer(GL_ARRAY_BUFFER,buffer);
        glVertexAttribPointer(0,3,GL_FLOAT,false,12,0L);
        glDrawArrays(GL_TRIANGLES,0,count);
    }
    // 释放原生暂存及显存，每个车灯场景只在关闭时调用一次。
    public void close(){if(buffer!=0)glDeleteBuffers(buffer);MemoryUtil.memFree(data);}
}
*///?}
