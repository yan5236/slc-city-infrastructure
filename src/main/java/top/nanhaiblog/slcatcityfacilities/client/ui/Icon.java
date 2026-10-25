package top.nanhaiblog.slcatcityfacilities.client.ui;

import java.util.function.Consumer;

/** 十一像素单色图标位图；只保存像素，不依赖游戏渲染接口，绘制由 Theme 按行合并为矩形。 */
public final class Icon {
    public static final int SIZE = 11;
    private final boolean[] pixels;

    /** 位图由工厂或变换生成，外部只能读取。 */
    private Icon(boolean[] pixels) { this.pixels = pixels; }

    /** 使用简易矢量画笔描述图标，便于在源码中审阅和调整形状。 */
    public static Icon of(Consumer<Pen> drawing) {
        var pen = new Pen(); drawing.accept(pen); return new Icon(pen.pixels);
    }

    /** 按行文本描述像素，'#' 为实心，其余字符透明；适合曲线等难以用几何描述的手绘图标。 */
    public static Icon rows(String... rows) {
        var pixels = new boolean[SIZE * SIZE];
        for (int y = 0; y < Math.min(SIZE, rows.length); y++)
            for (int x = 0; x < Math.min(SIZE, rows[y].length()); x++) pixels[y * SIZE + x] = rows[y].charAt(x) == '#';
        return new Icon(pixels);
    }

    /** 读取指定像素，越界视为透明。 */
    public boolean at(int x, int y) { return x >= 0 && y >= 0 && x < SIZE && y < SIZE && pixels[y * SIZE + x]; }

    /** 左右镜像，用于撤销/重做、左/右对齐等成对图标。 */
    public Icon mirror() { return map((x, y) -> at(SIZE - 1 - x, y)); }

    /** 上下翻转，用于上移/下移、顶部/底部对齐。 */
    public Icon flip() { return map((x, y) -> at(x, SIZE - 1 - y)); }

    /** 沿主对角线转置，把水平方向的图标转换为垂直方向。 */
    public Icon transpose() { return map((x, y) -> at(y, x)); }

    /** 按坐标采样生成新位图，原图保持不变。 */
    private Icon map(Sampler sampler) {
        var result = new boolean[SIZE * SIZE];
        for (int y = 0; y < SIZE; y++) for (int x = 0; x < SIZE; x++) result[y * SIZE + x] = sampler.at(x, y);
        return new Icon(result);
    }

    /** 坐标采样函数，仅供变换内部使用。 */
    private interface Sampler { boolean at(int x, int y); }

    /** 像素画笔：线段、矩形、圆和二次曲线均落在整数网格上，越界像素自动忽略。 */
    public static final class Pen {
        private final boolean[] pixels = new boolean[SIZE * SIZE];
        /** 画笔只在 Icon.of 内创建。 */
        private Pen() {}
        /** 点亮单个像素。 */
        public Pen dot(int x, int y) { if (x >= 0 && y >= 0 && x < SIZE && y < SIZE) pixels[y * SIZE + x] = true; return this; }
        /** 清除单个像素，用于钥匙孔、镂空等细节。 */
        public Pen clear(int x, int y) { if (x >= 0 && y >= 0 && x < SIZE && y < SIZE) pixels[y * SIZE + x] = false; return this; }
        /** 填充矩形区域。 */
        public Pen fill(int x, int y, int w, int h) { for (int j = y; j < y + h; j++) for (int i = x; i < x + w; i++) dot(i, j); return this; }
        /** 清除矩形区域。 */
        public Pen erase(int x, int y, int w, int h) { for (int j = y; j < y + h; j++) for (int i = x; i < x + w; i++) clear(i, j); return this; }
        /** 一像素矩形描边。 */
        public Pen rect(int x, int y, int w, int h) { fill(x, y, w, 1); fill(x, y + h - 1, w, 1); fill(x, y, 1, h); fill(x + w - 1, y, 1, h); return this; }
        /** 一像素虚线矩形，隔点绘制，用于全选与组合边框。 */
        public Pen dashed(int x, int y, int w, int h) {
            for (int i = 0; i < w; i += 2) { dot(x + i, y); dot(x + i, y + h - 1); }
            for (int j = 0; j < h; j += 2) { dot(x, y + j); dot(x + w - 1, y + j); }
            return this;
        }
        /** Bresenham 直线，保证斜线连续且宽度一致。 */
        public Pen line(int x0, int y0, int x1, int y1) {
            int dx = Math.abs(x1 - x0), dy = -Math.abs(y1 - y0), sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1, error = dx + dy;
            while (true) {
                dot(x0, y0); if (x0 == x1 && y0 == y1) return this;
                int twice = 2 * error;
                if (twice >= dy) { error += dy; x0 += sx; }
                if (twice <= dx) { error += dx; y0 += sy; }
            }
        }
        /** 中点圆描边。 */
        public Pen circle(int cx, int cy, int r) {
            int x = r, y = 0, error = 1 - r;
            while (x >= y) {
                for (int[] p : new int[][]{{x, y}, {y, x}, {-y, x}, {-x, y}, {-x, -y}, {-y, -x}, {y, -x}, {x, -y}}) dot(cx + p[0], cy + p[1]);
                y++;
                if (error < 0) error += 2 * y + 1; else { x--; error += 2 * (y - x) + 1; }
            }
            return this;
        }
        /** 实心圆，按像素中心距离判定。 */
        public Pen disc(int cx, int cy, int r) {
            for (int y = -r; y <= r; y++) for (int x = -r; x <= r; x++) if (x * x + y * y <= r * r + r) dot(cx + x, cy + y);
            return this;
        }
        /** 二次贝塞尔曲线，按足够密的参数采样后取最近像素。 */
        public Pen curve(int x0, int y0, int cx, int cy, int x1, int y1) {
            for (int step = 0; step <= 48; step++) {
                double t = step / 48.0, u = 1 - t;
                dot((int) Math.round(u * u * x0 + 2 * u * t * cx + t * t * x1), (int) Math.round(u * u * y0 + 2 * u * t * cy + t * t * y1));
            }
            return this;
        }
    }
}
