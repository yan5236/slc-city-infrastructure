package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.util.*;

/** 将区域定义展开为裁切后的薄层多边形；凹形填充先三角化再裁带。 */
public final class RoadRegionGeometry {
    /** 多边形附带不透明涂料颜色，贴地与渲染不改变平面国标规格。 */
    public record Paint(List<RoadVector> vertices,int color) {
        /** 保存不可变顶点列表，避免渲染快照被后续编辑修改。 */
        public Paint {vertices=List.copyOf(vertices);}
    }
    /** 纯图案算法不保存服务端或客户端。 */
    private RoadRegionGeometry() {}
    /** 按已核对的基础区域预设生成轮廓和内部图案，并限制实际生成工作量。 */
    public static List<Paint> build(RoadRegion.Kind kind,List<RoadVector> outline) {
        return build(kind,outline,RoadRegion.Parameters.defaults(kind),List.of());
    }
    /** 从图取得轴参考点与参数，领域验证和网络预览必须共用同一图案展开入口。 */
    public static List<Paint> build(RoadRegion region,RoadGraph graph) {
        return build(region.kind(),region.outline(graph),region.parameters(),region.axis().stream().map(id->graph.point(id).position()).toList());
    }
    /** 按显式规格生成区域；V 型两侧以参考轴为公共起笔原点，不能以轮廓首边代替行车方向。 */
    public static List<Paint> build(RoadRegion.Kind kind,List<RoadVector> outline,RoadRegion.Parameters parameters,List<RoadVector> axis) {
        parameters.validate(kind);
        RoadPolygon.validate(outline);
        if(Math.abs(RoadPolygon.area(outline))>16384)throw invalid();
        int color=kind==RoadRegion.Kind.HATCH_YELLOW||kind==RoadRegion.Kind.V_HATCH_YELLOW?0xffd52a:0xffffff;
        var result=new ArrayList<Paint>();var a=outline.get(0);var b=outline.get(1);double length=a.distance(b);
        double ux=(b.x()-a.x())/length,uz=(b.z()-a.z())/length;
        if(kind.parking()) {
            for(int i=kind==RoadRegion.Kind.PARKING_OPEN?1:0;i<4;i++) {
                if(kind==RoadRegion.Kind.PARKING_DASHED||kind==RoadRegion.Kind.PARKING_TIMED)result.addAll(dashed(outline.get(i),outline.get((i+1)%4),parameters.width(),kind==RoadRegion.Kind.PARKING_TIMED?1000:500,kind==RoadRegion.Kind.PARKING_TIMED?600:250));
                else result.add(new Paint(strip(outline.get(i),outline.get((i+1)%4),parameters.width()/1000.0),color));
            }
        } else if(kind==RoadRegion.Kind.BICYCLE_CROSSWALK) {
            result.addAll(dashed(outline.get(0),outline.get(1),parameters.width(),1000,1000));result.addAll(dashed(outline.get(3),outline.get(2),parameters.width(),1000,1000));
        } else if(kind==RoadRegion.Kind.CROSSWALK) {
            var d=outline.get(3);double w=a.distance(d);
            stripes(result,outline,-(d.z()-a.z())/w,(d.x()-a.x())/w,parameters.width()/1000.0,parameters.gap()/1000.0,color);
        } else {
            double border=parameters.border()/1000.0;
            for(int i=0;i<outline.size();i++)result.add(new Paint(strip(outline.get(i),outline.get((i+1)%outline.size()),border),color));
            if(kind==RoadRegion.Kind.GRID_CROSS){
                result.add(new Paint(strip(outline.get(0),outline.get(2),parameters.width()/1000.0),color));
                result.add(new Paint(strip(outline.get(1),outline.get(3),parameters.width()/1000.0),color));
            } else if(kind.chevron()) {
                if(axis.size()!=2||axis.get(0).distance(axis.get(1))<.001)throw invalid();
                var origin=axis.get(0);var direction=axis.get(1);double d=origin.distance(direction);
                double dx=(direction.x()-origin.x())/d,dz=(direction.z()-origin.z())/d,nx=-dz,nz=dx,root=Math.sqrt(2);
                for(int side:new int[]{-1,1}) {
                    var half=new ArrayList<Paint>();
                    stripes(half,outline,(dx-side*nx)/root,(dz-side*nz)/root,parameters.width()/1000.0,parameters.gap()/1000.0,color,origin);
                    for(var paint:half) {
                        var cut=clip(paint.vertices(),nx*side,nz*side,(origin.x()*nx+origin.z()*nz)*side,true);
                        if(cut.size()>=3&&Math.abs(RoadPolygon.area(cut))>1e-9)result.add(new Paint(cut,color));
                    }
                }
            } else {
                double root=Math.sqrt(2),nx=(ux-uz)/root,nz=(uz+ux)/root;
                stripes(result,outline,nx,nz,parameters.width()/1000.0,parameters.gap()/1000.0,color);
                if(kind==RoadRegion.Kind.GRID)stripes(result,outline,(ux+uz)/root,(uz-ux)/root,parameters.width()/1000.0,parameters.gap()/1000.0,color);
            }
        }
        if(result.size()>32768)throw invalid();return List.copyOf(result);
    }
    /** 专用区域虚边复用同一精确虚线生成，稳定从边首点起笔，颜色始终白色。 */
    private static List<Paint> dashed(RoadVector a,RoadVector b,int width,int dash,int gap) {
        var style=new RoadStyle("region_border",List.of(new RoadStyle.Band(width,0,dash,gap,0xffffff)),false,"区域边界");
        return RoadPaint.segment(new RoadGraph.Segment(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),RoadCurve.line(a,b),style,0,0));
    }
    /** 平行条带从区域首点稳定起笔，先裁切每个凹形三角片，不填入轮廓凹口。 */
    private static void stripes(List<Paint> out,List<RoadVector> outline,double nx,double nz,double width,double gap,int color) {
        stripes(out,outline,nx,nz,width,gap,color,outline.get(0));
    }
    /** 显式原点使两侧 V 形条带相位一致；实际裁切仍逐个凹形三角片进行。 */
    private static void stripes(List<Paint> out,List<RoadVector> outline,double nx,double nz,double width,double gap,int color,RoadVector origin) {
        double offset=origin.x()*nx+origin.z()*nz;
        double min=outline.stream().mapToDouble(p->p.x()*nx+p.z()*nz-offset).min().orElseThrow();
        double max=outline.stream().mapToDouble(p->p.x()*nx+p.z()*nz-offset).max().orElseThrow();
        if(max-min>512)throw invalid();double period=width+gap;
        var triangles=RoadPolygon.triangles(outline);
        for(double begin=Math.floor(min/period)*period;begin<max;begin+=period)for(var triangle:triangles) {
            var cut=clip(clip(triangle,nx,nz,offset+begin,true),nx,nz,offset+begin+width,false);
            if(cut.size()>=3&&Math.abs(RoadPolygon.area(cut))>1e-8)out.add(new Paint(cut,color));
        }
    }
    /** Sutherland–Hodgman 半平面裁切，仅对已三角化凸片使用。 */
    public static List<RoadVector> clip(List<RoadVector> input,double nx,double nz,double bound,boolean greater) {
        var output=new ArrayList<RoadVector>();if(input.isEmpty())return output;
        var previous=input.get(input.size()-1);double pd=(previous.x()*nx+previous.z()*nz-bound)*(greater?1:-1);
        for(var current:input){
            double cd=(current.x()*nx+current.z()*nz-bound)*(greater?1:-1);
            if((cd>=0)!=(pd>=0))output.add(previous.lerp(current,pd/(pd-cd)));
            if(cd>=0)output.add(current);
            previous=current;pd=cd;
        }
        for(int i=output.size()-1;i>=0&&output.size()>1;i--)if(output.get(i).distance(output.get((i+1)%output.size()))<1e-9)output.remove(i);
        return output;
    }
    /** 沿两点生成定宽线带，用于独立区域边框与简化网状线对角。 */
    private static List<RoadVector> strip(RoadVector a,RoadVector b,double width) {
        double d=a.distance(b);if(d<1e-6)throw invalid();double x=-(b.z()-a.z())/d*width/2,z=(b.x()-a.x())/d*width/2;
        return List.of(a.add(x,0,z),a.add(-x,0,-z),b.add(-x,0,-z),b.add(x,0,z));
    }
    /** 超限或退化图案整次拒绝，不返回截断区域。 */
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("error.slcatcityfacilities.road_geometry");}
}
