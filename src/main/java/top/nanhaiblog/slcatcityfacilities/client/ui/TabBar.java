package top.nanhaiblog.slcatcityfacilities.client.ui;

import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.network.chat.Component;
//? if >=1.21.11 {
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
//?}

/** 独立页签控件：分段胶囊样式，等宽分区，选中段高亮；可附带图标，窄宽度时只显示图标。 */
public final class TabBar extends AbstractWidget {
    private final List<Component> labels;
    private final List<Icon> icons;
    private final IntConsumer choose;
    private int selected;
    /** 页签共享一个键盘焦点；回调负责切换内容，选中索引必须在标签范围内。 */
    public TabBar(int x, int y, int width, int height, List<Component> labels, int selected, IntConsumer choose) {
        this(x, y, width, height, labels, List.of(), selected, choose);
    }
    /** 带图标的页签，图标列表为空或长度与标签一致。 */
    public TabBar(int x, int y, int width, int height, List<Component> labels, List<Icon> icons, int selected, IntConsumer choose) {
        super(x, y, width, height, labels.get(selected));
        this.labels = List.copyOf(labels); this.icons = List.copyOf(icons); this.selected = selected; this.choose = choose;
    }
    /** 轨道底色上浮起选中段；悬停段使用浅色，键盘焦点在轨道外圈描边。 */
    @Override protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float tick) {
        Theme.soft(g, getX(), getY(), getWidth(), getHeight(), Theme.PANEL);
        for (int i = 0; i < labels.size(); i++) {
            int x = getX() + i * getWidth() / labels.size(), end = getX() + (i + 1) * getWidth() / labels.size();
            boolean hover = isMouseOver(mouseX, mouseY) && mouseX >= x && mouseX < end;
            if (i == selected) Theme.soft(g, x + 2, getY() + 2, end - x - 4, getHeight() - 4, Theme.CONTROL_HOVER);
            else if (hover) Theme.soft(g, x + 2, getY() + 2, end - x - 4, getHeight() - 4, Theme.CONTROL);
            int color = i == selected ? Theme.TEXT : Theme.MUTED;
            Icon icon = icons.isEmpty() ? null : icons.get(i);
            FlatButton.content(g, x, getY(), end - x, getHeight(), icon != null && end - x < 44 ? "" : labels.get(i).getString(), icon, color);
            if (i == selected) g.fill(x + 6, getY() + getHeight() - 3, end - 6, getY() + getHeight() - 2, Theme.ACCENT);
        }
        if (isFocused()) Theme.outline(g, getX(), getY(), getWidth(), getHeight(), Theme.ACCENT_TEXT);
    }
    /** 点击命中页签，重复点击当前页不重建内容。 */
    //? if >=1.21.11 {
    @Override public void onClick(MouseButtonEvent event, boolean doubleClick) { select((int) ((event.x() - getX()) * labels.size() / getWidth())); }
    //?} else if neoforge {
    /*@Override public void onClick(double x, double y, int button) { select((int) ((x - getX()) * labels.size() / getWidth())); }
    *///?} else {
    /*@Override public void onClick(double x, double y) { select((int) ((x - getX()) * labels.size() / getWidth())); }
    *///?}
    /** 左右方向键切换页签，其他按键保留给原生焦点遍历。 */
    //? if >=1.21.11 {
    @Override public boolean keyPressed(KeyEvent event) { return key(event.key()); }
    //?} else {
    /*@Override public boolean keyPressed(int key, int scan, int modifiers) { return key(key); }
    *///?}
    /** 只响应已聚焦页签栏，边界处保持当前页面。 */
    private boolean key(int key) {
        if (!isFocused() || key != 262 && key != 263) return false;
        select(Math.max(0, Math.min(labels.size() - 1, selected + (key == 262 ? 1 : -1)))); return true;
    }
    /** 同步选中语义后通知页面；回调可替换整个内容区域。 */
    private void select(int index) {
        if (index < 0 || index >= labels.size() || index == selected) return;
        selected = index; setMessage(labels.get(index)); choose.accept(index);
    }
    /** 旁白明确读出页签位置和左右键操作，不把标签描述成执行按钮。 */
    @Override protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, Component.translatable("gui.slcatcityfacilities.tabs", labels.get(selected), selected + 1, labels.size()));
        output.add(NarratedElementType.USAGE, Component.translatable("gui.slcatcityfacilities.tab_navigation"));
    }
}
