package top.nanhaiblog.slcatcityfacilities.client.ui;

import static top.nanhaiblog.slcatcityfacilities.client.UiText.text;
import java.util.function.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * 图层列表：每行显示类型图标、名称、组合标记以及可直接点击的显隐与锁定开关。
 * 单击单选，Ctrl 单击增减选择，Shift 单击按锚点连续多选；键盘上下移动，Shift+方向扩展选区。
 */
public final class LayerList extends ScrollView {
    /** 页面提供的图层视图；行号 0 为最上层。 */
    public interface Model {
        /** 图层数量。 */
        int count();
        /** 显示名称。 */
        String name(int row);
        /** 类型图标。 */
        Icon icon(int row);
        /** 是否可见。 */
        boolean visible(int row);
        /** 是否锁定。 */
        boolean locked(int row);
        /** 组合身份，空字符串表示未组合。 */
        String group(int row);
        /** 是否已选中。 */
        boolean selected(int row);
        /** 选择操作：modifiers 含 SHIFT/CONTROL 位，anchor 为连续选择的起点行。 */
        void select(int row, int anchor, int modifiers);
        /** 切换显隐。 */
        void toggleVisible(int row);
        /** 切换锁定。 */
        void toggleLocked(int row);
    }
    public static final int ROW_HEIGHT = 20;
    private static final int TOGGLE = 16;
    private final Model model;
    private int cursor, anchor;

    /** 滚动位置由页面保存；初始光标落在第一个已选行。 */
    public LayerList(int x, int y, int width, int height, Model model, int scroll, IntConsumer scrollChanged) {
        super(x, y, width, height, text("list"), scroll, scrollChanged);
        this.model = model; clamp();
        for (int i = 0; i < model.count(); i++) if (model.selected(i)) { cursor = anchor = i; break; }
    }
    /** 更新复用列表的视口高度；直接写原生受保护尺寸，兼容没有公开 setHeight 的 1.20.1。 */
    public void setViewportHeight(int height) { this.height = height; }
    /** 行数乘行高。 */
    @Override protected long contentHeight() { return (long) model.count() * ROW_HEIGHT; }
    /** 滚轮一格三行。 */
    @Override protected int wheelStep() { return ROW_HEIGHT * 3; }
    /** 显隐、锁定按钮在行尾右侧，命中与绘制共用位置。 */
    private int lockX(int view) { return getX() + view - TOGGLE - 3; }
    /** 显隐按钮位于锁定按钮左侧。 */
    private int eyeX(int view) { return lockX(view) - TOGGLE - 1; }
    /** 绘制可见行；隐藏图层名称弱化，锁定图层显示锁图标，组合成员左侧显示连接线。 */
    @Override protected void renderContent(GuiGraphics g, int mouseX, int mouseY, int view) {
        var font = Minecraft.getInstance().font;
        for (int row = scroll / ROW_HEIGHT; row < model.count() && (long) row * ROW_HEIGHT < scroll + (long) getHeight(); row++) {
            int y = getY() + row * ROW_HEIGHT - scroll, rowWidth = view - 4;
            boolean chosen = model.selected(row), hover = isMouseOver(mouseX, mouseY) && mouseX < getX() + view && mouseY >= y && mouseY < y + ROW_HEIGHT;
            if (chosen) Theme.soft(g, getX() + 2, y + 1, rowWidth, ROW_HEIGHT - 2, Theme.ACCENT_SOFT);
            else if (hover) Theme.soft(g, getX() + 2, y + 1, rowWidth, ROW_HEIGHT - 2, Theme.CONTROL);
            if (isFocused() && row == cursor) Theme.outline(g, getX() + 2, y + 1, rowWidth, ROW_HEIGHT - 2, Theme.ACCENT_TEXT);
            int x = getX() + 6;
            String group = model.group(row);
            if (!group.isEmpty()) {
                boolean above = row > 0 && group.equals(model.group(row - 1)), below = row + 1 < model.count() && group.equals(model.group(row + 1));
                int color = 0xFF000000 | (group.hashCode() & 0x7F7F7F) | 0x404040;
                g.fill(x, above ? y : y + 4, x + 2, below ? y + ROW_HEIGHT : y + ROW_HEIGHT - 4, color);
                x += 5;
            }
            boolean shown = model.visible(row), locked = model.locked(row);
            int textColor = !shown ? Theme.FAINT : chosen ? Theme.TEXT : 0xFFC9D1DB;
            Theme.icon(g, model.icon(row), x, y + (ROW_HEIGHT - Icon.SIZE) / 2, chosen ? Theme.ACCENT_TEXT : Theme.MUTED);
            x += Icon.SIZE + 5;
            g.drawString(font, Theme.elide(font, model.name(row), eyeX(view) - x - 2), x, y + (ROW_HEIGHT - 8) / 2, textColor, false);
            toggle(g, eyeX(view), y, shown ? Icons.EYE : Icons.EYE_OFF, !shown, hover || !shown, mouseX, mouseY);
            toggle(g, lockX(view), y, locked ? Icons.LOCK : Icons.UNLOCK, locked, hover || locked, mouseX, mouseY);
        }
    }
    /** 行尾开关：非默认状态常亮，默认状态只在悬停行显示，减少视觉噪声。 */
    private void toggle(GuiGraphics g, int x, int y, Icon icon, boolean on, boolean shown, int mouseX, int mouseY) {
        if (!shown) return;
        boolean hover = mouseX >= x && mouseX < x + TOGGLE && mouseY >= y && mouseY < y + ROW_HEIGHT;
        if (hover) Theme.soft(g, x, y + 2, TOGGLE, ROW_HEIGHT - 4, Theme.CONTROL_HOVER);
        Theme.iconCentered(g, icon, x, y, TOGGLE, ROW_HEIGHT, on ? Theme.WARNING : hover ? Theme.TEXT : Theme.MUTED);
    }
    /** 行尾按钮直接切换状态，不改变选择；其余位置按修饰键选择。 */
    @Override protected void clickContent(double mouseX, double mouseY, int modifiers, boolean doubleClick) {
        int row = (scroll + (int) (mouseY - getY())) / ROW_HEIGHT;
        if (row < 0 || row >= model.count()) return;
        int view = viewWidth();
        if (mouseX >= lockX(view) && mouseX < lockX(view) + TOGGLE) { model.toggleLocked(row); return; }
        if (mouseX >= eyeX(view) && mouseX < eyeX(view) + TOGGLE) { model.toggleVisible(row); return; }
        cursor = row;
        model.select(row, anchor, modifiers);
        if ((modifiers & SHIFT) == 0) anchor = row;
    }
    /** 上下键移动并单选，Shift 扩展连续选区，Ctrl+空格切换当前行，回车单选当前行。 */
    @Override protected boolean key(int key, int modifiers) {
        if (model.count() == 0) return false;
        if (key == 264 || key == 265) {
            cursor = net.minecraft.util.Mth.clamp(cursor + (key == 264 ? 1 : -1), 0, model.count() - 1);
            ensureVisible(cursor * ROW_HEIGHT, cursor * ROW_HEIGHT + ROW_HEIGHT);
            model.select(cursor, anchor, modifiers & SHIFT);
            if ((modifiers & SHIFT) == 0) anchor = cursor;
            setMessage(Component.literal(model.name(cursor))); return true;
        }
        if (key == 257 || key == 32) {
            model.select(cursor, anchor, (modifiers & CONTROL) != 0 ? CONTROL : 0);
            anchor = cursor; return true;
        }
        return false;
    }
}
