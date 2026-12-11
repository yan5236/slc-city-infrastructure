package top.nanhaiblog.slcatcityfacilities.client.ui;

import static top.nanhaiblog.slcatcityfacilities.client.UiText.text;
import java.util.function.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** 只绘制可见行的单选滚动列表，裁剪、命中与键盘选择使用同一窗口。 */
public final class RowList extends ScrollView {
    private final IntSupplier count;
    private final IntFunction<String> label;
    private final IntPredicate selected;
    private final IntConsumer choose;
    private int cursor;
    public static final int ROW_HEIGHT = 24;
    /** 外部草稿持有像素滚动位置，页面重建和缩放后可恢复。 */
    public RowList(int x, int y, int width, int height, IntSupplier count, IntFunction<String> label,
                   IntPredicate selected, IntConsumer choose, int scroll, IntConsumer scrollChanged) {
        super(x, y, width, height, text("list"), scroll, scrollChanged);
        this.count = count; this.label = label; this.selected = selected; this.choose = choose;
        clamp(); cursor = Math.min(this.scroll / ROW_HEIGHT, Math.max(0, count.getAsInt() - 1));
        for (int i = this.scroll / ROW_HEIGHT; i < count.getAsInt() && (long) i * ROW_HEIGHT < this.scroll + (long) getHeight(); i++) if (selected.test(i)) cursor = i;
    }
    /** 行数乘行高即内容高度。 */
    @Override protected long contentHeight() { return (long) count.getAsInt() * ROW_HEIGHT; }
    /** 滚轮一格移动三行。 */
    @Override protected int wheelStep() { return ROW_HEIGHT * 3; }
    /** 搜索替换列表后回到第一项，避免旧光标在新结果中指向另一条记录。 */
    @Override public void resetView() { cursor = 0; super.resetView(); }
    /** 选中行使用弱化主色底与左侧色条，悬停行浅色提示，长名称省略。 */
    @Override protected void renderContent(GuiGraphics g, int mouseX, int mouseY, int view) {
        var font = Minecraft.getInstance().font; int rowWidth = view - 4;
        for (int index = scroll / ROW_HEIGHT; index < count.getAsInt() && (long) index * ROW_HEIGHT < scroll + (long) getHeight(); index++) {
            int y = getY() + index * ROW_HEIGHT - scroll;
            boolean chosen = selected.test(index), hover = isMouseOver(mouseX, mouseY) && mouseX < getX() + rowWidth && mouseY >= y && mouseY < y + ROW_HEIGHT;
            if (chosen) { Theme.soft(g, getX() + 2, y + 2, rowWidth, ROW_HEIGHT - 2, Theme.ACCENT_SOFT); g.fill(getX() + 2, y + 5, getX() + 4, y + ROW_HEIGHT - 3, Theme.ACCENT); }
            else if (hover) Theme.soft(g, getX() + 2, y + 2, rowWidth, ROW_HEIGHT - 2, Theme.CONTROL);
            if (isFocused() && index == cursor) Theme.outline(g, getX() + 2, y + 2, rowWidth, ROW_HEIGHT - 2, Theme.ACCENT_TEXT);
            g.drawString(font, Theme.elide(font, label.apply(index), rowWidth - 14), getX() + 9, y + 9, chosen ? Theme.TEXT : 0xFFC9D1DB, false);
        }
    }
    /** 按滚动后的纵坐标换算行号，部分可见的行同样可点。 */
    @Override protected void clickContent(double x, double y, int modifiers, boolean doubleClick) {
        int index = (scroll + (int) (y - getY())) / ROW_HEIGHT;
        if (index >= 0 && index < count.getAsInt()) { cursor = index; choose.accept(index); }
    }
    /** 上下键选择并滚入视野，回车或空格激活当前行。 */
    @Override protected boolean key(int key, int modifiers) {
        if (count.getAsInt() == 0) return false;
        if (key == 264 || key == 265) {
            cursor = net.minecraft.util.Mth.clamp(cursor + (key == 264 ? 1 : -1), 0, count.getAsInt() - 1);
            ensureVisible(cursor * ROW_HEIGHT, cursor * ROW_HEIGHT + ROW_HEIGHT); setMessage(Component.literal(label.apply(cursor))); return true;
        }
        if (key == 257 || key == 32) { choose.accept(Math.min(cursor, count.getAsInt() - 1)); return true; }
        return false;
    }
}
