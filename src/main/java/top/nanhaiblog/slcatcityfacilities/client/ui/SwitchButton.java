package top.nanhaiblog.slcatcityfacilities.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** 开关按钮：左侧名称、右侧滑块，直观表示开/关；旁白沿用完整的“名称 · 状态”消息。 */
public final class SwitchButton extends Button {
    private final Component caption;
    private final boolean on;
    /** message 为包含状态的完整旁白文本，caption 为界面上显示的名称。 */
    public SwitchButton(int x, int y, int width, int height, Component message, Component caption, boolean on, Runnable action) {
        super(x, y, width, height, message, ignored -> action.run(), DEFAULT_NARRATION);
        this.caption = caption; this.on = on;
    }
    /** 浅色底板上绘制名称与滑轨，开启时滑轨为主色、滑块居右；禁用时整体弱化。 */
    @Override
    //? if >=1.21.11 {
    protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float tick) {
    //?} else {
    /*protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float tick) {
    *///?}
        var font = Minecraft.getInstance().font;
        Theme.soft(g, getX(), getY(), getWidth(), getHeight(), active && isHovered() ? Theme.CONTROL_HOVER : Theme.CONTROL);
        if (isFocused() && active) Theme.outline(g, getX(), getY(), getWidth(), getHeight(), Theme.ACCENT_TEXT);
        int trackW = 18, trackH = 10, trackX = getX() + getWidth() - trackW - 5, trackY = getY() + (getHeight() - trackH) / 2;
        int track = !active ? Theme.PANEL : on ? Theme.ACCENT : 0xFF46505D;
        Theme.soft(g, trackX, trackY, trackW, trackH, track);
        int knob = trackX + (on ? trackW - 8 : 2);
        Theme.soft(g, knob, trackY + 2, 6, trackH - 4, active ? 0xFFFFFFFF : Theme.FAINT);
        g.drawString(font, Theme.elide(font, caption.getString(), getWidth() - trackW - 14), getX() + 6, getY() + (getHeight() - 8) / 2, active ? Theme.TEXT : Theme.FAINT, false);
    }
}
