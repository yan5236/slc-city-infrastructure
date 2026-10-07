package top.nanhaiblog.slcatcityfacilities.roadmarking;

/** 以米为单位的有限世界坐标；不依赖客户端或 Minecraft 方块注册。 */
public record RoadVector(double x, double y, double z) {
    /** 拒绝非有限值和世界边界之外的坐标，防止几何和区块索引溢出。 */
    public RoadVector {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || Math.abs(x) > 30_000_000 || Math.abs(z) > 30_000_000 || Math.abs(y) > 20_000_000)
            throw new IllegalArgumentException("error.slcatcityfacilities.road_geometry");
    }
    /** 返回两坐标的线性插值；调用方负责将 t 限制在所需区间。 */
    public RoadVector lerp(RoadVector other, double t) {
        return new RoadVector(x + (other.x - x) * t, y + (other.y - y) * t, z + (other.z - z) * t);
    }
    /** 返回平移后的新坐标，不修改原值。 */
    public RoadVector add(double dx, double dy, double dz) { return new RoadVector(x + dx, y + dy, z + dz); }
    /** 计算用于标准平面图案排列的水平距离，不把台阶立面计入虚线节长。 */
    public double distance(RoadVector other) { return Math.hypot(x - other.x, z - other.z); }
}
