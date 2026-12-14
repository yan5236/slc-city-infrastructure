package top.nanhaiblog.slcatcityfacilities.vehicle;

//? if >=1.21.11 {
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.*;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
//?}
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import java.nio.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** 用左右灯分别看到的最近表面遮挡光束，再从观察者的深度还原可见表面。全部绘制只作用于客户端。 */
public final class RoadLights {
    //? if >=1.21.11 {
    private static final Identifier SHADER=top.nanhaiblog.slcatcityfacilities.compat.Ids.of(Vehicles.ID,"core/s7_road");
    private static final Identifier SHADOW=top.nanhaiblog.slcatcityfacilities.compat.Ids.of(Vehicles.ID,"core/s7_shadow");
    private static final Map<EntityRenderState,Integer> IDS=new IdentityHashMap<>();
    private static final RenderPipeline PIPELINE=RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
        .withLocation(SHADER).withVertexShader(SHADER).withFragmentShader(SHADER)
        .withSampler("SceneDepth").withSampler("LeftDepth").withSampler("RightDepth")
        .withVertexFormat(DefaultVertexFormat.POSITION,VertexFormat.Mode.TRIANGLES)
        //? if >=26.1 {
        /*.withDepthStencilState(Optional.empty()).withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
        *///?} else {
        .withDepthTestFunction(com.mojang.blaze3d.platform.DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false)
        .withBlend(BlendFunction.LIGHTNING)
        //?}
        .withCull(false).build();
    private static final RenderPipeline DEPTH=RenderPipeline.builder()
        .withLocation(SHADOW).withVertexShader(SHADOW).withFragmentShader(SHADOW)
        .withUniform("DynamicTransforms",UniformType.UNIFORM_BUFFER)
        .withVertexFormat(DefaultVertexFormat.POSITION,VertexFormat.Mode.QUADS)
        //? if >=26.1 {
        /*.withColorTargetState(new ColorTargetState(Optional.empty(),0))
        .withDepthStencilState(new DepthStencilState(com.mojang.blaze3d.platform.CompareOp.LESS_THAN_OR_EQUAL,true,1.65f,2))
        *///?} else {
        .withColorWrite(false).withDepthWrite(true).withDepthBias(1.65f,2)
        //?}
        .withCull(false).build();
    //?}
    // 向下多留视野，让车鼻下的光斑也能在灯的深度图中找到对应点。
    private static final Matrix4f PROJECTION=new Matrix4f().setFrustum(-.048f,.048f,-.068f,.028f,.035f,40);
    private static final List<Car> lit=new ArrayList<>();
    private static final LampScene[] scenes=new LampScene[3];
    //? if >=1.21.11 {
    private static GpuBuffer triangle;
    private static TextureTarget left,right;
    //?}
    private static boolean collecting;

    //? if >=1.21.11 {
    /** 只记录本帧渲染状态的实体编号，供模型提交阶段识别原生主网格。 */
    public static void remember(Entity entity,EntityRenderState state){
        if(!CarClient.cars.isEmpty())IDS.put(state,entity.getId());
    }
    //?}

    /** 在原版提交实体前确定光源，最多选择 48 格内三辆亮灯车，优先本车并保留镜头外的光源。 */
    static void begin(){
        var mc=Minecraft.getInstance();
        var camera=mc.gameRenderer.getMainCamera();
        //? if >=1.21.11 {
        Vec3 eye=camera.position();
        //?} else {
        /*Vec3 eye=camera.getPosition();
        *///?}
        lit.clear();
        for(var c:CarClient.cars){
            if(!c.isRemoved()&&c.level()==mc.level&&c.controls.beam()!=0&&c.position().distanceToSqr(eye)<=48*48)lit.add(c);
        }
        if(lit.size()>scenes.length){
            lit.sort(Comparator.comparingDouble(c->c==DeckClient.car?0:c.position().distanceToSqr(eye)));
            lit.subList(scenes.length,lit.size()).clear();
        }
        for(int i=0;i<scenes.length;i++){
            if(i<lit.size()){
                if(scenes[i]==null)scenes[i]=new LampScene();
                scenes[i].begin(lit.get(i),VehicleEvents.partial());
            }else if(scenes[i]!=null)scenes[i].reset();
        }
        collecting=!lit.isEmpty();
    }

    //? if >=1.21.11 {
    /** 由客户端模型提交钩子传入本帧主网格，跳过 GUI、方块实体与未被选中的实体。 */
    public static void capture(SubmitNodeStorage.ModelSubmit<?> submit){
        if(!collecting||!(submit.state() instanceof EntityRenderState state))return;
        var id=IDS.get(state);
        if(id!=null)for(int i=0;i<lit.size();i++)scenes[i].capture(id,submit);
    }
    //?} else {
    /*// 旧版实体在绘制时已经摆好姿态，不重复推进动画。
    public static void capture(int id,PoseStack pose,net.minecraft.client.model.EntityModel<?> model){
        if(collecting)for(int i=0;i<lit.size();i++)scenes[i].capture(id,pose,model);
    }
    *///?}
    //? if >=1.21.11 {
    /** 创建覆盖画面的单个三角形，片元只对灯光范围内可见的实体表面叠色。 */
    private static GpuBuffer triangle(){
        var data=ByteBuffer.allocateDirect(36).order(ByteOrder.nativeOrder());
        for(float v:new float[]{-1,-1,0, 3,-1,0, -1,3,0})data.putFloat(v);
        return RenderSystem.getDevice().createBuffer(()->"S7 light volume",GpuBuffer.USAGE_VERTEX,data.flip());
    }

