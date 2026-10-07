package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.util.*;

/** 导流轮廓局部圆滑；点引用保留，生成边界与填充、遮盖共用，平滑自交整体拒绝。 */
public final class RoadContour {
    /** 纯几何工具无需实例。 */
    private RoadContour() {}
    /** 每个已选圆滑角取相邻边五分之一作过渡，二次曲线固定四段，预算不随帧率或曲率增长。 */
    public static List<RoadVector> outline(List<UUID> refs,Set<UUID> smooth,RoadGraph graph) {
        var points=refs.stream().map(id->graph.point(id).position()).toList();RoadPolygon.validate(points);
        if(smooth.isEmpty())return points;var result=new ArrayList<RoadVector>();
        for(int i=0;i<points.size();i++) {
            var current=points.get(i);
            if(!smooth.contains(refs.get(i))){result.add(current);continue;}
            var before=current.lerp(points.get((i+points.size()-1)%points.size()),.2);
            var after=current.lerp(points.get((i+1)%points.size()),.2);
            for(int sample=0;sample<=3;sample++){double t=sample/3.0;result.add(before.lerp(current,t).lerp(current.lerp(after,t),t));}
        }
        RoadPolygon.validate(result);return List.copyOf(result);
    }
}
