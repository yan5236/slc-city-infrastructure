package top.nanhaiblog.slcatcityfacilities.client.ui;

import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
//? if >=1.21.11 {
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//?}
import net.minecraft.network.chat.Component;

/** 可滚动视图基类：像素滚动、滚动条拖动、滚轮与裁剪统一实现，子类只负责内容绘制和命中。 */
public abstract class ScrollView extends AbstractWidget {
    /** 修饰键位：与 GLFW 一致，旧版本由屏幕静态查询转换。 */
    public static final int SHIFT = 1, CONTROL = 2;
    protected static final int SCROLLBAR_WIDTH = 10;
    private final IntConsumer scrollChanged;
    protected int scroll;
    private boolean dragging;
    private double dragOffset;

    /** 外部草稿持有像素滚动位置，页面重建和缩放后可恢复。 */
    protected ScrollView(int x, int y, int width, int height, Component message, int scroll, IntConsumer scrollChanged) {
        super(x, y, width, height, message); this.scroll = scroll; this.scrollChanged = scrollChanged;
    }
    /** 内容总高度，单位像素。 */
    protected abstract long contentHeight();
    /** 滚轮一格移动的像素数。 */
    protected abstract int wheelStep();
    /** 在已裁剪的视口内绘制内容；viewWidth 已扣除可见滚动条。 */
    protected abstract void renderContent(GuiGraphics g, int mouseX, int mouseY, int viewWidth);
    /** 处理落在内容区内的点击，坐标为屏幕坐标。 */
    protected abstract void clickContent(double x, double y, int modifiers, boolean doubleClick);
    /** 处理已聚焦时的按键，返回是否消费。 */
    protected boolean key(int key, int modifiers) { return false; }