    /** 按网格各自的相对原点构造到灯光裁剪空间的变换，先双精度相减再写入显卡。 */
    private static com.mojang.blaze3d.buffers.GpuBufferSlice transform(Matrix4f light,Vec3 offset){
        var m=new Matrix4f(light).translate((float)offset.x,(float)offset.y,(float)offset.z);
        return RenderSystem.getDynamicUniforms().writeTransform(m,new Vector4f(1),new Vector3f(),new Matrix4f());
    }

    /** 清空并绘制单侧灯的深度图，地形和动态物体共用深度测试，近处表面自然遮住后方物体。 */
    private static void shadow(TextureTarget target,LampScene scene,float side,Vec3 center,Vec3 eye,float yaw,Vector3f lamp){
        var light=new Matrix4f(PROJECTION).translate(-side*lamp.x,-lamp.y,-lamp.z).rotateY((yaw-180)*Mth.DEG_TO_RAD);
        var terrain=transform(light,scene.blockOrigin().subtract(center));
        var actors=transform(light,eye.subtract(center));
        try(var pass=RenderSystem.getDevice().createCommandEncoder().createRenderPass(()->"S7 shadow",
                target.getColorTextureView(),OptionalInt.empty(),target.getDepthTextureView(),OptionalDouble.of(1))){
            pass.setPipeline(DEPTH);
            scene.blocks.draw(pass,terrain);
            scene.actors.draw(pass,actors);
        }
    }
    //?}
    /** 用同一帧的车位和航向生成双灯深度并立即合成。三辆车按顺序复用两张纹理，不写观察者的深度。 */
    static void draw(Matrix4f view,Vec3 eye,float t){
        collecting=false;
        //? if >=1.21.11 {
        IDS.clear();
        var target=Minecraft.getInstance().getMainRenderTarget();
        if(target.getDepthTextureView()==null||lit.isEmpty())return;
        if(triangle==null){
            triangle=triangle();
            left=new TextureTarget("S7 left",768,768,true);
            right=new TextureTarget("S7 right",768,768,true);
        }
        var sampler=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        //?} else {
        /*if(lit.isEmpty())return;
        *///?}
        for(int i=0;i<lit.size();i++){
            var c=lit.get(i);
            var center=c.getPosition(t);
            var rel=center.subtract(eye);
            float yaw=c.getViewYRot(t);
            var scene=scenes[i];
            scene.finish(eye,t);
            var lamp=new Vector3f(c.spec().lamp());
            //? if >=1.21.11 {
            shadow(left,scene,-1,center,eye,yaw,lamp);
            shadow(right,scene,1,center,eye,yaw,lamp);
            //?}
            var model=new Matrix4f(view).translate((float)rel.x,(float)rel.y,(float)rel.z)
                .rotateY((180-yaw)*Mth.DEG_TO_RAD);
            float daylight=c.level().getMaxLocalRawBrightness(c.blockPosition().above())/15f;
            var params=new Vector4f(c.controls.beam()==CarControls.HIGH?1:0,c.pose.steer(t)*.095f,1-.77f*daylight,0);
            //? if >=1.21.11 {
            var transform=RenderSystem.getDynamicUniforms().writeTransform(model,params,lamp,PROJECTION);
            try(var pass=RenderSystem.getDevice().createCommandEncoder().createRenderPass(()->"S7 road",target.getColorTextureView(),OptionalInt.empty())){
                RenderSystem.bindDefaultUniforms(pass);
                pass.setPipeline(PIPELINE);
                pass.setUniform("DynamicTransforms",transform);
                pass.bindTexture("SceneDepth",target.getDepthTextureView(),sampler);
                pass.bindTexture("LeftDepth",left.getDepthTextureView(),sampler);
                pass.bindTexture("RightDepth",right.getDepthTextureView(),sampler);
                pass.setVertexBuffer(0,triangle);
                pass.draw(0,3);
            }
            //?} else {
            /*LegacyLights.draw(scene,center,eye,yaw,lamp,PROJECTION,model,params);
            *///?}
        }
        lit.clear();
    }

    /** 图形设备关闭前释放共享的阴影纹理、三角形及三组网格，不保留世界对象。 */
    static void release(){
        collecting=false;
        lit.clear();
        //? if >=1.21.11 {
        if(triangle!=null){triangle.close();triangle=null;}
        if(left!=null){left.destroyBuffers();left=null;}
        if(right!=null){right.destroyBuffers();right=null;}
        //?} else {
        /*LegacyLights.release();
        *///?}
        for(var scene:scenes)if(scene!=null)scene.close();
        Arrays.fill(scenes,null);
    }
}
