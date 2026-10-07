package top.nanhaiblog.slcatcityfacilities.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import java.util.function.ToDoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import top.nanhaiblog.slcatcityfacilities.compat.Ids;
import top.nanhaiblog.slcatcityfacilities.roadmarking.*;
//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderType;
//?} else {
/*import net.minecraft.client.renderer.RenderType;
*///?}

/** 原生字体四边形按原层细分贴地，保留图集 UV；字体选择、文本及地形变化才重建缓存。 */
final class RoadTextMesh {
    /** 实际贴地顶点保存图集坐标，绘制阶段不访问字体或世界。 */
    record Vertex(RoadVector position,float u,float v) {}
    /** 一次提取帧的不可变材质与四边形，字体图集由原生资源系统持有。 */
    record Quad(RenderType material,List<Vertex> vertices,int color) {
        /** 复制顶点，防止布局临时集合进入延迟绘制。 */
        Quad {vertices=List.copyOf(vertices);}
    }
    /** 静态字形映射工具不保存服务器状态。 */
    private RoadTextMesh() {}
    /** 从原生字体取得每字四边形，再将米制字框映射到实际踏面与立面；工作量超过预算整次拒绝。 */
    static List<Quad> build(RoadText text,RoadVector anchor,RoadVector direction,ToDoubleFunction<RoadVector> surface) {
        var font=Minecraft.getInstance().font;var settings=text.settings();double distance=anchor.distance(direction);
        if(distance<.001)throw new IllegalArgumentException("Invalid road text direction");
        double dx=(direction.x()-anchor.x())/distance,dz=(direction.z()-anchor.z())/distance,slope=(direction.y()-anchor.y())/distance;
        int[] characters=text.content().codePoints().toArray();double width=settings.width()/1000.0,height=settings.height()/1000.0,gap=settings.gap()/1000.0;
        if(text.kind()==RoadText.Kind.SPEED_SIGN){width=width*.65/characters.length;height*=.5;gap=0;}
        double totalWidth=settings.vertical()?width:width*characters.length,totalHeight=settings.vertical()?height*characters.length+gap*(characters.length-1):height;
        var result=new ArrayList<Quad>();
        for(int index=0;index<characters.length;index++) {
            var captures=new LinkedHashMap<RenderType,RoadFontCapture>();
            var style=Style.EMPTY;
            if(settings.font()==RoadText.Font.NOTO) {
                //? if >=1.21.11 {
                style=style.withFont(new net.minecraft.network.chat.FontDescription.Resource(Ids.of("slcatcityfacilities","noto")));
                //?} else {
                /*style=style.withFont(Ids.of("slcatcityfacilities","noto"));
                *///?}
            }
            var character=Component.literal(new String(Character.toChars(characters[index]))).withStyle(style);
            font.drawInBatch(character,0,0,0xffffffff,false,new Matrix4f(),material->captures.computeIfAbsent(material,ignored->new RoadFontCapture()),Font.DisplayMode.NORMAL,0,0xf000f0);
            var quads=new LinkedHashMap<RenderType,List<RoadFontCapture.Vertex>>();
            for(var entry:captures.entrySet())quads.put(entry.getKey(),entry.getValue().finish());
            var all=quads.values().stream().flatMap(Collection::stream).toList();if(all.isEmpty())continue;
            double minX=all.stream().mapToDouble(RoadFontCapture.Vertex::x).min().orElseThrow(),maxX=all.stream().mapToDouble(RoadFontCapture.Vertex::x).max().orElseThrow();
            double minY=all.stream().mapToDouble(RoadFontCapture.Vertex::y).min().orElseThrow(),maxY=all.stream().mapToDouble(RoadFontCapture.Vertex::y).max().orElseThrow();
            if(maxX-minX<1e-6||maxY-minY<1e-6)continue;
            double left=settings.vertical()?-width/2:-totalWidth/2+index*width;
            double top=settings.vertical()?totalHeight/2-height-index*(height+gap):-height/2;
            for(var entry:quads.entrySet())for(int i=0;i<entry.getValue().size();i+=4) {
                var original=entry.getValue().subList(i,i+4);var polygon=new ArrayList<RoadVector>();
                for(var vertex:original)polygon.add(RoadText.transform(anchor,dx,dz,left+(vertex.x()-minX)/(maxX-minX)*width,top+(vertex.y()-minY)/(maxY-minY)*height,slope));
                for(var face:RoadSurface.map(polygon,surface,(upper,lower)->RoadGround.canWrap(Minecraft.getInstance().level,upper,lower))) {
                    var vertices=new ArrayList<Vertex>();
                    for(var actual:face.vertices()) {
                        var p=text.kind()==RoadText.Kind.SPEED_SIGN?actual.add(0,.001,0):actual;
                        double localX=(p.z()-anchor.z())*dx-(p.x()-anchor.x())*dz,localZ=-(p.x()-anchor.x())*dx-(p.z()-anchor.z())*dz;
                        double pixelX=minX+(localX-left)/width*(maxX-minX),pixelY=minY+(localZ-top)/height*(maxY-minY);
                        var a=original.get(0);var xEdge=original.stream().filter(v->Math.abs(v.x()-a.x())>1e-5&&Math.abs(v.y()-a.y())<1e-5).findFirst().orElseThrow();
                        var yEdge=original.stream().filter(v->Math.abs(v.y()-a.y())>1e-5&&Math.abs(v.x()-a.x())<1e-5).findFirst().orElseThrow();
                        float u=(float)(a.u()+(pixelX-a.x())/(xEdge.x()-a.x())*(xEdge.u()-a.u()));
                        float v=(float)(a.v()+(pixelY-a.y())/(yEdge.y()-a.y())*(yEdge.v()-a.v()));vertices.add(new Vertex(p,u,v));
                    }
                    for(int t=1;t+1<vertices.size();t++)result.add(new Quad(entry.getKey(),List.of(vertices.get(0),vertices.get(t),vertices.get(t+1),vertices.get(t+1)),settings.color()));
                }
                if(result.size()>262144)throw new IllegalArgumentException("Road font mesh budget exceeded");
            }
        }
        return List.copyOf(result);
    }
    /** 提交已提取的世界顶点，双精度减相机后再转浮点；不在现代绘制阶段查询字体和地形。 */
    static void render(List<Quad> quads,PoseStack poses,MultiBufferSource.BufferSource buffers,Vec3 camera) {
        var materials=new LinkedHashSet<RenderType>();
        for(var quad:quads) {
            var out=buffers.getBuffer(quad.material());materials.add(quad.material());
            for(var vertex:quad.vertices()) {
                var p=vertex.position();
                //? if >=1.21.1 {
                out.addVertex(poses.last().pose(),(float)(p.x()-camera.x),(float)(p.y()-camera.y),(float)(p.z()-camera.z)).setColor(0xff000000|quad.color())
                        .setUv(vertex.u(),vertex.v()).setLight(0xf000f0);
                //?} else {
                /*out.vertex(poses.last().pose(),(float)(p.x()-camera.x),(float)(p.y()-camera.y),(float)(p.z()-camera.z)).color(0xff000000|quad.color())
                        .uv(vertex.u(),vertex.v()).uv2(0xf000f0).endVertex();
                *///?}
            }
        }
        for(var material:materials)buffers.endBatch(material);
    }
}
