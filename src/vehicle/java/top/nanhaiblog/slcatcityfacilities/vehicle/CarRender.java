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
    private static final RenderPipeline SOLID=pipeline("s7",true),GLASS=pipeline("s7_glass",false);
    private static final Identifier HALO=Identifier.fromNamespaceAndPath(Vehicles.ID,"core/s7_halo");
    private static final RenderPipeline GLOW=RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
        .withLocation(HALO).withVertexShader(HALO).withFragmentShader(HALO)
        .withBlend(com.mojang.blaze3d.pipeline.BlendFunction.LIGHTNING).withCull(false).withDepthWrite(false)
        .withVertexFormat(DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.TRIANGLES).build();
    private static final int STRIDE=VehicleRig.STRIDE,GLYPHS=STRIDE*3;
    private static final int ARROW=GLYPHS+13,LOW_SIGN=ARROW+1,HIGH_SIGN=ARROW+2,WINGS=HIGH_SIGN+1;
    private static final Map<VehicleSpec,Node[]> MODELS=new HashMap<>();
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
    /** 客户端退出时，在渲染设备销毁前释放共享三角网格、中控与道路灯光资源。 */
    @SubscribeEvent public static void release(net.neoforged.neoforge.client.event.lifecycle.ClientStoppingEvent event){
        DeckTexture.release();
        RoadLights.release();
        for(var nodes:MODELS.values())for(Node node:nodes)if(node!=null)for(GpuBuffer buffer:node.buffers)if(buffer!=null)buffer.close();
        MODELS.clear();
    }
    /** 校验包含门局部窗轴及灯组的网格标识，读取三档刚性节点和仪表字形，拒绝超限及不完整的数据。 */
    private static Node[] load(VehicleSpec spec){
        Node[] nodes=new Node[WINGS+3];
        try(var in=new DataInputStream(CarRender.class.getResourceAsStream(spec.path()))){
            boolean extended=spec.extended();
            if(in.readInt()!=(extended?VehicleRig.EXTENDED:VehicleRig.MAGIC))throw new IOException(spec.path());
            for(int i=0;i<WINGS;i++){
                if(!extended&&i<GLYPHS&&i%STRIDE>=31&&i%STRIDE<VehicleRig.PARTS)continue;
                var n=new Node(in.readFloat(),in.readFloat(),in.readFloat(),new GpuBuffer[6]);
                for(int k=0;k<3;k++){
                    int len=in.readInt();
                    if(len==0)continue;
                    if(len<0||len>8000000||len%16!=0)throw new IOException("Vehicle mesh length");
                    var buf=ByteBuffer.allocateDirect(len);
                    buf.put(in.readNBytes(len)).flip();
                    if(buf.remaining()!=len)throw new EOFException();
                    n.buffers[k]=RenderSystem.getDevice().createBuffer(()->"S7",GpuBuffer.USAGE_VERTEX,buf);
                    int size=in.readInt();
                    if(size<=0||size>8000000||size%12!=0)throw new IOException("Vehicle index length");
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
                nodes[WINGS+i-1]=new Node(0,spec.wing()[0],spec.wing()[1],buffers);
            }
            if(in.read()!=-1)throw new IOException("Unexpected vehicle mesh data");
            return nodes;
        }catch(IOException ex){
            for(Node n:nodes)if(n!=null)for(var buffer:n.buffers)if(buffer!=null)buffer.close();
            throw new UncheckedIOException(ex);
        }
    }
    /** 车体写完深度后按真实可见表面投射灯光，最后绘制不参与照明的部署虚影。 */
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
            draw(event.getModelViewMatrix(),rel,c.getViewYRot(t),c,null,false,t);
            if(state.outlineColor==0xffff2020)draw(event.getModelViewMatrix(),rel,c.getViewYRot(t),c,null,true,t);
        }
        RoadLights.draw(event.getModelViewMatrix(),eye,t);
        var preview=CarClient.preview();
        if(preview!=null){
            var pos=CarUse.placement(mc.player);
            if(pos!=null)draw(event.getModelViewMatrix(),pos.subtract(eye),mc.player.getYRot(),null,preview,false,t);
        }
    }
    /** 合批车壳之外单独提交灯窗、四轮、指针与字形，预留尾翼、五个读数槽和三个指示灯槽。 */
    private static final class Pose {
        final Node[] nodes;
        final Node[] parts=new Node[VehicleRig.PARTS+9];
        final Matrix4f[] matrices=new Matrix4f[parts.length];
        int dimTail=-1;
        final int[] lamp=new int[parts.length];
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

        /** 在高位数字窗两侧显示同相转向箭头，中间隔舱择一显示远近光。取自该帧车外灯快照，无需 HUD 或独立计时。 */
        void indicators(Matrix4f root,VehicleRig rig){
            if(rig.visible(VehicleRig.FRONT_L))add(ARROW,root).translate(-.537f,.815f,-.473f).scale(-1,1,1);
            if(rig.visible(VehicleRig.FRONT_R))add(ARROW,root).translate(-.275f,.815f,-.473f);
            if(rig.visible(VehicleRig.LOW))add(rig.visible(VehicleRig.HIGH)?HIGH_SIGN:LOW_SIGN,root).translate(-.384f,.842f,-.473f);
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

        /** 用实车或预览给出的尾翼级别装配车身，保留门轴和近处实体仪表。灯光开启时数字窗单位、转速刻度和指针一同点亮，关灯后恢复环境明暗。 */
        Pose(VehicleSpec spec,Matrix4f root,double distance,Car c,int aero,float t){
            nodes=MODELS.computeIfAbsent(spec,CarRender::load);
            int lod=distance>1600?2:distance>225?1:0;
            int base=lod*STRIDE;
            var rig=c==null?VehicleRig.parked(spec):VehicleRig.capture(c,t,false);
            boolean closed=rig.closed();
            add(base+(closed?VehicleRig.PARTS:0),root);
            if(!closed)for(int part:new int[]{1,2,4,8})rig.rotate(part,add(base+part,root));
            for(int side=0;side<2;side++){
                int door=side==0?3:7;
                Node hinge=nodes[base+door];
                var parent=closed?new Matrix4f(root).translate(hinge.x,hinge.y,hinge.z):rig.rotate(door,add(base+door,root));
                int glass=side==0?VehicleRig.WINDOW_L:VehicleRig.WINDOW_R;
                rig.rotate(glass,add(base+glass,parent));
                if(rig.visible(glass+1)){
                    lamp[count]=glass+1;
                    add(base+glass+1,parent);
                }
            }
            if(spec.extended())for(int side=0;side<2;side++){
                int door=VehicleRig.DOOR_BL+side,glass=VehicleRig.WINDOW_BL+side;
                Node hinge=nodes[base+door];
                var parent=closed?new Matrix4f(root).translate(hinge.x,hinge.y,hinge.z):rig.rotate(door,add(base+door,root));
                rig.rotate(glass,add(base+glass,parent));
            }
            for(int part=VehicleRig.DAY;part<=VehicleRig.MEDIA;part++){
                if(!rig.visible(part)||part==VehicleRig.MEDIA&&c==DeckClient.car)continue;
                if(rig.brightness(part)<1)dimTail=count;
                lamp[count]=part;
                if(rig.parent(part)==2){
                    Node hinge=nodes[base+2];
                    add(base+part,rig.rotate(2,new Matrix4f(root).translate(hinge.x,hinge.y,hinge.z)));
                }else add(base+part,root);
            }
            if(aero!=0)rig.rotate(2,add(WINGS+aero-1,root)).translate(0,0,spec.wing()[2]);
            boolean backlit=rig.visible(VehicleRig.LOW);
            if(lod==0){
                if(backlit)lamp[count]=VehicleRig.DIAL;
                add(base+VehicleRig.DIAL,root);
            }
            firstWheel=count;
            float k=c==null?0:Mth.clamp((Math.abs(c.speed())*72-18)/66,0,1);
            blur=k*k*(3-2*k)*.945f;
            for(int i=0;i<4;i++){
                int part=5+(i/2)*4+i%2;
                var m=rig.rotate(part,add(base+part,root));
                if(c!=null)m.rotateX(-c.pose.roll(i,t));
            }
            rig.rotate(11,add(base+11,root));
            add(base+12,root).rotateX(c==null?0:c.pose.lever(t));
            if(backlit)lamp[count]=VehicleRig.DIAL;
            add(base+13,root).rotateZ(c==null?0:-244*Mth.DEG_TO_RAD*CarPose.rpm(c));
            if(spec.extended()){
                if(backlit)lamp[count]=VehicleRig.DIAL;
                add(base+VehicleRig.SPEED,root).rotateZ(c==null?0:-Math.min(240,CarPose.kmh(c.speed()))*1.08f*Mth.DEG_TO_RAD);
                rig.rotate(VehicleRig.STALK,add(base+VehicleRig.STALK,root));
                if(c!=null&&distance<100){
                    for(int part=VehicleRig.ARROW_L;part<=VehicleRig.ARROW_R;part++)if(rig.visible(part)){
                        lamp[count]=part;add(base+part,root);
                    }
                    if(c.seat(0)>=0){
                        int speed=CarPose.kmh(c.speed()),digits=speed>=100?3:speed>=10?2:1;
                        for(int i=0;i<digits;i++,speed/=10)
                            add(GLYPHS+speed%10,root).translate(-.397f+((digits-1)*.5f-i)*.018f,.815f,-.589f).scale(.023f);
                    }
                }
            }else if(c!=null&&distance<100){
                indicators(root,rig);
                if(c.seat(0)>=0)instruments(root,c);
            }
        }
    }

    /** 给灯具第三层指定色温，夜间光晕更明显。制动和转向可以在不同发光面同时显示。 */
    private static Vector4f glow(int part,float gain){
        return switch(part){
            case VehicleRig.TAIL,VehicleRig.BRAKE,VehicleRig.CENTER -> new Vector4f(1,.028f,.04f,gain);
            case VehicleRig.LOW,VehicleRig.HIGH -> new Vector4f(.78f,.91f,1,gain*.56f);
            case VehicleRig.REVERSE -> new Vector4f(.78f,.91f,1,gain);
            default -> new Vector4f(1,.4f,.008f,gain);
        };
    }

    /** 传入灯罩朝向与两侧转向状态。打灯一侧减弱白色溢光，保留真实光芯，让琥珀色灯带清晰可见。 */
    private static Vector3f direction(int part,int flash){
        int facing=switch(part){
            case VehicleRig.LOW,VehicleRig.HIGH,VehicleRig.FRONT_L,VehicleRig.FRONT_R -> -1;
            case VehicleRig.REPEAT_L,VehicleRig.REPEAT_R -> 0;
            default -> 1;
        };
        if(part!=VehicleRig.LOW&&part!=VehicleRig.HIGH)return new Vector3f(facing,1,1);
        return new Vector3f(facing,(flash&1)!=0?.25f:1,(flash&2)!=0?.25f:1);
    }

    /** 实车与预览二选一提供车型、车漆和尾翼，先画车身与玻璃再画深度遮挡的光晕。虚影和回收轮廓不呈现光晕或私人中控。 */
    private static void draw(Matrix4f view,Vec3 pos,float yaw,Car car,CarClient.Preview preview,boolean outline,float t){
        VehicleSpec spec=car==null?preview.model():car.spec();
        int paint=car==null?preview.paint():car.paint();
        Tune kit=car!=null?car.tune():preview.saved()==null?Tune.STOCK:Tune.load(preview.saved().kit());
        var root=new Matrix4f(view).translate((float)pos.x,(float)pos.y,(float)pos.z).rotateY((180-yaw)*Mth.DEG_TO_RAD).scale(Car.SCALE);
        var target=outline?Minecraft.getInstance().levelRenderer.entityOutlineTarget():Minecraft.getInstance().getMainRenderTarget();
        if(target==null)return;
        Pose pose=new Pose(spec,root,pos.lengthSqr(),car,kit.part(Tune.AERO),t);
        int count=pose.count;
        int rgb=spec.rgb(paint);
        float ambient=car==null?1:.36f+.64f*car.level().getMaxLocalRawBrightness(car.blockPosition().above())/15f;
        Vector4f tint=new Vector4f((rgb>>16)/255f,((rgb>>8)&255)/255f,(rgb&255)/255f,1);
        int[] slots=new int[count*3];
        var pending=new ArrayList<net.minecraft.client.renderer.DynamicUniforms.Transform>(count*3);
        var zero=new Vector3f();
        var identity=new Matrix4f();
        for(int k=0;k<3;k++)for(int i=0;i<count;i++){
            if(pose.parts[i].buffers[k]==null)continue;
            if(pose.wheel(i)&&k==2&&pose.blur==0)continue;
            Matrix4f m=pose.matrices[i];
            Vector4f color=k==1?new Vector4f(tint):new Vector4f(1);
            if(i==pose.dimTail)color=new Vector4f(VehicleRig.TAIL_INTENSITY,VehicleRig.TAIL_INTENSITY,VehicleRig.TAIL_INTENSITY,1);
            if(pose.wheel(i)&&k!=0)color=new Vector4f(1,1,1,k==1?1-pose.blur:pose.blur);
            if(pose.lamp[i]==0&&i<pose.firstWheel+7)color.mul(ambient,ambient,ambient,1);
            if(k==2&&pose.lamp[i]!=0)color=glow(pose.lamp[i],(1.46f-ambient)*(i==pose.dimTail?.3f:1));
            if(i==pose.shiftLight)color=pose.rpm>=.8125f?new Vector4f(1,.13f,.16f,1):new Vector4f(.25f,.85f,1,1);
            if(car==null)color=new Vector4f(.13f,.65f,1,.32f);
            if(outline)color=new Vector4f(8,0,0,1);
            slots[k*count+i]=pending.size();
            var direction=k==2&&pose.lamp[i]!=0?direction(pose.lamp[i],car.controls.flash()):zero;
            pending.add(new net.minecraft.client.renderer.DynamicUniforms.Transform(m,color,direction,identity));
        }
        var transforms=RenderSystem.getDynamicUniforms().writeTransforms(pending.toArray(net.minecraft.client.renderer.DynamicUniforms.Transform[]::new));
        try(var pass=RenderSystem.getDevice().createCommandEncoder().createRenderPass(()->"S7",target.getColorTextureView(),OptionalInt.empty(),target.getDepthTextureView(),OptionalDouble.empty())){
            RenderSystem.bindDefaultUniforms(pass);
            for(int layer=0;layer<(outline||car==null?4:5);layer++){
                if(layer==2&&pose.blur==0)continue;
                int k=layer>=3?2:layer==1?0:1;
                pass.setPipeline(layer==4?GLOW:layer>=2||car==null?GLASS:SOLID);
                for(int i=0;i<count;i++){
                    if(k==2&&(pose.lamp[i]!=0)!=(layer==4))continue;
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
