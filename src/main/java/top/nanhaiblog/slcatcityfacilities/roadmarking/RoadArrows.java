package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.util.ArrayList;
import java.util.List;

/** GB 5768.3—2025 图 42—45 的直行及转向轮廓；所有尺寸显式按图中厘米值录入。 */
public final class RoadArrows {
    /** 已完成尺寸轮廓核验的多边形箭头；曲线箭头不以近似轮廓冒充已核验资产。 */
    public enum Kind { STRAIGHT, LEFT, RIGHT, STRAIGHT_LEFT, STRAIGHT_RIGHT, LEFT_RIGHT, U_TURN, STRAIGHT_U_TURN, LEFT_U_TURN, MERGE_LEFT, MERGE_RIGHT }
    /** 离散国标规格，4.5 米各项独立取整，不由 3 米规格等比缩放得到。 */
    public enum Size {
        THREE(42, 300, 15, 120, 50, 30, 30, 45, 20, 40, 135, 20),
        SIX(43, 600, 30, 240, 100, 60, 60, 90, 40, 80, 270, 40),
        NINE(44, 900, 45, 360, 150, 90, 90, 135, 60, 120, 405, 60),
        URBAN_FOUR_HALF(45, 450, 23, 180, 75, 45, 45, 68, 30, 60, 203, 30);
        public final int figure, length, stem, head, tip, upper, lower, tail, wing, branch, junction, base;
        /** 保存原图整数厘米参数；调用方只能选择枚举内的明确规格。 */
        Size(int figure, int length, int stem, int head, int tip, int upper, int lower, int tail,
                int wing, int branch, int junction, int base) {
            this.figure = figure; this.length = length; this.stem = stem; this.head = head; this.tip = tip;
            this.upper = upper; this.lower = lower; this.tail = tail; this.wing = wing; this.branch = branch;
            this.junction = junction; this.base = base;
        }
    }
    /** 纯轮廓目录无需实例，不依赖 Blockbench 或客户端纹理。 */
    private RoadArrows() {}
    /** 返回以整体外框中心为原点、向负 Z 前进的米制轮廓；点间距离不参与缩放。 */
    public static List<RoadVector> outline(Kind kind, Size s) {
        double w = s.stem, length = s.length, tip = s.tip, wing = s.wing, branch = s.branch;
        double lower = s.lower, upper = s.upper, tail = s.tail;
        var points = new ArrayList<RoadVector>();
        switch (kind) {
            case STRAIGHT -> polygon(points, 0, 0, w, 0, w, length - s.head, 2*w, length - s.head,
                    w/2, length, -w, length - s.head, 0, length - s.head);
            case LEFT, RIGHT -> polygon(points, 0, 0, w, 0, w, s.junction + upper + lower,
                    -branch, length-tip, -branch, length, -branch-wing, length-tip-upper,
                    -branch, length-tip-upper-lower-tail, -branch, length-tip-upper-lower, 0, s.junction+w);
            case STRAIGHT_LEFT, STRAIGHT_RIGHT -> {
                double top = length - s.head;
                double sideTop = s.base + branch + tip + upper + lower;
                polygon(points, 0, 0, w, 0, w, top, 2*w, top, w/2, length, -w, top, 0, top,
                        0, s.base + upper + lower, -branch, sideTop-tip, -branch, sideTop,
                        -branch-wing, sideTop-tip-upper, -branch, sideTop-tip-upper-lower-tail,
                        -branch, sideTop-tip-upper-lower, 0, s.base);
            }
            case LEFT_RIGHT -> polygon(points, 0, 0, w, 0, w, s.junction+w,
                    w+branch, length-tip-upper-lower, w+branch, length-tip-upper-lower-tail,
                    w+branch+wing, length-tip-upper, w+branch, length, w+branch, length-tip,
                    w/2, s.junction+upper+lower+w/2, -branch, length-tip,
                    -branch, length, -branch-wing, length-tip-upper,
                    -branch, length-tip-upper-lower-tail, -branch, length-tip-upper-lower, 0, s.junction+w);
            case U_TURN, STRAIGHT_U_TURN, LEFT_U_TURN, MERGE_LEFT, MERGE_RIGHT -> points.addAll(RoadArrowCurves.outline(kind,s));
        }
        double minX = points.stream().mapToDouble(RoadVector::x).min().orElseThrow();
        double maxX = points.stream().mapToDouble(RoadVector::x).max().orElseThrow();
        boolean mirror = kind == Kind.RIGHT || kind == Kind.STRAIGHT_RIGHT;
        return points.stream().map(p -> new RoadVector((p.x() - (minX+maxX)/2) * (mirror ? -0.01 : 0.01),
                0, (length/2 - p.z()) * 0.01)).toList();
    }
    /** 将成对的厘米平面坐标写入轮廓；所有参数来自固定尺寸表。 */
    private static void polygon(List<RoadVector> out, double... xy) {
        for (int i = 0; i < xy.length; i += 2) out.add(new RoadVector(xy[i], 0, xy[i+1]));
    }
}
