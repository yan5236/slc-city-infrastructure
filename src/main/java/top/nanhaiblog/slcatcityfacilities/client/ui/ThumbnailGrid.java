package top.nanhaiblog.slcatcityfacilities.client.ui;

import static top.nanhaiblog.slcatcityfacilities.client.UiText.text;
import java.util.function.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** 照片式缩略图网格：卡片自适应列数，缩略图在上、名称在下；单击选择、双击激活，方向键在网格内移动。 */
public final class ThumbnailGrid extends ScrollView {
    /** 页面提供的卡片绘制回调，在给定矩形内绘制第 index 项的缩略图。 */
    @FunctionalInterface public interface Painter { void paint(GuiGraphics g, int index, int x, int y, int width, int height); }
    private static final int GAP = 6, LABEL = 14;
    private final IntSupplier count;
    private final IntFunction<String> label;
    private final IntPredicate selected;
    private final IntConsumer choose, activate;
    private final Painter painter;
    private final int columns, cell;
    private int cursor;

    /** 目标卡片宽度 minCell 决定列数，实际宽度均分剩余空间；滚动位置由页面保存。 */
    public ThumbnailGrid(int x, int y, int width, int height, int minCell, IntSupplier count, IntFunction<String> label, IntPredicate selected,
                         IntConsumer choose, IntConsumer activate, Painter painter, int scroll, IntConsumer scrollChanged) {
        super(x, y, width, height, text("list"), scroll, scrollChanged);
        this.count = count; this.label = label; this.selected = selected; this.choose = choose; this.activate = activate; this.painter = painter;
        int usable = width - SCROLLBAR_WIDTH - GAP;
        columns = Math.max(1, usable / (minCell + GAP)); cell = usable / columns - GAP;
        clamp();
        for (int i = 0; i < count.getAsInt(); i++) if (selected.test(i)) { cursor = i; break; }
    }
    /** 单行高度：方形缩略图加名称行。 */
    private int rowHeight() { return cell + LABEL + GAP; }
    /** 内容高度按行数计算，末尾补一个间距。 */
    @Override protected long contentHeight() { return (long) ((count.getAsInt() + columns - 1) / columns) * rowHeight() + GAP; }
    /** 滚轮一格移动约一行。 */
    @Override protected int wheelStep() { return rowHeight(); }
    /** 搜索结果替换时清除旧光标和滚动位置，不重建搜索框或打断输入法。 */
    @Override public void resetView() { cursor = 0; super.resetView(); }
    /** 只绘制可见行的卡片；选中卡片主色描边，悬停卡片浅色底，名称省略。 */
    @Override protected void renderContent(GuiGraphics g, int mouseX, int mouseY, int view) {
        var font = Minecraft.getInstance().font;
        int first = Math.max(0, scroll / rowHeight() * columns);
        for (int index = first; index < count.getAsInt(); index++) {
            int row = index / columns, column = index % columns;
            int x = getX() + GAP + column * (cell + GAP), y = getY() + GAP + row * rowHeight() - scroll;
            if (y > getY() + getHeight()) break;
            boolean chosen = selected.test(index), hover = isMouseOver(mouseX, mouseY) && mouseX >= x && mouseX < x + cell && mouseY >= y && mouseY < y + cell + LABEL;
            Theme.soft(g, x, y, cell, cell + LABEL, chosen ? Theme.ACCENT_SOFT : hover ? Theme.CONTROL_HOVER : Theme.CONTROL);
            Theme.checker(g, x + 3, y + 3, cell - 6, cell - 6);
            painter.paint(g, index, x + 4, y + 4, cell - 8, cell - 8);
            g.drawString(font, Theme.elide(font, label.apply(index), cell - 6), x + 3, y + cell + 2, chosen ? Theme.TEXT : 0xFFC9D1DB, false);
            if (chosen) { Theme.outline(g, x, y, cell, cell + LABEL, Theme.ACCENT); Theme.outline(g, x + 1, y + 1, cell - 2, cell + LABEL - 2, Theme.ACCENT); }
            else if (isFocused() && index == cursor) Theme.outline(g, x, y, cell, cell + LABEL, Theme.ACCENT_TEXT);
        }
    }
    /** 由坐标求卡片序号，卡片之间的空隙不命中。 */
    @Override protected void clickContent(double mouseX, double mouseY, int modifiers, boolean doubleClick) {
        int localX = (int) mouseX - getX() - GAP, localY = (int) mouseY - getY() - GAP + scroll;
        if (localX < 0 || localY < 0) return;
        int column = localX / (cell + GAP), row = localY / rowHeight();
        if (column >= columns || localX % (cell + GAP) >= cell || localY % rowHeight() >= cell + LABEL) return;
        int index = row * columns + column;
        if (index < 0 || index >= count.getAsInt()) return;
        cursor = index; choose.accept(index);
        if (doubleClick) activate.accept(index);
    }
    /** 四向键移动、回车或空格选择；动态结果缩短时先限制旧光标，空结果不触发选择或插入。 */
    @Override protected boolean key(int key, int modifiers) {
        int total = count.getAsInt(); if (total == 0) return false;
        cursor = net.minecraft.util.Mth.clamp(cursor, 0, total - 1);
        if (key >= 262 && key <= 265) {
            int next = switch (key) { case 262 -> cursor + 1; case 263 -> cursor - 1; case 264 -> cursor + columns; default -> cursor - columns; };
            cursor = net.minecraft.util.Mth.clamp(next, 0, total - 1);
            int top = GAP + cursor / columns * rowHeight(); ensureVisible(top - GAP, top + cell + LABEL + GAP);
            setMessage(Component.literal(label.apply(cursor))); return true;
        }
        if (key == 257 || key == 32) { if (selected.test(cursor)) activate.accept(cursor); else choose.accept(cursor); return true; }
        return false;
    }
}
