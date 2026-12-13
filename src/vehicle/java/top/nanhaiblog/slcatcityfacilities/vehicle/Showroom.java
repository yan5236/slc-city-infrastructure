package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.awt.image.*;
import java.io.*;
import java.nio.*;
import java.util.*;
import java.util.concurrent.*;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 车机与改装器共用实车 R3 网格和投影。工作线程只读姿态快照，不持有实体或游戏世界。 */
final class Showroom {
    private static final int W=1440,H=720;
    private static final ExecutorService WORK=Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("S7 preview").factory());
    private static final List<Mesh> meshes=new ArrayList<>();
    private static final float[] depth=new float[W*H];
    private static CompletableFuture<BufferedImage> frame;
    private static BufferedImage shown;
    private record View(int paint,int wing,int azimuth,int elevation,R3Rig rig){}
    private static View last;
    private static final Mesh[] wings=new Mesh[4];
    private record Mesh(int part,int layer,ByteBuffer vertices,IntBuffer indices){}

    /** 中控沿用左前方镜头，读取实车尾翼、门窗、转向和当前发光层。 */
    static BufferedImage preview(Car car){
        return orbit(car,car.tune().part(Tune.AERO),53,17);
    }

    /** 按整张姿态快照去重。忙时只在前一帧完成后提交最新角度，避免拖动或闪灯使任务积压。 */
    static BufferedImage orbit(Car car,int wing,int azimuth,int elevation){
        var view=new View(car==null?0:car.paint(),wing,Math.floorMod(azimuth,360),elevation,R3Rig.capture(car,1,true));
        if(frame!=null&&frame.isDone()){shown=frame.join();frame=null;}
        if(frame==null&&!view.equals(last)){
            last=view;
            frame=CompletableFuture.supplyAsync(()->draw(view),WORK);
        }
        return shown;
    }

    private static final Matrix4f[] pivots=new Matrix4f[R3Rig.PARTS];
    /** 读取独立节点与仪表刻度，跳过轮辐模糊层、GPU 光晕和合批车壳，保存门板枢轴供两个子节点使用。 */
    private static void load(){
        try(var in=new DataInputStream(Showroom.class.getResourceAsStream("/assets/slcatcityfacilities/vehicle/s7.bin"))){
            if(in.readInt()!=R3Rig.MAGIC)throw new IOException("S7R4");
            for(int i=0;i<R3Rig.PARTS;i++){
                float x=in.readFloat(),y=in.readFloat(),z=in.readFloat();
                pivots[i]=new Matrix4f().translation(x,y,z);
                boolean wheel=i==5||i==6||i==9||i==10;
                for(int k=0;k<3;k++){
                    int n=in.readInt();
                    if(n==0)continue;
                    var vertices=ByteBuffer.wrap(in.readNBytes(n)).order(ByteOrder.LITTLE_ENDIAN);
                    var ids=ByteBuffer.wrap(in.readNBytes(in.readInt())).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();
                    if(k!=2||!wheel&&R3Rig.PARKED.visible(i))meshes.add(new Mesh(i,wheel?0:k,vertices,ids));
                }
            }
            for(int i=1;i<=3;i++){
                var wing=new Wing(i);
                wings[i]=new Mesh(2,0,wing.vertices,wing.indices.asIntBuffer());
            }
            meshes.sort(Comparator.comparingInt(Mesh::layer));
        }catch(IOException e){throw new UncheckedIOException(e);}
    }

    /** 车宽负轴为左舵。相机正对车头时主驾在画面右侧，横坐标与深度同时变换以保持正确遮挡。 */
    private static BufferedImage draw(View view){
        if(meshes.isEmpty())load();
        var image=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);
        int[] pixels=((DataBufferInt)image.getRaster().getDataBuffer()).getData();
        Arrays.fill(depth,-Float.MAX_VALUE);
        int paint=CarRender.COLORS[view.paint];
        var rig=view.rig;
        var matrices=new Matrix4f[R3Rig.PARTS];
        for(int i=0;i<matrices.length;i++){
            int parent=R3Rig.parent(i);
            var pivot=parent==0?new Matrix4f(pivots[i]):new Matrix4f(matrices[parent]).mul(pivots[i]);
            matrices[i]=rig.rotate(i,pivot);
        }
        float lift=rig.trunk();
        float zoom=1-.17f*lift;
        float a=(float)Math.toRadians(view.azimuth),e=(float)Math.toRadians(view.elevation);
        float sa=(float)Math.sin(a),ca=(float)Math.cos(a),se=(float)Math.sin(e),ce=(float)Math.cos(e);
        zoom*=Math.min(1,682/(273*(1.25f*ce+5f*se)));
        var parts=new ArrayList<>(meshes);
        if(view.wing>0)parts.addFirst(wings[view.wing]);
        var point=new Vector3f();
        for(var mesh:parts){
            int part=mesh.part;
            if(!rig.visible(part))continue;
            var matrix=matrices[part];
            float intensity=rig.brightness(part);
            var v=mesh.vertices;
            float[] coords=new float[v.limit()/4];
            for(int i=0;i<v.limit();i+=16){
                matrix.transformPosition(point.set(v.getFloat(i),v.getFloat(i+4),v.getFloat(i+8)));
                float x=point.x,y=point.y,z=point.z;
                float d=-x*sa-z*ca;
                int j=i/4;
                coords[j]=720+(-x*ca+z*sa)*273*zoom;
                coords[j+1]=358-((y-.61f)*ce-d*se)*273*zoom+lift*44;
                coords[j+2]=d*ce+y*se;
                int r=v.get(i+12)&255,g=v.get(i+13)&255,b=v.get(i+14)&255;
                if(mesh.layer==1){
                    int shine=Math.max(0,r-212);
                    r=Math.min(255,r*(paint>>16)/220+shine);
                    g=Math.min(255,g*(paint>>8&255)/220+shine);
                    b=Math.min(255,b*(paint&255)/220+shine);
                }
                coords[j+3]=(int)(r*intensity)*65536+(int)(g*intensity)*256+(int)(b*intensity);
            }
            var ids=mesh.indices;
            for(int i=0;i<ids.limit();i+=3){
                int first=ids.get(i);
                triangle(pixels,coords,first*4,ids.get(i+1)*4,ids.get(i+2)*4,mesh.layer==2?v.get(first*16+15)&255:255);
            }
        }
        return image;
    }

    /** 以重心坐标插值深度，按网格实际透明度混合玻璃和灯罩，避免灯罩盖住点亮的投射单元。 */
    private static void triangle(int[] pixels,float[] p,int a,int b,int c,int alpha){
        float ax=p[a],ay=p[a+1],bx=p[b],by=p[b+1],cx=p[c],cy=p[c+1];
        float area=(bx-ax)*(cy-ay)-(cx-ax)*(by-ay);
        if(Math.abs(area)<.001f)return;
        int rgb=(int)p[a+3],x0=Math.max(0,(int)Math.min(ax,Math.min(bx,cx))),x1=Math.min(W-1,(int)Math.max(ax,Math.max(bx,cx)));
        int y0=Math.max(0,(int)Math.min(ay,Math.min(by,cy))),y1=Math.min(H-1,(int)Math.max(ay,Math.max(by,cy)));
        for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++){
            float u=((x-ax)*(cy-ay)-(y-ay)*(cx-ax))/area;
            float v=((y-ay)*(bx-ax)-(x-ax)*(by-ay))/area;
            if(u<0||v<0||u+v>1)continue;
            float z=p[a+2]*(1-u-v)+p[b+2]*u+p[c+2]*v;
            int i=y*W+x;
            if(z<depth[i])continue;
            depth[i]=z;
            if(alpha==255)pixels[i]=0xff000000|rgb;
            else{
                int back=pixels[i],inverse=256-alpha;
                int rb=((rgb&0xff00ff)*alpha+(back&0xff00ff)*inverse)>>>8&0xff00ff;
                int g=((rgb&0xff00)*alpha+(back&0xff00)*inverse)>>>8&0xff00;
                pixels[i]=0xff000000|rb|g;
            }
        }
    }
}