    /** 内容高度减去视口高度得到像素滚动上限，末行底部恰好贴齐视口。 */
    protected int maxScroll() { return (int) Math.min(Integer.MAX_VALUE, Math.max(0L, contentHeight() - getHeight())); }
    /** 限制滚动范围并把位置写回页面状态。 */
    protected void clamp() { scroll = net.minecraft.util.Mth.clamp(scroll, 0, maxScroll()); scrollChanged.accept(scroll); }
    /** 搜索结果替换后回到内容开头并同步页面滚动状态；子类同时重置自己的键盘光标。 */
    public void resetView() { scroll = 0; clamp(); }
    /** 可见内容宽度；出现滚动条时右侧预留轨道。 */
    protected int viewWidth() { return getWidth() - (maxScroll() > 0 ? SCROLLBAR_WIDTH : 0); }
    /** 将内容区间滚入视野，用于键盘移动和新增条目。 */
    protected void ensureVisible(int contentTop, int contentBottom) {
        if (contentTop < scroll) scroll = contentTop;
        if (contentBottom > scroll + getHeight()) scroll = contentBottom - getHeight();
        clamp();
    }
    /** 凹陷底色与描边、裁剪后的内容和细滚动条。 */
    @Override protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        clamp(); Theme.soft(g, getX(), getY(), getWidth(), getHeight(), 0xFF181D24);
        Theme.outline(g, getX(), getY(), getWidth(), getHeight(), isFocused() ? Theme.ACCENT : Theme.BORDER);
        g.enableScissor(getX() + 1, getY() + 1, getX() + getWidth() - 1, getY() + getHeight() - 1);
        renderContent(g, mouseX, mouseY, viewWidth());
        if (maxScroll() > 0) {
            int track = getX() + getWidth() - SCROLLBAR_WIDTH;
            g.fill(track + 3, getY() + 2, getX() + getWidth() - 3, getY() + getHeight() - 2, Theme.PANEL);
            Theme.soft(g, track + 3, thumbTop(), SCROLLBAR_WIDTH - 6, thumbSize(), dragging ? Theme.ACCENT : Theme.CONTROL_HOVER);
        }
        g.disableScissor();
    }
    /** 鼠标只命中当前可见内容，屏幕外条目没有隐形点击区。 */
    //? if >=1.21.11 {
    @Override public void onClick(MouseButtonEvent event, boolean doubleClick) { clickAt(event.x(), event.y(), event.modifiers(), doubleClick); }
    //?} else if neoforge {
    /*@Override public void onClick(double x, double y, int button) { clickAt(x, y, legacyModifiers(), legacyDouble(x, y)); }
    *///?} else {
    /*@Override public void onClick(double x, double y) { clickAt(x, y, legacyModifiers(), legacyDouble(x, y)); }
    *///?}
    //? if <1.21.11 {
    /*private long lastClick;
    private double lastX, lastY;
    /^* 旧版鼠标事件不携带修饰键，读取原生全局键盘状态。 ^/
    private static int legacyModifiers() {
        return (net.minecraft.client.gui.screens.Screen.hasShiftDown() ? SHIFT : 0) | (net.minecraft.client.gui.screens.Screen.hasControlDown() ? CONTROL : 0);
    }
    /^* 旧版没有双击标志，按原生同等的二百五十毫秒和位置容差判断。 ^/
    private boolean legacyDouble(double x, double y) {
        long now = System.currentTimeMillis(); boolean result = now - lastClick < 250 && Math.abs(x - lastX) < 4 && Math.abs(y - lastY) < 4;
        lastClick = result ? 0 : now; lastX = x; lastY = y; return result;
    }
    *///?}
    /** 各版本事件统一为坐标，滚动条拖动与内容命中只实现一次。 */
    private void clickAt(double mouseX, double mouseY, int modifiers, boolean doubleClick) {
        clamp(); dragging = false;
        if (mouseX >= getX() + getWidth() - SCROLLBAR_WIDTH && maxScroll() > 0) {
            dragging = true;
            dragOffset = mouseY >= thumbTop() && mouseY < thumbTop() + thumbSize() ? mouseY - thumbTop() : thumbSize() / 2.0;
            dragTo(mouseY); return;
        }
        if (!isMouseOver(mouseX, mouseY)) return;
        clickContent(mouseX, mouseY, modifiers, doubleClick);
    }
    /** 滑块至少八像素；绘制和命中共用同一尺寸。 */
    private int thumbSize() { return Math.min(getHeight(), Math.max(8, (int) ((long) getHeight() * getHeight() / Math.max(1L, contentHeight())))); }
    /** 将像素偏移映射为滑块顶部，首尾分别对齐轨道两端。 */
    private int thumbTop() { return getY() + (int) ((long) (getHeight() - thumbSize()) * scroll / Math.max(1, maxScroll())); }
    /** 保留鼠标在滑块内的抓取位置，移出控件后仍夹紧到首尾。 */
    private void dragTo(double mouseY) {
        int travel = getHeight() - thumbSize();
        scroll = travel <= 0 ? 0 : (int) Math.round(net.minecraft.util.Mth.clamp((mouseY - getY() - dragOffset) / travel, 0.0, 1.0) * maxScroll());
        clamp();
    }
    /** 原生控件转发拖动事件；拖动滑块只改变视口，不激活条目。 */
    //? if >=1.21.11 {
    @Override protected void onDrag(MouseButtonEvent event, double dx, double dy) { if (dragging) dragTo(event.y()); }
    //?} else {
    /*@Override protected void onDrag(double x, double y, double dx, double dy) { if (dragging) dragTo(y); }
    *///?}
    /** 松开鼠标立即结束拖动，不让后续普通操作沿用抓取状态。 */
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
        if (!isMouseOver(x, y)) return false;
        scroll = (int) net.minecraft.util.Mth.clamp(Math.round(scroll - vertical * wheelStep()), 0L, maxScroll()); clamp(); return true;
    }
    /** 键盘事件统一为键码与修饰键。 */
    //? if >=1.21.11 {
    @Override public boolean keyPressed(KeyEvent event) { return isFocused() && key(event.key(), event.modifiers()); }
    //?} else {
    /*@Override public boolean keyPressed(int key, int scan, int modifiers) { return isFocused() && key(key, modifiers); }
    *///?}
    /** 复用控件旁白，报告当前消息。 */
    @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
}
