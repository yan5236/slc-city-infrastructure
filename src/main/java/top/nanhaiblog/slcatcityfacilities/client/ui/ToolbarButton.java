package top.nanhaiblog.slcatcityfacilities.client.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** 紧凑图标工具按钮：复用原生按钮输入和旁白，完整名称放在悬停提示里，可表示开关的按下态。 */
public final class ToolbarButton extends Button {
    private final Icon icon;
    private boolean toggled;
    /** 只有文字的旧式工具按钮，宽度足够时显示名称。 */
    public ToolbarButton(int x, int y, int width, Component label, Runnable action) { this(x, y, width, 18, label, null, action); }
    /** 图标工具按钮；宽度不足以容纳文字时自动只显示图标，名称仍在提示及旁白中。 */
    public ToolbarButton(int x, int y, int width, int height, Component label, Icon icon, Runnable action) {
        super(x, y, width, height, label, ignored -> action.run(), DEFAULT_NARRATION);
        this.icon = icon; setTooltip(Tooltip.create(label));
    }
    /** 标记开关类工具当前已开启，例如节点编辑、锁定与显隐。 */
    public ToolbarButton toggled(boolean value) { toggled = value; return this; }
    /** 无底色常态，悬停显示浅底，按下态使用弱化主色，与页签和普通按钮区分。 */
    @Override
    //? if >=1.21.11 {
    protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float tick) {
    //?} else {
    /*protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float tick) {
    *///?}
        if (toggled) Theme.soft(g, getX(), getY(), getWidth(), getHeight(), Theme.ACCENT_SOFT);
        else if (active && isHovered()) Theme.soft(g, getX(), getY(), getWidth(), getHeight(), Theme.CONTROL_HOVER);
        if (isFocused() && active) Theme.outline(g, getX(), getY(), getWidth(), getHeight(), Theme.ACCENT_TEXT);
        int color = !active ? Theme.FAINT : toggled ? Theme.ACCENT_TEXT : Theme.TEXT;
        String label = icon != null && getWidth() < 34 ? "" : getMessage().getString();
        FlatButton.content(g, getX(), getY(), getWidth(), getHeight(), label, icon, color);
    }
}
