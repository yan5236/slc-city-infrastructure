package top.nanhaiblog.slcatcityfacilities.client.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;

/** 全部配置页共用的深灰配色、圆角和文字裁切。 */
public final class Theme {
    public static final int BACKGROUND = 0xFF171B21, PANEL = 0xFF222832, CONTROL = 0xFF303947;
    public static final int ACCENT = 0xFF476F98, TEXT = 0xFFE8EDF3, MUTED = 0xFFA8B3C2;
    /** 样式常量无需实例。 */
    private Theme() {}
    /** 以少量矩形绘制四像素圆角，不引入额外纹理和渲染依赖。 */
    public static void panel(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x + 4, y, x + w - 4, y + h, color);
        g.fill(x + 2, y + 1, x + w - 2, y + h - 1, color);
        g.fill(x + 1, y + 2, x + w - 1, y + h - 2, color);
        g.fill(x, y + 4, x + w, y + h - 4, color);
    }
    /** 按实际字体宽度省略长名称，输入框仍显示完整可编辑文本。 */
    public static String elide(Font font, String text, int width) {
        return font.width(text) <= width ? text : font.plainSubstrByWidth(text, Math.max(0, width - font.width("…"))) + "…";
    }
}
