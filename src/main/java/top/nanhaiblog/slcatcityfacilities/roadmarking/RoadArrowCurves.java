package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.awt.BasicStroke;
import java.awt.geom.*;
import java.util.*;

/** 图 42—45 掉头及合流轮廓；厘米表独立录入，曲线由标准库展开，不引入外部几何库。 */
final class RoadArrowCurves {
    /** U 型总宽、轴宽、向下箭头位置及组合高度；4.5 米规格使用图 45 的整数取值。 */
    private record Dimensions(double turnWidth,double turnStem,double shoulder,double downHead,double combinedTop,double combinedHead,double mergeOffset,double mergeHead) {}
    /** 纯厘米轮廓目录无实例。 */
    private RoadArrowCurves() {}
    /** 按具体图号取尺寸，9 米右合流箭头头长 300 厘米，不沿用左侧 360 厘米。 */
    private static Dimensions dimensions(RoadArrows.Size size,boolean right) {
        return switch(size) {
            case THREE->new Dimensions(90,20,200,120,147,100,60,120);
            case SIX->new Dimensions(180,40,400,240,295,200,120,240);
            case NINE->new Dimensions(270,60,600,360,440,300,180,right?300:360);
            case URBAN_FOUR_HALF->new Dimensions(135,30,300,180,220,150,90,180);
        };
    }
    /** 返回单一外轮廓；组合箭头使用几何并集去掉内部重叠边，保持独立对象而非多个叠画箭头。 */
    static List<RoadVector> outline(RoadArrows.Kind kind,RoadArrows.Size size) {
        var d=dimensions(size,kind==RoadArrows.Kind.MERGE_RIGHT);
        if(kind==RoadArrows.Kind.MERGE_LEFT||kind==RoadArrows.Kind.MERGE_RIGHT)return merge(size,d,kind==RoadArrows.Kind.MERGE_RIGHT);
        if(kind==RoadArrows.Kind.U_TURN)return turn(d.turnWidth,d.turnStem,size.length,d.shoulder,d.downHead,0);
        var base=RoadArrows.outline(kind==RoadArrows.Kind.STRAIGHT_U_TURN?RoadArrows.Kind.STRAIGHT:RoadArrows.Kind.LEFT,size);
        // 已有目录返回中心化米坐标；恢复图中轴干左侧为零的厘米坐标，再做组合并集。
        double center=kind==RoadArrows.Kind.STRAIGHT_U_TURN?size.stem/2.0:(size.stem-size.branch-size.wing)/2.0;
        var primary=base.stream().map(p->new RoadVector(p.x()*100+center,0,size.length/2.0-p.z()*100)).toList();
        var secondary=turn(d.mergeOffset+size.stem,size.stem,d.combinedTop,d.combinedHead,d.combinedHead,size.stem);
        var area=new Area(path(primary));area.add(new Area(path(secondary)));return vertices(area);
    }
    /** 半圆回转带由两条同心弧组成，向下三角头保持图中侧翼和长度；坐标以主轴外侧定位。 */
    private static List<RoadVector> turn(double width,double stem,double top,double shoulder,double head,double right) {
        double radius=width/2,cx=right-radius,cy=top-radius,inner=radius-stem,left=right-width;
        var points=new ArrayList<RoadVector>();points.add(new RoadVector(right,0,0));
        arc(points,cx,cy,radius,0,Math.PI);
        points.add(new RoadVector(left,0,shoulder));points.add(new RoadVector(left-stem,0,shoulder));
        points.add(new RoadVector(left+stem/2,0,shoulder-head));points.add(new RoadVector(left+2*stem,0,shoulder));
        points.add(new RoadVector(left+stem,0,shoulder));arc(points,cx,cy,inner,Math.PI,0);
        points.add(new RoadVector(right-stem,0,0));return List.copyOf(points);
    }
    /** 圆弧每步不超过一度，误差小于最大半径的 0.006 厘米，不以折角代替掉头曲线。 */
    private static void arc(List<RoadVector> points,double x,double y,double radius,double start,double end) {
        for(int i=0;i<=180;i++){double angle=start+(end-start)*i/180;points.add(new RoadVector(x+radius*Math.cos(angle),0,y+radius*Math.sin(angle)));}
    }
    /** 合流轴干在基部保持竖直并平滑接向图示斜箭头；弯曲半径未给固定数值，保持图示切向和外框尺寸。 */
    private static List<RoadVector> merge(RoadArrows.Size size,Dimensions d,boolean right) {
        double sin=1/Math.sqrt(10),cos=3/Math.sqrt(10),x=d.mergeHead*sin,y=size.length-d.mergeHead*cos,w=size.stem;
        var line=new Path2D.Double();line.moveTo(d.mergeOffset+w/2,0);
        line.curveTo(d.mergeOffset+w/2,y*.5,x+sin*y*.25,y-cos*y*.25,x-sin*w*.01,y+cos*w*.01);
        var area=new Area(new BasicStroke((float)w,BasicStroke.CAP_BUTT,BasicStroke.JOIN_ROUND).createStrokedShape(line));
        area.add(new Area(path(List.of(new RoadVector(0,0,size.length),new RoadVector(x+cos*w*1.5,0,y+sin*w*1.5),
                new RoadVector(x-cos*w*1.5,0,y-sin*w*1.5)))));
        var result=vertices(area);return right?result.stream().map(p->new RoadVector(-p.x(),0,p.z())).toList():result;
    }
    /** 将厘米点序写入闭合标准库路径，颜色和世界变换由外层目录负责。 */
    private static Path2D path(List<RoadVector> points) {
        var path=new Path2D.Double();path.moveTo(points.get(0).x(),points.get(0).z());
        for(int i=1;i<points.size();i++)path.lineTo(points.get(i).x(),points.get(i).z());path.closePath();return path;
    }
    /** 以 0.1 厘米平整度提取并集外轮廓；意外孔洞或分离片明确拒绝，不丢掉子路径。 */
    private static List<RoadVector> vertices(Area area) {
        var result=new ArrayList<RoadVector>();var iterator=area.getPathIterator(null,.1);double[] xy=new double[6];
        while(!iterator.isDone()) {
            int command=iterator.currentSegment(xy);
            if(command==PathIterator.SEG_MOVETO&&!result.isEmpty())throw new IllegalArgumentException("error.slcatcityfacilities.road_geometry");
            if(command!=PathIterator.SEG_CLOSE) {
                var p=new RoadVector(xy[0],0,xy[1]);if(result.isEmpty()||result.get(result.size()-1).distance(p)>.005)result.add(p);
            }
            iterator.next();
        }
        if(result.size()>1&&result.get(0).distance(result.get(result.size()-1))<1e-7)result.remove(result.size()-1);
        return List.copyOf(result);
    }
}
