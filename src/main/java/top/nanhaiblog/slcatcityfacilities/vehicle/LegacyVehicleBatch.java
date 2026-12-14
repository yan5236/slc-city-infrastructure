//? if <1.21.11 {
/*package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import static org.lwjgl.opengl.GL32C.*;

// 旧渲染器按共享提交次序直接绘制原始索引三角形。车漆、轮毂、玻璃和灯光的参数均由 CarRender 决定。
final class VehicleBatch implements AutoCloseable {
    private static LegacyDepth mask;
    private final Transform[] transforms;
    private LegacyGpu gpu;
    private boolean outline;
    private int shader;
    record Transform(Matrix4f model,Vector4f color,Vector3f direction){}

    // 以原始槽位索引保存一次性姿态，不在加载器分支重新计算关节角度。
    VehicleBatch(int capacity){transforms=new Transform[capacity];}
    // 同一节点的各材质可以使用不同透明度和光晕方向。
    void transform(int slot,Matrix4f model,Vector4f color,Vector3f direction){
        transforms[slot]=new Transform(model,color,direction);
    }
    // 普通提交写入主目标，回收器仅向按当前分辨率分配的轮廓遮罩写入车身。
    boolean begin(boolean outline){
        gpu=new LegacyGpu();
        this.outline=outline;
        if(outline){
            var target=Minecraft.getInstance().getMainRenderTarget();
            if(mask==null||mask.width!=target.width||mask.height!=target.height){
                if(mask!=null)mask.close();
                mask=new LegacyDepth(target.width,target.height);
            }
            mask.begin();
        }
        glEnableVertexAttribArray(1);
        return true;
    }
    // 车身写深度，透明与光晕分层混合，轮廓遮罩只记录覆盖面。
    void layer(boolean glow,boolean glass){
        shader=gpu.use(glow?"s7_halo":"body");
        glDepthMask(outline||!glass);
        if(glass&&!outline){
            glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,glow?GL_ONE:GL_ONE_MINUS_SRC_ALPHA);
        }else glDisable(GL_BLEND);
    }
    // 上传当前刚性节点变换，按 12 字节位置和 4 字节归一化颜色解释顶点。
    void draw(int slot,VehicleBuffer vertices,VehicleBuffer indices){
        var t=transforms[slot];
        gpu.matrix(shader,"ModelViewMat",t.model);
        var c=t.color;var d=t.direction;
        glUniform4f(glGetUniformLocation(shader,"ColorModulator"),c.x,c.y,c.z,c.w);
        glUniform3f(glGetUniformLocation(shader,"ModelOffset"),d.x,d.y,d.z);
        glBindBuffer(GL_ARRAY_BUFFER,vertices.buffer);
        glVertexAttribPointer(0,3,GL_FLOAT,false,16,0L);
        glVertexAttribPointer(1,4,GL_UNSIGNED_BYTE,true,16,12L);
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,indices.buffer);
        glDrawElements(GL_TRIANGLES,indices.size/4,GL_UNSIGNED_INT,0L);
    }
    // 轮廓仅在车身边界外着色，完成后恢复游戏 GL 状态。
    public void close(){
        if(gpu==null)return;
        try{
            if(outline&&mask!=null){
                gpu.restoreTarget();glDisable(GL_BLEND);
                gpu.texture(gpu.use("edge"),"Mask",0,mask.texture);gpu.fullscreen();
            }
        }finally{gpu.close();}
    }
    // 退出游戏时归还遮罩与各个车辆绘制程序。
    static void release(){
        if(mask!=null){mask.close();mask=null;}
        LegacyGpu.release();
    }
}
*///?}
