package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.util.*;

/** 平面涂料生成与精确区域遮盖；虚线边界按弧长截断，不以采样中点替代图案。 */
public final class RoadPaint {
    /** 纯图案算法不保存游戏对象。 */
    private RoadPaint() {}
    /** 按真实虚实分界及共享长度上限分片，再沿保存曲线展开；返回附颜色的凸四边形，保持累计相位和完整面积，超预算拒绝。 */
    public static List<RoadRegionGeometry.Paint> segment(RoadGraph.Segment segment) {
        RoadBudget.segment(segment);
        var special=RoadSpecialLines.build(segment);
        if(special!=null&&!RoadSpecialLines.withBase(segment.style().id()))return special;
        var result=new ArrayList<RoadRegionGeometry.Paint>();if(special!=null)result.addAll(special);
        var samples=segment.curve().isLine()?List.of(segment.curve().start(),segment.curve().end()):segment.curve().samples(); double distance=segment.phase();
        for(int i=1;i<samples.size();i++) {
            var a=samples.get(i-1);var b=samples.get(i);double length=a.distance(b); if(length<1e-9) continue;
            double nx=-(b.z()-a.z())/length,nz=(b.x()-a.x())/length;
            for(var band:segment.style().bands()) {
                double at=0;
                while(at<length-1e-10) {
                    double end=Math.min(length,at+RoadBudget.PAINT_LENGTH);
                    if(band.dash()>0) {
                        double period=(band.dash()+band.gap())/1000.0;
                        double phase=((distance+at)%period+period)%period;
                        boolean paint=phase<band.dash()/1000.0-1e-10;
                        double until=(paint?band.dash()/1000.0:period)-phase;
                        end=Math.min(end,at+Math.max(1e-9,until));
                        if(!paint) {at=end;continue;}
                    }
                    var start=a.lerp(b,at/length);var finish=a.lerp(b,end/length);
                    double left=(band.offset()-band.width()/2.0)/1000,right=(band.offset()+band.width()/2.0)/1000;
                    result.add(new RoadRegionGeometry.Paint(List.of(start.add(nx*left,0,nz*left),start.add(nx*right,0,nz*right),
                            finish.add(nx*right,0,nz*right),finish.add(nx*left,0,nz*left)),band.rgb()));
                    at=end;
                }
            }
            distance+=length;
        }
        if(result.size()>RoadBudget.PAINTS)throw RoadBudget.exceeded();return List.copyOf(result);
    }
    /** 从凸涂料片中减去凹形遮盖轮廓；逐三角片求差集，填充空隙也遮盖且多个区域取联合效果。 */
    public static List<List<RoadVector>> subtract(List<RoadVector> paint,List<RoadVector> mask) {
        return subtractTriangles(paint,RoadPolygon.triangles(mask));
    }
    /** 已接收区域的凹形三角片可直接复用，差集结果仍按凸片输出，填充空隙参与联合遮盖。 */
    public static List<List<RoadVector>> subtractTriangles(List<RoadVector> paint,List<List<RoadVector>> triangles) {
        var output=new ArrayList<List<RoadVector>>(); output.add(paint);
        for(var triangle:triangles) {
            var next=new ArrayList<List<RoadVector>>();
            for(var polygon:output) {
                var inside=polygon;
                for(int i=0;i<3&&!inside.isEmpty();i++) {
                    var a=triangle.get(i);var b=triangle.get((i+1)%3);
                    double nx=-(b.z()-a.z()),nz=b.x()-a.x(),bound=a.x()*nx+a.z()*nz;
                    var outside=RoadRegionGeometry.clip(inside,nx,nz,bound,false);
                    if(outside.size()>=3&&Math.abs(RoadPolygon.area(outside))>1e-10) next.add(outside);
                    inside=RoadRegionGeometry.clip(inside,nx,nz,bound,true);
                }
            }
            output=next;
        }
        return List.copyOf(output);
    }
}
