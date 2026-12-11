package top.nanhaiblog.slcatcityfacilities.client.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;

/** 全部配置页共用的分层深色配色、圆角、描边、图标与文字裁切；只封装原生填充，不引入纹理依赖。 */
public final class Theme {
    /** 层级颜色：遮罩 → 窗口 → 分区 → 控件，层级越高越亮。 */
    public static final int SCRIM = 0xB0080A0E, BACKGROUND = 0xFF161A20, HEADER = 0xFF1B2028, PANEL = 0xFF1F252E,
            SURFACE = 0xFF1F252E, CONTROL = 0xFF2A323D, CONTROL_HOVER = 0xFF35404D, BORDER = 0xFF2C3540, DIVIDER = 0xFF262E38;
    /** 主色及其悬停与弱化选中底色。 */
    public static final int ACCENT = 0xFF3B82F6, ACCENT_HOVER = 0xFF5A98FA, ACCENT_SOFT = 0xFF1E3A5F, ACCENT_TEXT = 0xFF8EBBFF;
    /** 文字与状态色；禁用文字仍保持可读对比度。 */
    public static final int TEXT = 0xFFE8ECF1, MUTED = 0xFF8D98A7, FAINT = 0xFF5F6A78, DANGER = 0xFFF26D6D, DANGER_SOFT = 0xFF4A2228,
            SUCCESS = 0xFF4ADE80, WARNING = 0xFFFBBF24, CANVAS = 0xFF0E1217;
    /** 统一的标题栏、底栏、控件和列表行高度，布局计算共用。 */
    public static final int HEADER_HEIGHT = 24, FOOTER_HEIGHT = 28, CONTROL_HEIGHT = 18, ROW_HEIGHT = 20;
    /** 样式常量无需实例。 */
    private Theme() {}
    /** 以少量矩形绘制四像素圆角，不引入额外纹理和渲染依赖。 */
    public static void panel(GuiGraphics g, int x, int y, int w, int h, int color) {
        if (w < 8 || h < 8) { g.fill(x, y, x + w, y + h, color); return; }
        g.fill(x + 4, y, x + w - 4, y + h, color);
        g.fill(x + 2, y + 1, x + w - 2, y + h - 1, color);
        g.fill(x + 1, y + 2, x + w - 1, y + h - 2, color);
        g.fill(x, y + 4, x + w, y + h - 4, color);
    }
    /** 两像素小圆角，用于紧凑控件、列表行和缩略图卡片。 */
    public static void soft(GuiGraphics g, int x, int y, int w, int h, int color) {
        if (w < 4 || h < 4) { g.fill(x, y, x + w, y + h, color); return; }
        g.fill(x + 1, y, x + w - 1, y + h, color);
        g.fill(x, y + 1, x + w, y + h - 1, color);
    }
    /** 一像素描边，与 soft 的圆角轮廓一致；用于焦点环和选中卡片。 */
    public static void outline(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x + 1, y, x + w - 1, y + 1, color); g.fill(x + 1, y + h - 1, x + w - 1, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color); g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }
    /** 窗口外框：底色、一像素亮边与顶部高光，形成悬浮卡片层次。 */
    public static void window(GuiGraphics g, int x, int y, int w, int h) {
        panel(g, x - 1, y - 1, w + 2, h + 2, BORDER);
        panel(g, x, y, w, h, BACKGROUND);
    }
    /** 水平分隔线。 */
    public static void divider(GuiGraphics g, int x, int y, int w) { g.fill(x, y, x + w, y + 1, DIVIDER); }
    /** 垂直分隔线。 */
    public static void separator(GuiGraphics g, int x, int y, int h) { g.fill(x, y, x + 1, y + h, DIVIDER); }
    /** 以连续像素合并为横条绘制十一像素图标，绘制量远少于逐像素填充。 */
    public static void icon(GuiGraphics g, Icon icon, int x, int y, int color) {
        for (int row = 0; row < Icon.SIZE; row++) {
            int start = -1;
            for (int column = 0; column <= Icon.SIZE; column++) {
                boolean on = column < Icon.SIZE && icon.at(column, row);
                if (on && start < 0) start = column;
                if (!on && start >= 0) { g.fill(x + start, y + row, x + column, y + row + 1, color); start = -1; }
            }
        }
    }
    /** 在指定矩形内居中绘制图标。 */
    public static void iconCentered(GuiGraphics g, Icon icon, int x, int y, int w, int h, int color) {
        icon(g, icon, x + (w - Icon.SIZE) / 2, y + (h - Icon.SIZE) / 2, color);
    }
    /** 分区小标题：弱化颜色，统一与控件间距。 */
    public static void caption(GuiGraphics g, Font font, String text, int x, int y, int width) {
        g.drawString(font, elide(font, text, width), x, y, MUTED, false);
    }
    /** 在文字原色上叠加不透明度，用于禁用态和次要信息。 */
    public static int dim(int color) { return (color & 0x00FFFFFF) | 0x99000000; }
    /** 以整张纹理绘制到目标矩形；版本差异只改变调用签名，预览、缩略图和世界使用同一合成图。 */
    public static void texture(GuiGraphics g, net.minecraft.resources.Identifier texture, int x, int y, int width, int height) {
        //? if >=1.21.11 {
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, width, height, 1, 1, 1, 1);
        //?} else {
        /*g.blit(texture, x, y, width, height, 0, 0, 1, 1, 1, 1);
        *///?}
    }
    /** 透明素材下方的棋盘格底，便于分辨白色或透明边缘。 */
    public static void checker(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF232A33);
        for (int j = 0; j < h; j += 6) for (int i = (j / 6) % 2 * 6; i < w; i += 12)
            g.fill(x + i, y + j, Math.min(x + w, x + i + 6), Math.min(y + h, y + j + 6), 0xFF2B333D);
    }
    /** 按实际字体宽度省略长名称，输入框仍显示完整可编辑文本。 */
    public static String elide(Font font, String text, int width) {
        return font.width(text) <= width ? text : font.plainSubstrByWidth(text, Math.max(0, width - font.width("…"))) + "…";
    }
}
