package top.nanhaiblog.slcatcityfacilities.client.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
//? if >=1.21.11 {
import net.minecraft.client.input.MouseButtonEvent;
//?}

/**
 * 按行滚动的表单视口：控件按内容坐标登记，滚动时整体平移，未完整落入视口的行隐藏，
 * 因而小窗口下控件保持原尺寸而不是被压缩。滚动只停在行首，避免出现半截控件。
 * 本身不是控件，不参与焦点遍历，仅绘制说明文字和滚动条。
 */
public final class Form implements Renderable, GuiEventListener, NarratableEntry {
    private static final int GAP = 4, SCROLLBAR = 4;
    private final int x, y, width, height;
    private final List<Entry> entries = new ArrayList<>();
    private final List<Text> texts = new ArrayList<>();
    private final List<Integer> stops = new ArrayList<>();
    private final IntConsumer scrollChanged;
    private int cursor, scroll;
    private boolean dragging, focused;

    /** 登记的控件及其内容纵坐标；visible 记录页面期望的显示状态。 */
    private record Entry(AbstractWidget widget, int y, boolean visible) {}
    /** 视口内的说明文字，随滚动平移并按视口裁剪。 */
    private record Text(Component text, int x, int y, int width, int color) {}

    /** 视口位置固定；滚动位置由页面保存，重建控件后可恢复。 */
    public Form(int x, int y, int width, int height, int scroll, IntConsumer scrollChanged) {
        this.x = x; this.y = y; this.width = width; this.height = height; this.scroll = scroll; this.scrollChanged = scrollChanged;
    }
    /** 视口左侧横坐标，控件以此对齐。 */
    public int left() { return x; }
    /** 视口顶部，内容坐标零点对应的屏幕坐标。 */
    public int top() { return y; }
    /** 视口高度。 */
    public int height() { return height; }
    /** 内容可用宽度，右侧预留滚动条，避免出现滚动条后控件重新排版。 */
    public int inner() { return width - SCROLLBAR - 3; }
    /** 开始新的一行并返回其屏幕纵坐标（未滚动时），行首登记为滚动停靠点。 */
    public int row(int height) { int top = cursor; stops.add(top); cursor += height + GAP; return y + top; }
    /** 小节标题，强调色短文字，与下一行之间保持紧凑间距。 */
    public void section(Component title) {
        int top = cursor; stops.add(top); texts.add(new Text(title, x, top + 3, inner(), Theme.ACCENT_TEXT)); cursor += 14;
    }
    /** 额外留白，用于区分逻辑分组。 */
    public void space(int height) { cursor += height; }
    /** 在屏幕坐标绘制说明文字，纵坐标随表单滚动，宽度超出时省略。 */
    public void label(Component text, int textX, int textY, int textWidth, int color) { texts.add(new Text(text, textX, textY - y, textWidth, color)); }
    /** 随表单滚动的色块，颜色每帧读取，用于颜色字段的实时预览。 */
    public void swatch(int boxX, int boxY, int size, java.util.function.IntSupplier color) { swatches.add(new Swatch(boxX, boxY - y, size, color)); }
    private final List<Swatch> swatches = new ArrayList<>();
    /** 色块登记项。 */
    private record Swatch(int x, int y, int size, java.util.function.IntSupplier color) {}
    /** 登记已创建的控件，控件当前纵坐标视为未滚动时的屏幕坐标。 */
    public <T extends AbstractWidget> T add(T widget) { entries.add(new Entry(widget, widget.getY() - y, widget.visible)); return widget; }
    /** 全部行登记完成后限制滚动范围并摆放控件。 */
    public void finish() { scroll = clampToStop(scroll); apply(); }
    /** 内容超出视口时才可滚动。 */
    public boolean scrollable() { return cursor - GAP > height; }
    /** 视口完整范围，供页面把滚轮转交给表单。 */
    public boolean contains(double px, double py) { return px >= x && px < x + width && py >= y && py < y + height; }
    /** 滚动若干行；返回是否实际移动。 */
    public boolean scrollRows(int rows) {
        if (!scrollable() || rows == 0) return false;
        int index = stopIndex(scroll), target = Math.max(0, Math.min(stops.size() - 1, index + rows));
        int next = clampToStop(stops.get(target));
        if (next == scroll) return false;
        scroll = next; apply(); return true;
    }
    /** 把指定控件所在行滚入视口，用于键盘焦点和新增行。 */
    public void reveal(AbstractWidget widget) {
        for (var entry : entries) if (entry.widget == widget) {
            if (entry.y < scroll) scroll = clampToStop(entry.y);
            else if (entry.y + widget.getHeight() > scroll + height)
                for (int stop : stops) if (stop + height >= entry.y + widget.getHeight()) { scroll = clampToStop(stop); break; }
            apply(); return;
        }
    }
    /** 最大滚动位置取能完整显示末行的最小行首。 */
    private int maxScroll() {
        int content = cursor - GAP;
        for (int stop : stops) if (content - stop <= height) return stop;
        return stops.isEmpty() ? 0 : stops.get(stops.size() - 1);
    }
    /** 将任意位置吸附到不超过上限的最近行首。 */
    private int clampToStop(int value) {
        int limit = Math.min(value, maxScroll()), result = 0;
        for (int stop : stops) if (stop <= limit) result = stop;
        return result;
    }
    /** 当前滚动位置对应的行序号。 */
    private int stopIndex(int value) { int index = 0; for (int i = 0; i < stops.size(); i++) if (stops.get(i) <= value) index = i; return index; }
    /** 平移全部控件；只有完整落在视口内的控件可见、可点击和可获得焦点。 */
    private void apply() {
        scrollChanged.accept(scroll);
        for (var entry : entries) {
            int top = y + entry.y - scroll;
            entry.widget.setY(top);
            entry.widget.visible = entry.visible && top >= y && top + entry.widget.getHeight() <= y + height;
        }
    }
    /** 先绘制文字与滚动条，控件随后由屏幕按注册顺序绘制在上层。 */
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float tick) {
        var font = Minecraft.getInstance().font;
        g.enableScissor(x, y, x + width, y + height);
        for (var text : texts) {
            int top = y + text.y - scroll;
            if (top + 9 >= y && top <= y + height) g.drawString(font, Theme.elide(font, text.text.getString(), text.width), text.x, top, text.color, false);
        }
        for (var swatch : swatches) {
            int top = y + swatch.y - scroll;
            if (top < y || top + swatch.size > y + height) continue;
            Theme.checker(g, swatch.x, top, swatch.size, swatch.size);
            g.fill(swatch.x + 1, top + 1, swatch.x + swatch.size - 1, top + swatch.size - 1, swatch.color.getAsInt());
            Theme.outline(g, swatch.x, top, swatch.size, swatch.size, Theme.BORDER);
        }
        g.disableScissor();
        if (!scrollable()) return;
        int track = x + width - SCROLLBAR, content = cursor - GAP;
        int thumb = Math.max(12, height * height / Math.max(1, content));
        int thumbTop = y + (int) ((long) (height - thumb) * scroll / Math.max(1, maxScroll()));
        Theme.soft(g, track, y, SCROLLBAR, height, Theme.PANEL);
        Theme.soft(g, track, thumbTop, SCROLLBAR, thumb, dragging ? Theme.ACCENT : Theme.CONTROL_HOVER);
    }
    /** 只有滚动条区域响应鼠标，其余点击交给视口内的控件。 */
    @Override public boolean isMouseOver(double px, double py) {
        return scrollable() && px >= x + width - SCROLLBAR - 2 && px < x + width && py >= y && py < y + height;
    }
    //? if >=1.21.11 {
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) { return press(event.x(), event.y()); }
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) { return drag(event.y()); }
    @Override public boolean mouseReleased(MouseButtonEvent event) { return release(); }
    //?} else {
    /*@Override public boolean mouseClicked(double px, double py, int button) { return press(px, py); }
    @Override public boolean mouseDragged(double px, double py, int button, double dx, double dy) { return drag(py); }
    @Override public boolean mouseReleased(double px, double py, int button) { return release(); }
    *///?}
    /** 按下滚动条开始拖动并立即跳转。 */
    private boolean press(double px, double py) { if (!isMouseOver(px, py)) return false; dragging = true; dragTo(py); return true; }
    /** 拖动中持续跟随指针。 */
    private boolean drag(double py) { if (!dragging) return false; dragTo(py); return true; }
    /** 松开鼠标结束拖动。 */
    private boolean release() { boolean was = dragging; dragging = false; return was; }
    /** 指针位置按比例映射为滚动位置并吸附到行首。 */
    private void dragTo(double mouseY) {
        double ratio = Math.max(0, Math.min(1, (mouseY - y) / Math.max(1, height)));
        scroll = clampToStop((int) Math.round(ratio * maxScroll())); apply();
    }
    /** 焦点状态只为满足事件接口，表单不接受键盘焦点。 */
    @Override public void setFocused(boolean value) { focused = value; }
    /** 返回事件接口要求的焦点状态。 */
    @Override public boolean isFocused() { return focused; }
    /** 容器不参与旁白，内部控件各自报告。 */
    @Override public NarrationPriority narrationPriority() { return NarrationPriority.NONE; }
    /** 不输出旁白内容。 */
    @Override public void updateNarration(NarrationElementOutput output) {}
    /** 旁白遍历跳过容器。 */
    @Override public boolean isActive() { return false; }
}
