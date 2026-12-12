package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.awt.image.*;
import java.io.*;
import java.nio.*;
import java.util.*;
import java.util.concurrent.*;

/** 车机中的三维展车，复用实车 S7R3 网格和关节。仅在姿态或漆色变化时旁路光栅化，避免嵌套世界渲染。 */
final class Showroom {
    private static final int W=1440,H=720;
    private static final ExecutorService WORK=Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("S7 preview").factory());
    private static final List<Mesh> meshes=new ArrayList<>();
    private static final float[] depth=new float[W*H];
    private static CompletableFuture<BufferedImage> frame;
    private static BufferedImage shown;
    private static int last=-1;
    private record Mesh(int part,int layer,float x,float y,float z,ByteBuffer vertices,IntBuffer indices){}

    /** 对开度做八级量化，任务忙碌时只保留最近的请求；完成的图像仅由渲染线程接管。 */
    static BufferedImage preview(Car car){
        int pose=car.paint();
        for(int i=0;i<4;i++)pose|=Math.round(car.pose.panel(car,i,1)*8)<<(4+i*4);
        if(frame!=null&&frame.isDone()){shown=frame.join();frame=null;}
        if(frame==null&&pose!=last){
            int key=last=pose;
            frame=CompletableFuture.supplyAsync(()->draw(key),WORK);
        }
        return shown;
    }

    /** 读取最高精度的十四个独立节点；轮辐保留清晰层，跳过高速模糊层与合批车身。 */
    private static void load(){
        try(var in=new DataInputStream(Showroom.class.getResourceAsStream("/assets/slcatcityfacilities/vehicle/s7.bin"))){
            if(in.readInt()!=0x53375233)throw new IOException("S7R3");
            for(int i=0;i<14;i++){
                float x=in.readFloat(),y=in.readFloat(),z=in.readFloat();
                boolean wheel=i==5||i==6||i==9||i==10;
                for(int k=0;k<3;k++){
                    int n=in.readInt();
                    if(n==0)continue;
                    var vertices=ByteBuffer.wrap(in.readNBytes(n)).order(ByteOrder.LITTLE_ENDIAN);
                    var ids=ByteBuffer.wrap(in.readNBytes(in.readInt())).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();
                    if(!wheel||k!=2)meshes.add(new Mesh(i,wheel?0:k,x,y,z,vertices,ids));
                }
            }
            meshes.sort(Comparator.comparingInt(Mesh::layer));
        }catch(IOException e){throw new UncheckedIOException(e);}
    }

    /** 前后盖绕 X 轴、左右车门绕 Y 轴。尾盖抬起时围绕轮胎接地点拉远，给车速和挡位留出净空。 */
    private static BufferedImage draw(int key){
        if(meshes.isEmpty())load();
        var image=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);
        int[] pixels=((DataBufferInt)image.getRaster().getDataBuffer()).getData();
        Arrays.fill(depth,-Float.MAX_VALUE);
        int paint=CarRender.COLORS[key&15];
        float lift=((key>>16)&15)/8f;
        float zoom=1-.17f*lift;
        for(var mesh:meshes){
            int part=mesh.part;
            float angle=switch(part){
                case 1 -> ((key>>12)&15)*.977f/8;
                case 2 -> -((key>>16)&15)*1.134f/8;
                case 3 -> -((key>>4)&15)*1.1f/8;
                case 7 -> ((key>>8)&15)*1.1f/8;
                default -> 0;
            };
            float cos=(float)Math.cos(angle),sin=(float)Math.sin(angle);
            var v=mesh.vertices;
            float[] coords=new float[v.limit()/4];
            for(int i=0;i<v.limit();i+=16){
                float x=v.getFloat(i),y=v.getFloat(i+4),z=v.getFloat(i+8);
                if(part==1||part==2){float t=y*cos-z*sin;z=y*sin+z*cos;y=t;}
                if(part==3||part==7){float t=x*cos+z*sin;z=z*cos-x*sin;x=t;}
                x+=mesh.x;y+=mesh.y;z+=mesh.z;
                float d=x*.797f-z*.604f;
                int j=i/4;
                coords[j]=720+(x*.604f+z*.797f)*273*zoom;
                coords[j+1]=696-(136+(y*.954f-d*.30f)*273)*zoom;
                coords[j+2]=d*.954f+y*.30f;
                int r=v.get(i+12)&255,g=v.get(i+13)&255,b=v.get(i+14)&255;
                if(mesh.layer==1){
                    int shine=Math.max(0,r-212);
                    r=Math.min(255,r*(paint>>16)/220+shine);
                    g=Math.min(255,g*(paint>>8&255)/220+shine);
                    b=Math.min(255,b*(paint&255)/220+shine);
                }
                coords[j+3]=r*65536+g*256+b;
            }
            var ids=mesh.indices;
            for(int i=0;i<ids.limit();i+=3)triangle(pixels,coords,ids.get(i)*4,ids.get(i+1)*4,ids.get(i+2)*4,mesh.layer==2);
        }
        return image;
    }

    /** 以重心坐标插值深度，玻璃只与前方可见颜色混合；缓冲仅供串行后台工作线程使用。 */
    private static void triangle(int[] pixels,float[] p,int a,int b,int c,boolean glass){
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
            pixels[i]=glass?0xff000000|((rgb&0xfefefe)>>1)+((pixels[i]&0xfefefe)>>1):0xff000000|rgb;
        }
    }
}
