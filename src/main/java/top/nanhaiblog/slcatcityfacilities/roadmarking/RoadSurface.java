package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.util.*;
import java.util.function.ToDoubleFunction;

/** 将凸平面涂料按原生半格踏面边界裁切，分别提交水平面和不超过一格的竖直包覆。 */
public final class RoadSurface {
    /** 涂料面只包含不可变顶点；法线和颜色由提交端使用，不产生碰撞。 */
    public record Face(List<RoadVector> vertices) {
        /** 复制输入，避免异步提取保留临时列表。 */
        public Face { vertices=List.copyOf(vertices); }
    }
    /** 纯映射算法不查询世界，通过原生碰撞采样函数取得对应层高度。 */
    private RoadSurface() {}
    /** 裁切凸片后逐半格采样；NaN 表示缺口，仅隐藏该片，不搜索更低层或截断业务对象。
     * 单片超过 65536 个半格或累计超过 131072 面时拒绝生成，防止客户端无界细分。
     */
    public static List<Face> map(List<RoadVector> polygon,ToDoubleFunction<RoadVector> height) {
        return map(polygon,height,(upper,lower)->true);
    }
    /** 原生调用同时核验立面的实体连续区间，悬空顶部半砖不能向空气或桥下拉伸涂料。 */
    public static List<Face> map(List<RoadVector> polygon,ToDoubleFunction<RoadVector> height,java.util.function.BiPredicate<RoadVector,Double> wall) {
        double minX=polygon.stream().mapToDouble(RoadVector::x).min().orElseThrow(),maxX=polygon.stream().mapToDouble(RoadVector::x).max().orElseThrow();
        double minZ=polygon.stream().mapToDouble(RoadVector::z).min().orElseThrow(),maxZ=polygon.stream().mapToDouble(RoadVector::z).max().orElseThrow();
        int x0=(int)Math.floor(minX*2),x1=(int)Math.ceil(maxX*2),z0=(int)Math.floor(minZ*2),z1=(int)Math.ceil(maxZ*2);
        if((long)(x1-x0)*(z1-z0)>65536) throw invalid();
        var result=new ArrayList<Face>();
        for(int x=x0;x<x1;x++)for(int z=z0;z<z1;z++) {
            var cut=RoadRegionGeometry.clip(RoadRegionGeometry.clip(polygon,1,0,x*.5,true),1,0,(x+1)*.5,false);
            cut=RoadRegionGeometry.clip(RoadRegionGeometry.clip(cut,0,1,z*.5,true),0,1,(z+1)*.5,false);
            if(cut.size()<3||Math.abs(RoadPolygon.area(cut))<1e-10) continue;
            var center=new RoadVector(cut.stream().mapToDouble(RoadVector::x).average().orElseThrow(),
                    cut.stream().mapToDouble(RoadVector::y).average().orElseThrow(),cut.stream().mapToDouble(RoadVector::z).average().orElseThrow());
            double y=height.applyAsDouble(center); if(!Double.isFinite(y)) continue;
            var top=cut.stream().map(p->new RoadVector(p.x(),y+.002,p.z())).toList();
            result.add(new Face(top)); double sign=Math.signum(RoadPolygon.area(cut));
            for(int i=0;i<cut.size();i++) {
                var a=cut.get(i);var b=cut.get((i+1)%cut.size());double length=a.distance(b);
                boolean boundary=Math.abs(a.x()-b.x())<1e-9&&Math.abs(a.x()*2-Math.rint(a.x()*2))<1e-8
                        ||Math.abs(a.z()-b.z())<1e-9&&Math.abs(a.z()*2-Math.rint(a.z()*2))<1e-8;
                if(!boundary||length<1e-8) continue;
                double nx=(b.z()-a.z())/length*sign,nz=-(b.x()-a.x())/length*sign;
                double other=height.applyAsDouble(a.lerp(b,.5).add(nx*1e-5,0,nz*1e-5));
                if(!Double.isFinite(other)||y-other<1e-7||y-other>1.00001||!wall.test(new RoadVector(center.x(),y,center.z()),other)) continue;
                result.add(new Face(List.of(new RoadVector(a.x()+nx*.002,other,a.z()+nz*.002),
                        new RoadVector(b.x()+nx*.002,other,b.z()+nz*.002),new RoadVector(b.x()+nx*.002,y,b.z()+nz*.002),
                        new RoadVector(a.x()+nx*.002,y,a.z()+nz*.002))));
            }
        }
        if(result.size()>131072) throw invalid();return List.copyOf(result);
    }
    /** 几何预算失败不返回部分贴地结果。 */
    private static IllegalArgumentException invalid() {return new IllegalArgumentException("error.slcatcityfacilities.editor_budget");}
}
