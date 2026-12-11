package top.nanhaiblog.slcatcityfacilities.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** 循环取值按钮：左侧弱化名称、右侧当前值与箭头，点击切换到下一个值；旁白使用完整消息。 */
public final class ValueButton extends Button {
    private final Component caption, value;
    /** caption 可为空，此时只在左侧显示取值。 */
    public ValueButton(int x, int y, int width, int height, Component message, Component caption, Component value, Runnable action) {
        super(x, y, width, height, message, ignored -> action.run(), DEFAULT_NARRATION);
        this.caption = caption; this.value = value;
    }
    /** 名称省略优先保证取值完整可读。 */
    @Override
    //? if >=1.21.11 {
    protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float tick) {
    //?} else {
    /*protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float tick) {
    *///?}
        var font = Minecraft.getInstance().font;
        Theme.soft(g, getX(), getY(), getWidth(), getHeight(), active && isHovered() ? Theme.CONTROL_HOVER : Theme.CONTROL);
        if (isFocused() && active) Theme.outline(g, getX(), getY(), getWidth(), getHeight(), Theme.ACCENT_TEXT);
        int textY = getY() + (getHeight() - 8) / 2, right = getX() + getWidth() - 4;
        Theme.icon(g, Icons.CHEVRON_RIGHT, right - Icon.SIZE + 2, getY() + (getHeight() - Icon.SIZE) / 2, active ? Theme.MUTED : Theme.FAINT);
        right -= Icon.SIZE + 1;
        int room = right - getX() - 8;
        if (caption == null) { g.drawString(font, Theme.elide(font, value.getString(), room), getX() + 6, textY, active ? Theme.TEXT : Theme.FAINT, false); return; }
        String shown = Theme.elide(font, value.getString(), Math.max(room / 2, room - font.width(caption) - 8));
        g.drawString(font, shown, right - font.width(shown), textY, active ? Theme.TEXT : Theme.FAINT, false);
        g.drawString(font, Theme.elide(font, caption.getString(), room - font.width(shown) - 6), getX() + 6, textY, active ? Theme.MUTED : Theme.FAINT, false);
    }
}
