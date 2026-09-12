package top.nanhaiblog.slcattrafficlights.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** 保留原生按钮键盘、焦点和旁白行为，只替换绘制。 */
public final class FlatButton extends Button {
    private final boolean accent;
    /** 明确尺寸和动作，强调态仅用于主要动作或选中项。 */
    public FlatButton(int x, int y, int width, String label, boolean accent, Runnable action) {
        super(x, y, width, 20, Component.literal(label), ignored -> action.run(), DEFAULT_NARRATION);
        this.accent = accent;
    }
    /** 扁平背景配合焦点描边，禁用态仍保持可读。 */
    @Override
    //? if >=1.21.11 {
    protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
    //?} else {
    /*protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
    *///?}
        int color = accent ? Theme.ACCENT : isHoveredOrFocused() ? 0xFF3A4758 : Theme.CONTROL;
        Theme.panel(g, getX(), getY(), getWidth(), getHeight(), active ? color : Theme.PANEL);
        if (isFocused()) g.fill(getX() + 5, getY() + getHeight() - 2, getX() + getWidth() - 5, getY() + getHeight() - 1, Theme.MUTED);
        var font = Minecraft.getInstance().font;
        g.drawCenteredString(font, Theme.elide(font, getMessage().getString(), getWidth() - 10), getX() + getWidth() / 2, getY() + 6, active ? Theme.TEXT : Theme.MUTED);
    }
}
