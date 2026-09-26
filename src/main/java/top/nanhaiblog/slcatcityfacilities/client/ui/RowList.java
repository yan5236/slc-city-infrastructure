package top.nanhaiblog.slcatcityfacilities.client.ui;

import static top.nanhaiblog.slcatcityfacilities.client.UiText.text;
import java.util.function.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
//? if >=1.21.11 {
import net.minecraft.client.input.KeyEvent;
//?}
//? if >=1.21.11 {
import net.minecraft.client.input.MouseButtonEvent;
//?}
import net.minecraft.network.chat.Component;

/** 只绘制可见行的滚动列表，裁剪、命中与键盘选择使用同一窗口。 */
public final class RowList extends AbstractWidget {
    private final IntSupplier count;
    private final IntFunction<String> label;
    private final IntPredicate selected;
    private final IntConsumer choose;
    private final IntConsumer scrollChanged;
    private int scroll;
    private int cursor;
    private boolean dragging;
    private double dragOffset;
    private static final int SCROLLBAR_WIDTH = 10;
    public static final int ROW_HEIGHT = 24;
    /** 外部草稿持有像素滚动位置，页面重建和缩放后可恢复。 */
    public RowList(int x, int y, int width, int height, IntSupplier count, IntFunction<String> label,
                   IntPredicate selected, IntConsumer choose, int scroll, IntConsumer scrollChanged) {
        super(x, y, width, height, text("list"));
        this.count = count; this.label = label; this.selected = selected; this.choose = choose;
        this.scroll = scroll; this.scrollChanged = scrollChanged;
        clamp(); cursor = Math.min(scroll / ROW_HEIGHT, Math.max(0, count.getAsInt() - 1));
        for (int i = scroll / ROW_HEIGHT; i < count.getAsInt() && (long) i * ROW_HEIGHT < scroll + (long) getHeight(); i++) if (selected.test(i)) cursor = i;
    }
    /** 内容高度减去视口高度得到像素滚动上限，末行底部恰好贴齐视口。 */
    private int maxScroll() { return (int) Math.min(Integer.MAX_VALUE, Math.max(0L, (long) count.getAsInt() * ROW_HEIGHT - getHeight())); }
    /** 限制滚动范围并把位置写回页面状态。 */
    private void clamp() { scroll = net.minecraft.util.Mth.clamp(scroll, 0, maxScroll()); scrollChanged.accept(scroll); }
    /** 仅绘制可见行，长名称省略且任何内容均不能覆盖固定底栏。 */
    @Override protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        clamp(); Theme.panel(g, getX(), getY(), getWidth(), getHeight(), Theme.PANEL);
        g.enableScissor(getX(), getY(), getX() + getWidth(), getY() + getHeight());
        var font = Minecraft.getInstance().font;
        for (int index = scroll / ROW_HEIGHT; index < count.getAsInt() && (long) index * ROW_HEIGHT < scroll + (long) getHeight(); index++) {
            int y = getY() + index * ROW_HEIGHT - scroll;
            if (selected.test(index) || isFocused() && index == cursor) Theme.panel(g, getX() + 2, y + 2, getWidth() - SCROLLBAR_WIDTH - 4, 21, Theme.ACCENT);
            g.drawString(font, Theme.elide(font, label.apply(index), getWidth() - SCROLLBAR_WIDTH - 14), getX() + 7, y + 8, Theme.TEXT, false);
        }
        if (maxScroll() > 0) {
            int track = getX() + getWidth() - SCROLLBAR_WIDTH;
            g.fill(track, getY(), getX() + getWidth(), getY() + getHeight(), Theme.BACKGROUND);
            g.fill(track + 2, thumbTop(), getX() + getWidth() - 2, thumbTop() + thumbSize(), dragging ? Theme.ACCENT : Theme.MUTED);
        }
        g.disableScissor();
    }
    /** 鼠标只命中当前可见行，屏幕外条目没有隐形点击区。 */
    //? if >=1.21.11 {
    @Override public void onClick(MouseButtonEvent event, boolean doubleClick) { clickAt(event.x(), event.y()); }
    //?} else if neoforge {
    /*@Override public void onClick(double x, double y, int button) { clickAt(x, y); }
    *///?} else {
    /*@Override public void onClick(double x, double y) { clickAt(x, y); }
    *///?}
    /** 各版本事件统一为坐标，列表命中与拖动规则只实现一次。 */
    private void clickAt(double mouseX, double mouseY) {
        clamp(); dragging = false;
        if (mouseX >= getX() + getWidth() - SCROLLBAR_WIDTH && maxScroll() > 0) {
            dragging = true;
            dragOffset = mouseY >= thumbTop() && mouseY < thumbTop() + thumbSize() ? mouseY - thumbTop() : thumbSize() / 2.0;
            dragTo(mouseY); return;
        }
        if (!isMouseOver(mouseX, mouseY)) return;
        int index = (scroll + (int) (mouseY - getY())) / ROW_HEIGHT;
        if (index >= 0 && index < count.getAsInt()) { cursor = index; choose.accept(index); }
    }
    /** 滑块至少八像素；绘制和命中共用同一尺寸。 */
    private int thumbSize() { return Math.min(getHeight(), Math.max(8, (int) ((long) getHeight() * getHeight() / Math.max(1L, (long) count.getAsInt() * ROW_HEIGHT)))); }
    /** 将像素偏移映射为滑块顶部，首尾行分别对齐轨道两端。 */
    private int thumbTop() { return getY() + (int) ((long) (getHeight() - thumbSize()) * scroll / Math.max(1, maxScroll())); }
    /** 保留鼠标在滑块内的抓取位置，移出控件后仍夹紧到首尾行。 */
    private void dragTo(double mouseY) {
        int travel = getHeight() - thumbSize();
        scroll = travel <= 0 ? 0 : (int) Math.round(net.minecraft.util.Mth.clamp((mouseY - getY() - dragOffset) / travel, 0.0, 1.0)
                * maxScroll());
        clamp();
    }
    /** 原生控件转发拖动事件；拖动滑块只改变视口，不激活灯组或阶段。 */
    //? if >=1.21.11 {
    @Override protected void onDrag(MouseButtonEvent event, double dx, double dy) { if (dragging) dragTo(event.y()); }
    //?} else {
    /*@Override protected void onDrag(double x, double y, double dx, double dy) { if (dragging) dragTo(y); }
    *///?}
    /** 松开鼠标立即结束拖动，不让后续普通行操作沿用抓取状态。 */
    //? if >=1.21.11 {
    @Override public void onRelease(MouseButtonEvent event) { dragging = false; }
    //?} else {
    /*@Override public void onRelease(double x, double y) { dragging = false; }
    *///?}
    /** 滚轮按像素移动，保留触控板小幅滚动输入，超过边界保持原位置。 */
    //? if >=1.20.4 {
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
    //?} else {
    /*@Override public boolean mouseScrolled(double x, double y, double vertical) {
    *///?}
        if (!isMouseOver(x, y)) return false; scroll = (int) net.minecraft.util.Mth.clamp(Math.round(scroll - vertical * ROW_HEIGHT * 3), 0L, maxScroll()); clamp(); return true;
    }
    /** 上下键选择并滚入视野，回车或空格激活当前行。 */
    //? if >=1.21.11 {
    @Override public boolean keyPressed(KeyEvent event) { return selectWithKey(event.key()); }
    //?} else {
    /*@Override public boolean keyPressed(int key, int scan, int modifiers) { return selectWithKey(key); }
    *///?}
    /** 共用键盘选择算法，事件签名差异不影响当前行与滚动同步。 */
    private boolean selectWithKey(int key) {
        if (!isFocused() || count.getAsInt() == 0) return false;
        if (key == 264 || key == 265) {
            cursor = net.minecraft.util.Mth.clamp(cursor + (key == 264 ? 1 : -1), 0, count.getAsInt() - 1);
            int rowTop = cursor * ROW_HEIGHT;
            if (rowTop < scroll) scroll = rowTop;
            if (rowTop + ROW_HEIGHT > scroll + getHeight()) scroll = rowTop + ROW_HEIGHT - getHeight();
            clamp(); setMessage(Component.literal(label.apply(cursor))); return true;
        }
        if (key == 257 || key == 32) { choose.accept(Math.min(cursor, count.getAsInt() - 1)); return true; }
        return false;
    }
    /** 复用控件旁白，报告当前选中行。 */
    @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
}
