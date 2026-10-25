package top.nanhaiblog.slcatcityfacilities.client;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import top.nanhaiblog.slcatcityfacilities.roadsign.*;
import top.nanhaiblog.slcatcityfacilities.compat.Ids;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
//? if >=1.21.11 {
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
//?}

/** 原 Blockbench 网格与分层牌面共同渲染；所有牌面片段从整牌同一纹理取样。 */
//? if >=1.21.11 {
public final class SignRenderer implements BlockEntityRenderer<SignEntity,SignRenderer.State>{
//?} else {
/*public final class SignRenderer implements BlockEntityRenderer<SignEntity>{
*///?}
    private static final Map<String,List<Mesh>> MESHES=new LinkedHashMap<>(16,.75F,true);
    /** 已转换的独立材质网格，不持有实体或世界。 */
    private record Mesh(Identifier texture,float[] vertices){}
    /** 延迟渲染仅复制本帧状态，提交阶段不读取方块实体。 */
    //? if >=1.21.11 {
    public static final class State extends BlockEntityRenderState{
    //?} else {
    /*public static final class State{
    *///?}
        List<Mesh> meshes;Identifier texture;String board;int light;double rotation,pitch,width,height;Vec3 offset;
        float u0,v0,u1,v1;
    }
    /** 原生注册入口，无 ticker 或世界扫描。 */
    public SignRenderer(BlockEntityRendererProvider.Context context){}
    /** 每个可见部件获得独立帧快照。 */
    //? if >=1.21.11
    @Override
    public State createRenderState(){return new State();}
    /** 从同步文档取得版面；同牌按共同安装原点选择远近采样，共享纹理，UV 按逻辑格裁切，整牌远近档位不会逐块分裂。 */
    private static void extract(SignEntity sign,State s){
        String meshKey=sign.model()+"@"+sign.supportHeight;s.meshes=MESHES.computeIfAbsent(meshKey,key->load(sign.model(),sign.supportHeight));
        if(MESHES.size()>128)MESHES.remove(MESHES.keySet().iterator().next());s.rotation=180-sign.getBlockState().getValue(FacilityBlock.FACING).toYRot()-sign.yaw;
        s.pitch=sign.pitch;s.offset=sign.offset(sign.yaw);s.texture=null;
        String board=SignCatalog.board(sign.model());s.board=board;if(board.isEmpty())return;
        var player=net.minecraft.client.Minecraft.getInstance().player;var center=Vec3.atCenterOf(sign.origin);
        int maximum=SignTextures.resolution(player==null?0:center.distanceToSqr(player.getEyePosition()));
        String family=SignCatalog.family(sign.model());s.texture=SignTextures.get(sign.scene,family.isEmpty()?board:family+"_rectangle",maximum);
        var model=SignCatalog.MODELS.get(sign.model());s.width=model.get("width_m").getAsDouble();s.height=model.get("height_m").getAsDouble();
        s.u0=family.isEmpty()?0:(float)((sign.u-sign.minU)*512/sign.scene.get("width").getAsDouble());
        s.v0=family.isEmpty()?0:(float)((sign.v-sign.minV)*512/sign.scene.get("height").getAsDouble());
        s.u1=family.isEmpty()?1:(float)(s.u0+512/sign.scene.get("width").getAsDouble());
        s.v1=family.isEmpty()?1:(float)(s.v0+512/sign.scene.get("height").getAsDouble());
    }
    /** 新管线提取光照并冻结牌面纹理，普通标志不满亮发光。 */
    //? if >=1.21.11 {
    @Override public void extractRenderState(SignEntity sign,State s,float partialTick,Vec3 camera,ModelFeatureRenderer.CrumblingOverlay overlay){BlockEntityRenderer.super.extractRenderState(sign,s,partialTick,camera,overlay);extract(sign,s);s.light=s.lightCoords;}
    /** 延迟提交同一模型与牌面绘制函数。 */
    @Override public void submit(State s,PoseStack poses,SubmitNodeCollector collector,CameraRenderState camera){draw(s,poses,(stack,type,emit)->collector.submitCustomGeometry(stack,type,(pose,consumer)->emit.accept(pose,consumer)));}
    //?} else {
    /*/^* 旧管线立即提交同一份帧几何。 ^/
    @Override public void render(SignEntity sign,float partialTick,PoseStack poses,net.minecraft.client.renderer.MultiBufferSource buffers,int light,int overlay){State s=createRenderState();extract(sign,s);s.light=light;draw(s,poses,(stack,type,emit)->emit.accept(stack.last(),buffers.getBuffer(type)));}
    *///?}
    /** 提交金属背板及唯一动态正面；跳过模型自带正面，避免两个不同留白比例的牌面重叠。 */
    private static void draw(State s,PoseStack poses,SignalGeometrySink sink){
        poses.pushPose();poses.translate(.5+s.offset.x,s.offset.y,.5+s.offset.z);poses.mulPose(Axis.YP.rotationDegrees((float)s.rotation));poses.mulPose(Axis.XP.rotationDegrees((float)s.pitch));
        for(var mesh:s.meshes)if(s.texture==null||!mesh.texture.getPath().equals("textures/road_signs/"+s.board+".png"))sink.submitCustomGeometry(poses,type(mesh.texture),(pose,out)->{var a=mesh.vertices;for(int i=0;i<a.length;i+=8)vertex(pose,out,a[i],a[i+1],a[i+2],a[i+3],a[i+4],a[i+5],a[i+6],a[i+7],s.light);});
        if(s.texture!=null)sink.submitCustomGeometry(poses,type(s.texture),(pose,out)->{
            float w=(float)s.width/2,h=(float)s.height,z=-.006F;
            vertex(pose,out,w,h,z,s.u0,s.v0,0,0,-1,s.light);vertex(pose,out,w,0,z,s.u0,s.v1,0,0,-1,s.light);
            vertex(pose,out,-w,0,z,s.u1,s.v1,0,0,-1,s.light);vertex(pose,out,-w,h,z,s.u1,s.v0,0,0,-1,s.light);
        });poses.popPose();
    }
    /** 按目标选用有深度、环境光和透明裁切的实体材质。 */
    private static net.minecraft.client.renderer.rendertype.RenderType type(Identifier texture){
        //? if >=26.1 {
        /*return RenderTypes.entityCutout(texture);
        *///?} else if >=1.21.11 {
        return RenderTypes.entityCutoutNoCull(texture);
        //?} else {
        /*return net.minecraft.client.renderer.RenderType.entityCutoutNoCull(texture);
        *///?}
    }
    /** 顶点格式差异留在原生提交边界，不复制道路标牌算法。 */
    private static void vertex(PoseStack.Pose pose,VertexConsumer out,float x,float y,float z,float u,float v,float nx,float ny,float nz,int light){
        //? if >=1.21.1 {
        out.addVertex(pose,x,y,z).setColor(-1).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose,nx,ny,nz);
        //?} else {
        /*out.vertex(pose.pose(),x,y,z).color(-1).uv(u,v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(),nx,ny,nz).endVertex();
        *///?}
    }
    /** 加载米制网格；可调悬臂按部件角色改变长度与间距，保留管径、材质与正确法线，缓存最多 128 种型号/高度组合。 */
    private static List<Mesh> load(String model,double height){
        try(var stream=SignRenderer.class.getResourceAsStream("/assets/slcatcityfacilities/road_signs/meshes/"+model+".json")){
            if(stream==null)throw new IllegalStateException("Missing sign mesh: "+model);
            var array=JsonParser.parseReader(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonArray();var result=new ArrayList<Mesh>();
            for(var entry:array){var object=entry.getAsJsonObject();var values=object.getAsJsonArray("vertices");float[] vertices=new float[values.size()];for(int i=0;i<vertices.length;i++)vertices[i]=values.get(i).getAsFloat();
                if(SignCantilever.adjustable(model))vertices=SignCantilever.deform(vertices,object.has("part")?object.get("part").getAsString():"",height);
                result.add(new Mesh(Ids.of("slcatcityfacilities","textures/road_signs/"+object.get("texture").getAsString()),vertices));}return List.copyOf(result);
        }catch(java.io.IOException error){throw new IllegalStateException(error);}
    }
    /** 任意角度和跨格模型可超出原点格，由距离和准确包围盒控制可见性。 */
    @Override
    //? if >=1.21.11 {
    public boolean shouldRenderOffScreen(){return true;}
    //?} else {
    /*public boolean shouldRenderOffScreen(SignEntity sign){return true;}
    *///?}
    /** 默认百格道路观察范围，远处不加载额外区块。 */
    @Override public int getViewDistance(){return 128;}
    /** NeoForge 视锥范围采用旋转后的真实部件边界。 */
    //? if neoforge
    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(SignEntity sign){return sign.bounds(sign.yaw,sign.pitch);}
}
