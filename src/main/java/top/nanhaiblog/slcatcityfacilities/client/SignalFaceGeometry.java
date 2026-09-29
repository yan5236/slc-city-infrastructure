package top.nanhaiblog.slcatcityfacilities.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntBinaryOperator;
import java.util.function.DoubleUnaryOperator;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** 当前贴图像素到裁剪四边形的唯一算法，加载器只转换顶点格式与照明属性。 */
public final class SignalFaceGeometry {
    /** 烘焙期间的局部计算，不保存游戏或贴图实例。 */
    private SignalFaceGeometry() {}
    /** 保留原顶点顺序的裁剪面，彩色区域由当前贴图判断。 */
    public record Face(Vector3fc[] positions, float[] u, float[] v, boolean lit) {}
    /** 按 width、height 和像素读取器逐行合并同类像素，再由 atlasU/V 裁剪原始 UV；返回不叠加的发光区域。 */
    @SuppressWarnings("SuspiciousNameCombination") // IntBinaryOperator 的两个槽位在这里明确表示像素 x、y 坐标。
    public static List<Face> split(Vector3fc[] original, float[] u, float[] v, int width, int height,
            IntBinaryOperator pixels, DoubleUnaryOperator atlasU, DoubleUnaryOperator atlasV) {
        List<Region> regions = new ArrayList<>();
        List<Region> previous = List.of();
        for (int y = 0; y < height; y++) {
            List<Region> row = new ArrayList<>();
            for (int x = 0; x < width;) {
                int start = x;
                boolean lit = isLit(pixels.applyAsInt(x++, y));
                while (x < width && isLit(pixels.applyAsInt(x, y)) == lit) x++;
                Region region = null;
                for (Region candidate : previous) {
                    if (candidate.left == start && candidate.right == x && candidate.lit == lit) {
                        region = candidate;
                        region.bottom = y + 1;
                        break;
                    }
                }
                if (region == null) {
                    region = new Region(start, y, x, y + 1, lit);
                    regions.add(region);
                }
                row.add(region);
            }
            previous = row;
        }
        List<Face> result = new ArrayList<>(regions.size());
        for (Region region : regions) {
            Face part = crop(original, u, v, (float) atlasU.applyAsDouble((float) region.left / width),
                    (float) atlasV.applyAsDouble((float) region.top / height), (float) atlasU.applyAsDouble((float) region.right / width),
                    (float) atlasV.applyAsDouble((float) region.bottom / height), region.lit);
            if (part != null) result.add(part);
        }
        return result;
    }

    /** 用红／绿通道相对蓝通道识别图案及抗锯齿边缘；原素材灰底偏蓝，不参与提亮。 */
    private static boolean isLit(int pixel) {
        int r = pixel >> 16 & 255, g = pixel >> 8 & 255, b = pixel & 255;
        return (pixel >>> 24) != 0 && (r > b || g > b);
    }

    /** 将像素矩形裁到原面 UV 范围，沿原顶点顺序映射位置，保留旋转、法线与剔除关系。 */
    private static Face crop(Vector3fc[] original, float[] u, float[] v, float left, float top, float right, float bottom, boolean lit) {
        float minU = Float.POSITIVE_INFINITY, minV = Float.POSITIVE_INFINITY;
        float maxU = Float.NEGATIVE_INFINITY, maxV = Float.NEGATIVE_INFINITY;
        for (int i = 0; i < 4; i++) {
            minU = Math.min(minU, u[i]); maxU = Math.max(maxU, u[i]);
            minV = Math.min(minV, v[i]); maxV = Math.max(maxV, v[i]);
        }
        left = Math.max(left, minU); right = Math.min(right, maxU);
        top = Math.max(top, minV); bottom = Math.min(bottom, maxV);
        if (left >= right || top >= bottom) return null;
        float du1 = u[1] - u[0], dv1 = v[1] - v[0];
        float du3 = u[3] - u[0], dv3 = v[3] - v[0];
        float determinant = du1 * dv3 - du3 * dv1;
        if (Math.abs(determinant) < 1.0E-12F) return null;
        Vector3fc[] positions = new Vector3fc[4];
        float[] mappedU = new float[4], mappedV = new float[4];
        for (int i = 0; i < 4; i++) {
            float newU = u[i] < (minU + maxU) / 2 ? left : right;
            float newV = v[i] < (minV + maxV) / 2 ? top : bottom;
            float a = ((newU - u[0]) * dv3 - du3 * (newV - v[0])) / determinant;
            float b = (du1 * (newV - v[0]) - (newU - u[0]) * dv1) / determinant;
            positions[i] = new Vector3f(original[0])
                    .fma(a, new Vector3f(original[1]).sub(original[0]))
                    .fma(b, new Vector3f(original[3]).sub(original[0]));
            mappedU[i] = newU; mappedV[i] = newV;
        }
        return new Face(positions, mappedU, mappedV, lit);
    }

    /** 暂存同类像素矩形，只在当前烘焙调用内向下一行合并，不持有游戏对象。 */
    private static final class Region {
        final int left, top, right;
        int bottom;
        final boolean lit;
        /** 保存像素边界；右侧和底部为不包含端点。 */
        Region(int left, int top, int right, int bottom, boolean lit) {
            this.left = left; this.top = top; this.right = right; this.bottom = bottom; this.lit = lit;
        }
    }
}
