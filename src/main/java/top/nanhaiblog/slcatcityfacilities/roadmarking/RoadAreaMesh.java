package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.awt.geom.*;
import java.util.*;

/** 含孔与多连通图形采用标准库布尔几何，再沿顶点 X 分片，孔洞保持为空。 */
public final class RoadAreaMesh {
    /** 标准库几何桥接不依赖客户端。 */
    private RoadAreaMesh() {}
    /** 以局部坐标分解 Area；每个顶点之间边次序固定，偶奇成对生成凸片，曲线误差上界 5 毫米。 */
    public static List<List<RoadVector>> polygons(Area area) {
        var edges=new ArrayList<Edge>();var xs=new TreeSet<Double>();double[] v=new double[6];double x=0,z=0,sx=0,sz=0;
        for(var path=area.getPathIterator(null,.005);!path.isDone();path.next()) {
            int kind=path.currentSegment(v);
            if(kind==PathIterator.SEG_MOVETO){x=sx=v[0];z=sz=v[1];xs.add(x);}
            else if(kind==PathIterator.SEG_LINETO){edges.add(new Edge(x,z,v[0],v[1]));x=v[0];z=v[1];xs.add(x);}
            else if(kind==PathIterator.SEG_CLOSE)edges.add(new Edge(x,z,sx,sz));
            else throw new IllegalArgumentException("Unexpected non-flat graphic");
        }
        var cuts=new ArrayList<>(xs);var output=new ArrayList<List<RoadVector>>();
        if(edges.size()>4096)throw invalid();
        for(int i=1;i<cuts.size();i++) {
            double a=cuts.get(i-1),b=cuts.get(i);if(b-a<1e-9)continue;double middle=(a+b)/2;
            var crossing=edges.stream().filter(e->middle>Math.min(e.x0,e.x1)&&middle<Math.max(e.x0,e.x1)).sorted(Comparator.comparingDouble(e->e.at(middle))).toList();
            if(crossing.size()%2!=0)throw invalid();
            for(int j=0;j<crossing.size();j+=2) {
                var lower=crossing.get(j);var upper=crossing.get(j+1);
                var polygon=new ArrayList<>(List.of(new RoadVector(a,0,lower.at(a)),new RoadVector(b,0,lower.at(b)),new RoadVector(b,0,upper.at(b)),new RoadVector(a,0,upper.at(a))));
                for(int k=polygon.size()-1;k>=0&&polygon.size()>2;k--)if(polygon.get(k).distance(polygon.get((k+1)%polygon.size()))<1e-9)polygon.remove(k);
                if(polygon.size()>=3&&Math.abs(RoadPolygon.area(polygon))>1e-10)output.add(List.copyOf(polygon));
            }
        }
        if(output.size()>16384)throw invalid();return List.copyOf(output);
    }
    /** 非竖直边在分片区间内做线性插值；垂直边不进入中点交集。 */
    private record Edge(double x0,double z0,double x1,double z1) {
        /** 返回指定 X 对应的 Z，调用方保证该边不竖直且坐标位于本区间。 */
        double at(double x){return z0+(x-x0)/(x1-x0)*(z1-z0);}
    }
    /** 分解失败或预算超限整次拒绝，不丢弃孔洞填入实色。 */
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("error.slcatcityfacilities.road_geometry");}
}
