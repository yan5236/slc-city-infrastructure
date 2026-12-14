package top.nanhaiblog.slcatcityfacilities.vehicle;

//? if >=1.21.11 {
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
//?}
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import java.awt.image.*;
import java.nio.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import top.nanhaiblog.slcatcityfacilities.compat.Ids;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** 交互大屏和实体屏共用唯一动态纹理。实体屏保留深度测试，车外无人时不创建额外资源。 */
final class DeckTexture {
    static final Identifier ID=Ids.of(Vehicles.ID,"dynamic/s7_display");
    static final DeckView VIEW=new DeckView();
    private static final BufferedImage IMAGE=new BufferedImage(DeckView.W,DeckView.H,BufferedImage.TYPE_INT_ARGB);
    //? if >=1.21.11 {
    private static final RenderPipeline PANEL=RenderPipeline.builder(RenderPipelines.GUI_TEXTURED_SNIPPET)
        .withLocation(Ids.of(Vehicles.ID,"s7_display")).withCull(false)
        //? if >=26.1 {
        /*.withDepthStencilState(com.mojang.blaze3d.pipeline.DepthStencilState.DEFAULT)
        *///?} else {
        .withDepthTestFunction(com.mojang.blaze3d.platform.DepthTestFunction.LEQUAL_DEPTH_TEST).withDepthWrite(true)
        //?}
        .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR,VertexFormat.Mode.TRIANGLES).build();
    private static GpuBuffer panel;
    private static VehicleSpec displayed;
    //?}
    private static DynamicTexture texture;
    private static long switched,painted;
    private static int page=-1;
    private static boolean expanded;

    /** 离座和重连后重新绘制，清空原先命中区域所依赖的帧号。 */
    static void reset(){page=-1;painted=0;}

    /** 仅对正在使用的屏幕刷新；抽屉上滑用真实时间计时，静止世界屏降到每秒四帧。 */
    static void update(Car car,int x,int y,boolean gui){
        long now=System.nanoTime();
        int next=car.cabin.state.page();
        if(page!=next){page=next;switched=now;painted=0;}
        float progress=Math.min(1,(now-switched)/440_000_000f);
        boolean animating=page==Cabin.APPS&&progress<1;
        long interval=animating?22_000_000L:gui?50_000_000L:car.moving()?97_000_000L:245_000_000L;
        if(gui==expanded&&now-painted<interval)return;
        painted=now;expanded=gui;
        VIEW.paint(IMAGE,car,x,y,progress);
        if(texture==null){
            texture=VehiclePage.texture(DeckView.W,DeckView.H);
            Minecraft.getInstance().getTextureManager().register(ID,texture);
        }
        int[] raw=((DataBufferInt)IMAGE.getRaster().getDataBuffer()).getData();
        for(int i=0;i<raw.length;i++){
            int p=raw[i];raw[i]=(p&0xff00ff00)|((p&255)<<16)|((p>>>16)&255);
        }
        VehiclePage.pixels(texture,raw);
        texture.upload();
    }

    /** 在原车横屏玻璃前方生成六个顶点，UV 从驾驶舱向前读，覆盖原模型的赛道装饰。 */
    private static ByteBuffer mesh(VehicleSpec spec){
        float[] screen=spec.screen();
        ByteBuffer vertices=ByteBuffer.allocateDirect(6*24).order(ByteOrder.nativeOrder());
        for(int i:new int[]{0,1,2,2,1,3}){
            float u=i%2,v=i/2;
            vertices.putFloat((u-.5f)*screen[0]).putFloat(screen[1]-v*screen[2]).putFloat(screen[3]);
            vertices.putFloat(u).putFloat(v).putInt(-1);
        }
        return vertices.flip();
    }

    /** 将中控绑定到与车体完全相同的模型矩阵，仅为本机所在的车绘制，避免其他车显示私人曲目。 */
    static void draw(Matrix4f root,Car car){
        var mc=Minecraft.getInstance();
        if(car==null||car!=DeckClient.car)return;
        if(!(mc.screen instanceof DeckScreen)||texture==null)update(car,-1,-1,false);
        //? if >=1.21.11 {
        if(panel==null||displayed!=car.spec()){
            release();displayed=car.spec();panel=RenderSystem.getDevice().createBuffer(()->"Vehicle media",GpuBuffer.USAGE_VERTEX,mesh(displayed));
        }
        var target=mc.getMainRenderTarget();
        var transform=RenderSystem.getDynamicUniforms().writeTransform(root,new Vector4f(1),new Vector3f(),new Matrix4f());
        try(var pass=RenderSystem.getDevice().createCommandEncoder().createRenderPass(()->"S7 media",
            target.getColorTextureView(),OptionalInt.empty(),target.getDepthTextureView(),OptionalDouble.empty())){
            RenderSystem.bindDefaultUniforms(pass);
            pass.setPipeline(PANEL);pass.setUniform("DynamicTransforms",transform);
            pass.bindTexture("Sampler0",texture.getTextureView(),texture.getSampler());
            pass.setVertexBuffer(0,panel);pass.draw(0,6);
        }
        //?} else {
        /*LegacyGpu.display(root,texture.getId(),mesh(car.spec()));
        *///?}
    }

    /** 客户端关闭时释放独立网格，共享纹理由游戏纹理管理器统一销毁。 */
    static void release(){
        //? if >=1.21.11 {
        if(panel!=null){panel.close();panel=null;}
        //?}
    }
}
