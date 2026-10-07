package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.util.List;

/** 标准尺寸以整数毫米录入，自定义闭环派生间隔保留小数毫米；颜色和用途分开判断遮盖。 */
public record RoadStyle(String id, List<Band> bands, boolean lane, String source) {
    /** 独立线带；offset 为点选方向右侧偏移，dash 为零代表实线。 */
    public record Band(int width, int offset, int dash, double gap, int rgb) {
        /** 拒绝无效尺寸及过大偏移，限制所有自定义线带同样遵守的几何预算。 */
        public Band {
            if (width < 1 || width > 5000 || offset < -5000 || offset > 5000 || dash < 0 || dash > 20000
                    || !Double.isFinite(gap) || gap < 0 || gap > 20000 || (dash == 0) != (gap == 0) || rgb < 0 || rgb > 0xffffff)
                throw new IllegalArgumentException("error.slcatcityfacilities.road_geometry");
        }
    }
    /** 复制线带并拒绝缺失元数据；纵向减速菱形必须有正节长和间隔，防止自定义或存档恢复生成零周期的不可见图案。 */
    public RoadStyle {
        if (id == null || id.isBlank() || bands == null || bands.isEmpty() || bands.size() > 4 || source == null)
            throw new IllegalArgumentException("error.slcatcityfacilities.road_geometry");
        bands = List.copyOf(bands);
        if(id.replaceFirst("^custom_", "").startsWith("longitudinal_slow") && bands.get(0).dash()==0)
            throw new IllegalArgumentException("error.slcatcityfacilities.road_geometry");
    }
}
