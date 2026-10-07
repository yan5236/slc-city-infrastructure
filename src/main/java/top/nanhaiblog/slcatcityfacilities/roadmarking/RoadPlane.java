package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.util.List;

/** 从局部多边形参考高度求平面插值；权限、遮盖和贴地使用同一道路层，避免起点 Y 覆盖整个区域。 */
public final class RoadPlane {
    /** 纯高度插值无需实例。 */
    private RoadPlane() {}
    /** 找到包含采样位置的三角片后用重心坐标插值；边界外延只供相邻裁切片比较，使用最近参考平面。 */
    public static double height(List<List<RoadVector>> triangles,double x,double z) {
        double fallback=Double.NaN;
        for(var triangle:triangles){var a=triangle.get(0);var b=triangle.get(1);var c=triangle.get(2);double area=(b.x()-a.x())*(c.z()-a.z())-(b.z()-a.z())*(c.x()-a.x());if(Math.abs(area)<1e-10)continue;
            double u=((x-a.x())*(c.z()-a.z())-(z-a.z())*(c.x()-a.x()))/area,v=((b.x()-a.x())*(z-a.z())-(b.z()-a.z())*(x-a.x()))/area;
            double height=a.y()+u*(b.y()-a.y())+v*(c.y()-a.y());fallback=height;if(u>=-1e-7&&v>=-1e-7&&u+v<=1+1e-7)return height;}
        return fallback;
    }
}
