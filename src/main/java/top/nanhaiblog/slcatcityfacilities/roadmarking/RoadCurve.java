package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.util.ArrayList;
import java.util.List;

/** 保存控制点的三次贝塞尔段；分支、删除及重载不会重新拟合幸存段。 */
public record RoadCurve(RoadVector start, RoadVector first, RoadVector second, RoadVector end) {
    /** 检查控制点完整且曲线非退化，限制单段范围以约束采样预算。 */
    public RoadCurve {
        if (start == null || first == null || second == null || end == null
                || start.distance(first) + first.distance(second) + second.distance(end) < 0.001
                || start.distance(first) + first.distance(second) + second.distance(end) > 2048)
            throw new IllegalArgumentException("error.slcatcityfacilities.road_geometry");
    }
    /** 创建两点直段，控制点仍完整保存，后续插点沿用同一分割算法。 */
    public static RoadCurve line(RoadVector a, RoadVector b) { return new RoadCurve(a, a.lerp(b, 1.0 / 3), a.lerp(b, 2.0 / 3), b); }
    /** 使用 de Casteljau 算法求曲线上位置，拒绝区间外参数。 */
    public RoadVector at(double t) {
        if (!Double.isFinite(t) || t < 0 || t > 1) throw new IllegalArgumentException("error.slcatcityfacilities.road_geometry");
        var a = start.lerp(first, t); var b = first.lerp(second, t); var c = second.lerp(end, t);
        return a.lerp(b, t).lerp(b.lerp(c, t), t);
    }
    /** 精确分割控制多边形；分割不会改变原曲线轨迹，端点分割视为无效操作。 */
    public List<RoadCurve> split(double t) {
        if (!Double.isFinite(t) || t <= 0 || t >= 1) throw new IllegalArgumentException("error.slcatcityfacilities.road_geometry");
        var a = start.lerp(first, t); var b = first.lerp(second, t); var c = second.lerp(end, t);
        var d = a.lerp(b, t); var e = b.lerp(c, t); var p = d.lerp(e, t);
        return List.of(new RoadCurve(start, a, d, p), new RoadCurve(p, e, c, end));
    }
    /** 按控制多边形长度限制每步上界为 1/32 米，返回含首尾的稳定平面采样。 */
    public List<RoadVector> samples() {
        int count = Math.max(1, (int) Math.ceil((start.distance(first) + first.distance(second) + second.distance(end)) * 32));
        var result = new ArrayList<RoadVector>(count + 1);
        for (int i = 0; i <= count; i++) result.add(at((double) i / count));
        return List.copyOf(result);
    }
    /** 判断保存控制点是否确为直段，允许浮点舍入；绘制直段可由真实虚线和地表边界直接裁切。 */
    public boolean isLine(){return first.distance(start.lerp(end,1.0/3))<1e-9&&second.distance(start.lerp(end,2.0/3))<1e-9&&Math.abs(first.y()-start.lerp(end,1.0/3).y())<1e-9&&Math.abs(second.y()-start.lerp(end,2.0/3).y())<1e-9;}
    /** 累加同一细分精度下的平面弧长，供虚线相位和插点继承使用。 */
    public double length() {
        var samples = samples(); double result = 0;
        for (int i = 1; i < samples.size(); i++) result += samples.get(i - 1).distance(samples.get(i));
        return result;
    }
    /** 反转选择方向，保持轨迹不变；非对称线型由样式层显式翻转。 */
    public RoadCurve reverse() { return new RoadCurve(end, second, first, start); }
    /** 先全范围粗采样再局部细化，返回离路面点击最近的平面参数；只供服务端重新求插点位置。 */
    public double nearest(RoadVector point) {
        int count=Math.max(32,(int)Math.ceil(length()*4)); int best=0; double distance=Double.POSITIVE_INFINITY;
        for(int i=0;i<=count;i++) {
            double value=at((double)i/count).distance(point);
            if(value<distance) {distance=value;best=i;}
        }
        double low=Math.max(0,(double)(best-1)/count),high=Math.min(1,(double)(best+1)/count);
        for(int i=0;i<40;i++) {
            double a=(2*low+high)/3,b=(low+2*high)/3;
            if(at(a).distance(point)<at(b).distance(point))high=b;else low=a;
        }
        return (low+high)/2;
    }
}
