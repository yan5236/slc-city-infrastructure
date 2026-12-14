//? if >=1.21.11 {
package top.nanhaiblog.slcatcityfacilities.vehicle;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.*;
import com.mojang.blaze3d.systems.*;
import com.mojang.blaze3d.vertex.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DynamicUniforms;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** 现代管线按车合并变换上传，业务层只提交同一组节点、索引与材质顺序。 */
final class VehicleBatch implements AutoCloseable {
    private static final RenderPipeline SOLID=pipeline("s7",true),GLASS=pipeline("s7_glass",false);
    private static final Identifier HALO=top.nanhaiblog.slcatcityfacilities.compat.Ids.of(Vehicles.ID,"core/s7_halo");
    private static final RenderPipeline GLOW=RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
        .withLocation(HALO).withVertexShader(HALO).withFragmentShader(HALO)
        //? if >=26.1 {
        /*.withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING)).withDepthStencilState(depth(false))
        *///?} else {
        .withBlend(BlendFunction.LIGHTNING).withDepthWrite(false)
        //?}
        .withCull(false)
        .withVertexFormat(DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.TRIANGLES).build();
    /** 采用位置颜色着色器并切换深度写入，避免透明玻璃挡住乘员。 */
    private static RenderPipeline pipeline(String key,boolean depth){
        var builder=RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withLocation(top.nanhaiblog.slcatcityfacilities.compat.Ids.of(Vehicles.ID,key)).withCull(false)
            //? if >=26.1 {
            /*.withDepthStencilState(depth(depth))
            *///?} else {
            .withDepthWrite(depth)
            //?}
            .withVertexFormat(DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.TRIANGLES);
        //? if >=26.1 {
        /*if(depth)builder.withColorTargetState(ColorTargetState.DEFAULT);
        *///?} else {
        if(depth)builder.withoutBlend();
        //?}
        return builder.build();
    }
    //? if >=26.1 {
    /*// 兼容新版组合深度状态，透明面仍然测试深度，但不遮住其后物体。
    private static DepthStencilState depth(boolean write){
        return new DepthStencilState(com.mojang.blaze3d.platform.CompareOp.LESS_THAN_OR_EQUAL,write);
    }
    *///?}
    private final ArrayList<DynamicUniforms.Transform> pending;
    private final int[] slots;
    private final Matrix4f identity=new Matrix4f();
    private RenderPass pass;
    private GpuBufferSlice[] transforms;

    /** 容量按实际节点数与材质通道数的乘积预留。 */
    VehicleBatch(int capacity){slots=new int[capacity];pending=new ArrayList<>(capacity);}
    /** 存下关节变换与灯光方向，只为有效的顶点批次分配槽位。 */
    void transform(int slot,Matrix4f m,Vector4f color,Vector3f direction){
        slots[slot]=pending.size();
        pending.add(new DynamicUniforms.Transform(m,color,direction,identity));
    }
    /** 一次上传全部变换。原版未分配轮廓目标时仅跳过轮廓。 */
    boolean begin(boolean outline){
        var mc=Minecraft.getInstance();
        var target=outline?mc.levelRenderer.entityOutlineTarget():mc.getMainRenderTarget();
        if(target==null)return false;
        transforms=RenderSystem.getDynamicUniforms().writeTransforms(pending.toArray(DynamicUniforms.Transform[]::new));
        pass=RenderSystem.getDevice().createCommandEncoder().createRenderPass(()->"Vehicle",target.getColorTextureView(),
            OptionalInt.empty(),target.getDepthTextureView(),OptionalDouble.empty());
        RenderSystem.bindDefaultUniforms(pass);
        return true;
    }
    /** 光晕采用加色混合，透明层不写深度，其余车壳保持不透明。 */
    void layer(boolean glow,boolean glass){pass.setPipeline(glow?GLOW:glass?GLASS:SOLID);}
    /** 按上传时的槽位和原始三角形索引绘制一次。 */
    void draw(int slot,VehicleBuffer vertices,VehicleBuffer indices){
        pass.setUniform("DynamicTransforms",transforms[slots[slot]]);
        pass.setVertexBuffer(0,vertices.buffer);
        pass.setIndexBuffer(indices.buffer,VertexFormat.IndexType.INT);
        pass.drawIndexed(0,0,(int)indices.buffer.size()/4,1);
    }
    /** 结束本车绘制，统一缓冲归原版渲染系统持有。 */
    public void close(){if(pass!=null)pass.close();}
    /** 现代版没有额外常驻的着色器程序，设备负责释放管线。 */
    static void release(){}
}
//?}
