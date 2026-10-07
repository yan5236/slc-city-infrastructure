package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.util.*;

/** 简单多边形的凹形三角化与区域判定；自交和退化轮廓显式拒绝。 */
public final class RoadPolygon {
    /** 纯算法不保存世界状态。 */
    private RoadPolygon() {}
    /** 校验轮廓后耳切三角化，支持顺逆时针和凹形，不把凹区扇形填满。 */
    public static List<List<RoadVector>> triangles(List<RoadVector> polygon) {
        validate(polygon); var work = new ArrayList<>(polygon); var result = new ArrayList<List<RoadVector>>();
        if (area(work) < 0) Collections.reverse(work);
        while (work.size() > 3) {
            boolean cut = false;
            for (int i = 0; i < work.size(); i++) {
                var a = work.get((i+work.size()-1)%work.size()); var b = work.get(i); var c = work.get((i+1)%work.size());
                if (cross(a,b,c) <= 1e-10) continue;
                boolean contains = false;
                for (var p : work) if (p != a && p != b && p != c && inTriangle(p,a,b,c)) { contains = true; break; }
                if (contains) continue;
                result.add(List.of(a,b,c)); work.remove(i); cut = true; break;
            }
            if (!cut) throw invalid();
        }
        result.add(List.copyOf(work)); return List.copyOf(result);
    }
    /** 轮廓至少三个不重复点，面积非零，任意非邻边不得相交或接触。 */
    public static void validate(List<RoadVector> polygon) {
        if (polygon.size() < 3 || polygon.size() > 512 || Math.abs(area(polygon)) < 1e-6) throw invalid();
        for (int i = 0; i < polygon.size(); i++) {
            var a = polygon.get(i); var b = polygon.get((i+1)%polygon.size()); if (a.distance(b) < 1e-6) throw invalid();
            for (int j = i+1; j < polygon.size(); j++) {
                if (j == i+1 || i == 0 && j == polygon.size()-1) continue;
                if (intersects(a,b,polygon.get(j),polygon.get((j+1)%polygon.size()))) throw invalid();
            }
        }
    }
    /** 以首点为局部原点计算有向面积，避免远坐标两个巨大乘积相减吞掉小箭头面积；Y 留给贴地处理。 */
    public static double area(List<RoadVector> polygon) {
        if(polygon.size()<3)return 0;
        double result = 0;var origin=polygon.get(0);
        for (int i = 1; i + 1 < polygon.size(); i++) result += cross(origin,polygon.get(i),polygon.get(i+1));
        return result/2;
    }
    /** 判断点是否在区域内或边界上，用于横道、导流区的联合遮盖。 */
    public static boolean contains(List<RoadVector> polygon, double x, double z) {
        boolean inside = false; var p = new RoadVector(x,0,z);
        for (int i=0,j=polygon.size()-1;i<polygon.size();j=i++) {
            var a=polygon.get(j);var b=polygon.get(i);
            if (on(a,b,p)) return true;
            if ((a.z()>z)!=(b.z()>z) && x < (b.x()-a.x())*(z-a.z())/(b.z()-a.z())+a.x()) inside=!inside;
        }
        return inside;
    }
    /** 返回方向叉积，供三角化与相交判断统一使用。 */
    private static double cross(RoadVector a,RoadVector b,RoadVector c) { return (b.x()-a.x())*(c.z()-a.z())-(b.z()-a.z())*(c.x()-a.x()); }
    /** 含边界的三角形内判定，三角形顶点必须为逆时针。 */
    private static boolean inTriangle(RoadVector p,RoadVector a,RoadVector b,RoadVector c) { return cross(a,b,p)>=-1e-10 && cross(b,c,p)>=-1e-10 && cross(c,a,p)>=-1e-10; }
    /** 线段上的点同时满足共线与包围范围，不能把平行远边误判为相交。 */
    private static boolean on(RoadVector a,RoadVector b,RoadVector p) {
        return Math.abs(cross(a,b,p))<1e-9 && p.x()>=Math.min(a.x(),b.x())-1e-9 && p.x()<=Math.max(a.x(),b.x())+1e-9
                && p.z()>=Math.min(a.z(),b.z())-1e-9 && p.z()<=Math.max(a.z(),b.z())+1e-9;
    }
    /** 相交包括端点接触与共线重叠，区域轮廓不允许蝴蝶结或自接触。 */
    private static boolean intersects(RoadVector a,RoadVector b,RoadVector c,RoadVector d) {
        return cross(a,b,c)*cross(a,b,d)<0 && cross(c,d,a)*cross(c,d,b)<0 || on(a,b,c)||on(a,b,d)||on(c,d,a)||on(c,d,b);
    }
    /** 返回可直接本地化的非法区域提示。 */
    private static IllegalArgumentException invalid() { return new IllegalArgumentException("error.slcatcityfacilities.road_geometry"); }
}
