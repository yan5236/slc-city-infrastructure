package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.util.*;

/** 标准专用路径图案沿保存曲线平面弧长展开；渐变只用于明确类型，不影响普通线宽切换。 */
final class RoadSpecialLines {
    /** 专用图案不保存业务状态。 */
    private RoadSpecialLines() {}
    /** 返回特殊图案或 null 交给普通线带生成；自定义保留实际类型，宽度仍经值对象预算校验。 */
    static List<RoadRegionGeometry.Paint> build(RoadGraph.Segment segment) {
        String id=segment.style().id().replaceFirst("^custom_","");
        if(!id.startsWith("longitudinal_slow")&&!id.startsWith("variable_direction")&&!id.equals("road_warning_zigzag")&&!id.equals("no_parking_road")&&!id.equals("no_long_parking_road"))return null;
        var out=new ArrayList<RoadRegionGeometry.Paint>();var curve=segment.curve();var path=new Path(curve.samples());
        var band=segment.style().bands().get(0);double length=path.length();
        if(id.startsWith("longitudinal_slow")) {
            double period=(band.dash()+band.gap())/1000.0;
            for(double at=-segment.phase()%period;at<length;at+=period) {
                double width=band.width()/1000.0;
                if(id.contains("taper"))width*=1.0/3+2.0/3*Math.min(1,(segment.phase()+at)/30);
                double sign=id.endsWith("left")?-1:1,inner=sign*.05,outer=inner+sign*width;
                var local=List.of(new RoadVector(at,0,inner),new RoadVector(at+width,0,outer),new RoadVector(at+band.dash()/1000.0,0,outer),new RoadVector(at+band.dash()/1000.0-width,0,inner));
                local=RoadRegionGeometry.clip(RoadRegionGeometry.clip(local,1,0,0,true),1,0,length,false);
                if(local.size()>=3&&Math.abs(RoadPolygon.area(local))>=1e-6)out.add(new RoadRegionGeometry.Paint(local.stream().map(p->path.at(p.x(),p.z())).toList(),band.rgb()));
            }
            return List.copyOf(out);
        }
        if(id.equals("road_warning_zigzag")) {
            double height=1,step=height/Math.sqrt(3);int count=(int)Math.ceil(length/step);var previous=path.at(0,0);
            for(int i=1;i<=count;i++){double progress=Math.min(1,(length-(i-1)*step)/step);var next=path.at(Math.min(length,i*step),height*(i%2==0?1-progress:progress));out.add(strip(previous,next,band.width()/1000.0,band.rgb()));previous=next;}return List.copyOf(out);
        }
        if(id.startsWith("variable_direction")) {
            // 纵向主实线复用普通生成；齿线从其内边缘以 45 度延伸，节距一米。
            double side=id.endsWith("left")?-1:1,base=side*band.width()/2000.0;
            for(double at=-segment.phase()%1;at<length-.3;at+=1)if(at>=0)out.add(strip(path.at(at,base),path.at(at+.3,base+side*.3),.15,band.rgb()));
            return out;
        }
        if(id.equals("no_parking_road")||id.equals("no_long_parking_road")) {
            for(double at:new double[]{0,length})out.add(strip(path.at(at,-.075),path.at(at,.075),.05,band.rgb()));return out;
        }
        return null;
    }
    /** 判断专用图案是否叠加普通主线，其他专用图案使用自己的完整边界。 */
    static boolean withBase(String id){return id.contains("variable_direction")||id.contains("no_parking_road")||id.contains("no_long_parking_road");}
    /** 专用图案一次计算弧长索引，多个图块查找为对数时间，避免逐块复制和扫描整条曲线。 */
    private static final class Path {
        private final List<RoadVector> samples;private final double[] distances;
        /** 索引沿既有标准采样精度建立，不把参数 t 冒充米制距离。 */
        Path(List<RoadVector> samples){this.samples=samples;distances=new double[samples.size()];for(int i=1;i<samples.size();i++)distances[i]=distances[i-1]+samples.get(i-1).distance(samples.get(i));}
        /** 返回最后累计弧长，和普通虚线相位精度一致。 */
        double length(){return distances[distances.length-1];}
        /** 弧长查找后沿局部法线偏移，首尾越界截断，生成端部涂料不延长原路径。 */
        RoadVector at(double distance,double offset){double value=Math.max(0,Math.min(length(),distance));int index=Arrays.binarySearch(distances,value);index=index<0?-index-1:index;index=Math.max(1,Math.min(samples.size()-1,index));var a=samples.get(index-1);var b=samples.get(index);double d=a.distance(b);if(d<1e-9)throw new IllegalArgumentException("error.slcatcityfacilities.road_geometry");var p=a.lerp(b,(value-distances[index-1])/d);return p.add(-(b.z()-a.z())/d*offset,0,(b.x()-a.x())/d*offset);}
    }
    /** 两点定宽实画片只在专用图案中使用，方向退化时拒绝完整结果。 */
    private static RoadRegionGeometry.Paint strip(RoadVector a,RoadVector b,double width,int color) {
        double d=a.distance(b);if(d<1e-9)throw new IllegalArgumentException("error.slcatcityfacilities.road_geometry");double x=-(b.z()-a.z())/d*width/2,z=(b.x()-a.x())/d*width/2;
        return new RoadRegionGeometry.Paint(List.of(a.add(x,0,z),b.add(x,0,z),b.add(-x,0,-z),a.add(-x,0,-z)),color);
    }
}
