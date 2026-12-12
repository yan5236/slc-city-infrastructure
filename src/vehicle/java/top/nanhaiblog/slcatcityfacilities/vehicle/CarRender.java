package top.nanhaiblog.slcatcityfacilities.vehicle;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.*;
import com.mojang.blaze3d.vertex.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** 模型只上传一次，后续按刚性节点更新矩阵，玻璃在实体表面之后绘制。 */
@EventBusSubscriber(modid=Vehicles.ID,value=Dist.CLIENT)
public final class CarRender extends EntityRenderer<Car,CarRender.State> {
    static final int[] COLORS={0xff5710,0x2664dc,0xe7ebef,0x00af90,0x373941,0xb21134};
    private static final RenderPipeline SOLID=pipeline("s7",true),GLASS=pipeline("s7_glass",false);
    private static final int STRIDE=15,GLYPHS=STRIDE*3;
    private static final Node[] nodes=new Node[GLYPHS+16];
    private record Node(float x,float y,float z,GpuBuffer[] buffers){}
    /** 向原生渲染分派器提供阴影和可见性，实际三角形由共享缓冲绘制。 */
    public CarRender(EntityRendererProvider.Context context){super(context);shadowRadius=1.55f;}
    /** 原生状态仅承载位置和阴影。 */
    public State createRenderState(){return new State();}
    /** 将可见车辆绑定到单帧状态，复用原版视锥和区块遮挡筛选。 */
    static final class State extends EntityRenderState { Car car; }
    /** 只让准心命中的车辆激活原版发光轮廓后处理。 */
    @Override public void extractRenderState(Car car,State state,float partial){
        super.extractRenderState(car,state,partial);
        state.car=car;
        var p=Minecraft.getInstance().player;
        if(p!=null&&p.getMainHandItem().is(Vehicles.REMOVE.get())){
            var hit=CarUse.target(p);
            if(hit!=null&&hit.car()==car)state.outlineColor=0xffff2020;
        }
    }
    /** 客户端初始化时绑定本版本的车辆类型。 */
    @SubscribeEvent public static void bind(EntityRenderersEvent.RegisterRenderers event){
        event.registerEntityRenderer(Vehicles.CAR.get(),CarRender::new);
    }
    /** 采用位置颜色着色器并切换深度写入，避免透明玻璃挡住乘员。 */
    private static RenderPipeline pipeline(String key,boolean depth){
        var builder=RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(Vehicles.ID,key)).withCull(false).withDepthWrite(depth)
            .withVertexFormat(DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.TRIANGLES);
        if(depth)builder.withoutBlend();
        return builder.build();
    }
    /** 客户端退出时，在渲染设备销毁前释放共享顶点和索引缓冲。 */
    @SubscribeEvent public static void release(net.neoforged.neoforge.client.event.lifecycle.ClientStoppingEvent event){
        DeckTexture.release();
        for(Node node:nodes)if(node!=null)for(GpuBuffer buffer:node.buffers)if(buffer!=null)buffer.close();
        Arrays.fill(nodes,null);
    }
    /** 校验包含独立轮辐的网格标识，读取三档刚性节点和仪表字形，拒绝超限及不完整的数据。 */
    private static void load(){
        try(var in=new DataInputStream(CarRender.class.getResourceAsStream("/assets/slcatcityfacilities/vehicle/s7.bin"))){
            if(in.readInt()!=0x53375233)throw new IOException("S7R3 mesh required");
            for(int i=0;i<GLYPHS+13;i++){
                var n=new Node(in.readFloat(),in.readFloat(),in.readFloat(),new GpuBuffer[6]);
                for(int k=0;k<3;k++){
                    int len=in.readInt();
                    if(len==0)continue;
                    if(len<0||len>8000000||len%16!=0)throw new IOException("S7 mesh length");
                    var buf=ByteBuffer.allocateDirect(len);
                    buf.put(in.readNBytes(len)).flip();
                    if(buf.remaining()!=len)throw new EOFException();
                    n.buffers[k]=RenderSystem.getDevice().createBuffer(()->"S7",GpuBuffer.USAGE_VERTEX,buf);
                    int size=in.readInt();
                    if(size<=0||size>8000000||size%12!=0)throw new IOException("S7 index length");
                    ByteBuffer indices=ByteBuffer.allocateDirect(size);
                    indices.put(in.readNBytes(size)).flip();
                    if(indices.remaining()!=size)throw new EOFException();
                    n.buffers[k+3]=RenderSystem.getDevice().createBuffer(()->"S7 indices",GpuBuffer.USAGE_INDEX,indices);
                }
                nodes[i]=n;
            }
            for(int i=1;i<=3;i++){
                var wing=new Wing(i);
                var buffers=new GpuBuffer[6];
                buffers[0]=RenderSystem.getDevice().createBuffer(()->"S7 aero",GpuBuffer.USAGE_VERTEX,wing.vertices);
                buffers[3]=RenderSystem.getDevice().createBuffer(()->"S7 aero indices",GpuBuffer.USAGE_INDEX,wing.indices);
                nodes[GLYPHS+12+i]=new Node(0,.901f,1.372f,buffers);
            }
            if(in.read()!=-1)throw new IOException("S7 unexpected mesh data");
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    /** 将同一帧的插值进度传给车身和所有活动节点，部署时追加一辆半透明预览。 */
    @SubscribeEvent public static void render(RenderLevelStageEvent.AfterEntities event){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null)return;
        var camera=mc.gameRenderer.getMainCamera();
        Vec3 eye=camera.position();
        float t=camera.getPartialTickTime();
        for(var renderState:event.getLevelRenderState().entityRenderStates){
            if(!(renderState instanceof State state)||state.distanceToCameraSq>9216)continue;
            Car c=state.car;
            Vec3 rel=c.getPosition(t).subtract(eye);
            draw(event.getModelViewMatrix(),rel,c.getViewYRot(t),c,c.paint(),false,t);
            if(state.outlineColor==0xffff2020)draw(event.getModelViewMatrix(),rel,c.getViewYRot(t),c,c.paint(),true,t);
        }
        if(CarClient.paint>=0){
            var pos=CarUse.placement(mc.player);
            if(pos!=null)draw(event.getModelViewMatrix(),pos.subtract(eye),mc.player.getYRot(),null,CarClient.paint,false,t);
        }
    }
    /** 汇总本帧需要提交的关节与字形；车身合批始终排除车轮、方向盘、挡杆和转速指针。 */
    private static final class Pose {
        final Node[] parts=new Node[20];
        final Matrix4f[] matrices=new Matrix4f[20];
        int shiftLight=-1;
        float rpm;
        int count;
        final int firstWheel;
        final float blur;

        /** 判断该绘制槽是否属于四只车轮，轮辐使用独立于漆面的颜色。 */
        boolean wheel(int i){return i>=firstWheel&&i<firstWheel+4;}

        /** 按车身坐标定位节点，返回其独立矩阵供调用方叠加相对旋转。 */
        Matrix4f add(int index,Matrix4f root){
            Node node=parts[count]=nodes[index];
            return matrices[count++]=new Matrix4f(root).translate(node.x,node.y,node.z);
        }

        /** 将速度、挡位和随转速伸长的灯带置于高位仪表窗，转向时轮圈不会遮挡数字。 */
        void instruments(Matrix4f root,Car c){
            int speed=CarPose.kmh(c.speed()),gear=c.tune().gear(c.speed());
            int digits=speed>=100?3:speed>=10?2:1;
            for(int i=0;i<digits;i++){
                float x=-.494f+((digits-1)*.5f-i)*.027f;
                add(GLYPHS+speed%10,root).translate(x,.841f,-.473f).scale(.034f);
                speed/=10;
            }
            add(GLYPHS+(gear<0?10:gear==0?11:gear),root).translate(-.34f,.841f,-.473f).scale(.034f);
            shiftLight=count;
            rpm=CarPose.rpm(c);
            add(GLYPHS+12,root).translate(-.525f,.8665f,-.473f).scale(.238f*rpm,.005f,1);
        }

        /** 按实车或部署选择附加尾翼。距离只决定网格精度，四个车轮在开关门、熄火与距离切换时沿用同一组独立轮角。 */
        Pose(Matrix4f root,double distance,Car c,float t){
            int lod=distance>1600?2:distance>225?1:0;
            int base=lod*STRIDE;
            float turn=c==null?0:c.pose.steer(t);
            boolean closed=turn==0;
            if(c!=null)for(int i=0;i<4;i++)closed&=c.pose.panel(c,i,t)==0;
            if(closed)add(base+14,root);
            else{
                add(base,root);
                add(base+1,root).rotateX(c.pose.panel(c,2,t)*.977f);
                add(base+2,root).rotateX(-c.pose.panel(c,3,t)*1.134f);
                add(base+3,root).rotateY(-c.pose.panel(c,0,t)*1.1f);
                add(base+7,root).rotateY(c.pose.panel(c,1,t)*1.1f);
                add(base+4,root).rotateY(-turn*.401f);
                add(base+8,root).rotateY(-turn*.401f);
            }
            Tune kit=c!=null?c.tune():CarClient.selected==null?Tune.STOCK:Tune.load(CarClient.selected.kit());
            int aero=kit.part(Tune.AERO);
            if(aero!=0)add(GLYPHS+12+aero,root).rotateX(c==null?0:-c.pose.panel(c,3,t)*1.134f);
            firstWheel=count;
            float k=c==null?0:Mth.clamp((Math.abs(c.speed())*72-18)/66,0,1);
            blur=k*k*(3-2*k)*.945f;
            for(int i=0;i<4;i++){
                var m=add(base+5+(i/2)*4+i%2,root);
                if(i%2==0)m.rotateY(-turn*.401f);
                if(c!=null)m.rotateX(-c.pose.roll(i,t));
            }
            // 转向轴指向驾驶员并向上倾斜 21°，与源工程的转向柱共轴。
            add(base+11,root).rotate(-turn*135*Mth.DEG_TO_RAD,0,.35836795f,.93358043f);
            add(base+12,root).rotateX(c==null?0:c.pose.lever(t));
            add(base+13,root).rotateZ(c==null?0:-244*Mth.DEG_TO_RAD*CarPose.rpm(c));
            if(c!=null&&c.seat(0)>=0&&distance<100)instruments(root,c);
        }
    }

    /** 先画实体、轮辐和玻璃，再把座舱屏贴到本车中控，描边和预览不显示中控内容。 */
    private static void draw(Matrix4f view,Vec3 pos,float yaw,Car car,int paint,boolean outline,float t){
        if(nodes[0]==null)load();
        var root=new Matrix4f(view).translate((float)pos.x,(float)pos.y,(float)pos.z).rotateY((180-yaw)*Mth.DEG_TO_RAD).scale(Car.SCALE);
        var target=outline?Minecraft.getInstance().levelRenderer.entityOutlineTarget():Minecraft.getInstance().getMainRenderTarget();
        if(target==null)return;
        Pose pose=new Pose(root,pos.lengthSqr(),car,t);
        int count=pose.count;
        int rgb=COLORS[paint];
        Vector4f tint=new Vector4f((rgb>>16)/255f,((rgb>>8)&255)/255f,(rgb&255)/255f,1);
        int[] slots=new int[count*3];
        var pending=new ArrayList<net.minecraft.client.renderer.DynamicUniforms.Transform>(count*3);
        var zero=new Vector3f();
        var identity=new Matrix4f();
        for(int k=0;k<3;k++)for(int i=0;i<count;i++){
            if(pose.parts[i].buffers[k]==null)continue;
            if(pose.wheel(i)&&k==2&&pose.blur==0)continue;
            Matrix4f m=pose.matrices[i];
            Vector4f color=k==1?tint:new Vector4f(1);
            if(pose.wheel(i)&&k!=0)color=new Vector4f(1,1,1,k==1?1-pose.blur:pose.blur);
            if(i==pose.shiftLight)color=pose.rpm>=.8125f?new Vector4f(1,.13f,.16f,1):new Vector4f(.25f,.85f,1,1);
            if(car==null)color=new Vector4f(.13f,.65f,1,.32f);
            if(outline)color=new Vector4f(8,0,0,1);
            slots[k*count+i]=pending.size();
            pending.add(new net.minecraft.client.renderer.DynamicUniforms.Transform(m,color,zero,identity));
        }
        var transforms=RenderSystem.getDynamicUniforms().writeTransforms(pending.toArray(net.minecraft.client.renderer.DynamicUniforms.Transform[]::new));
        try(var pass=RenderSystem.getDevice().createCommandEncoder().createRenderPass(()->"S7",target.getColorTextureView(),OptionalInt.empty(),target.getDepthTextureView(),OptionalDouble.empty())){
            RenderSystem.bindDefaultUniforms(pass);
            for(int layer=0;layer<4;layer++){
                if(layer==2&&pose.blur==0)continue;
                int k=layer==3?2:layer==1?0:1;
                pass.setPipeline(layer>=2||car==null?GLASS:SOLID);
                for(int i=0;i<count;i++){
                    boolean spinning=pose.wheel(i)&&pose.blur>0;
                    if(k==1&&spinning!=(layer==2))continue;
                    if(k==2&&pose.wheel(i)&&!spinning)continue;
                    var buf=pose.parts[i].buffers[k];
                    if(buf==null)continue;
                    pass.setUniform("DynamicTransforms",transforms[slots[k*count+i]]);
                    pass.setVertexBuffer(0,buf);
                    var indices=pose.parts[i].buffers[k+3];
                    pass.setIndexBuffer(indices,VertexFormat.IndexType.INT);
                    pass.drawIndexed(0,0,(int)indices.size()/4,1);
                }
            }
        }
        if(!outline)DeckTexture.draw(root,car);
    }
}
