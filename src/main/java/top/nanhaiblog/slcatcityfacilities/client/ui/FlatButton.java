package top.nanhaiblog.slcatcityfacilities.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** 保留原生按钮键盘、焦点和旁白行为，只替换绘制；支持图标、主次风格和选中态。 */
public final class FlatButton extends Button {
    /** 视觉层级：主要动作、普通动作、无底色、危险操作及分段选中项。 */
    public enum Style { PRIMARY, SECONDARY, GHOST, DANGER, SELECTED }
    private final Style style;
    private final Icon icon;
    /** 兼容旧调用：强调态即主要动作，否则为普通动作。 */
    public FlatButton(int x, int y, int width, Component label, boolean accent, Runnable action) {
        this(x, y, width, 20, label, null, accent ? Style.PRIMARY : Style.SECONDARY, action);
    }
    /** 明确尺寸、图标和风格；图标为空时只显示文字，宽度不足时只显示图标。 */
    public FlatButton(int x, int y, int width, int height, Component label, Icon icon, Style style, Runnable action) {
        super(x, y, width, height, label, ignored -> action.run(), DEFAULT_NARRATION);
        this.style = style; this.icon = icon;
    }
    /** 圆角底色、焦点描边及图标文字组合；禁用态降低对比但仍可读。 */
    @Override
    //? if >=1.21.11 {
    protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
    //?} else {
    /*protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
    *///?}
        boolean hover = active && isHovered();
        int background = switch (style) {
            case PRIMARY -> hover ? Theme.ACCENT_HOVER : Theme.ACCENT;
            case SECONDARY -> hover ? Theme.CONTROL_HOVER : Theme.CONTROL;
            case GHOST -> hover ? Theme.CONTROL : 0;
            case DANGER -> hover ? 0xFF5C2A31 : Theme.DANGER_SOFT;
            case SELECTED -> hover ? 0xFF24477A : Theme.ACCENT_SOFT;
        };
        if (!active) background = style == Style.GHOST ? 0 : Theme.PANEL;
        if (background != 0) Theme.soft(g, getX(), getY(), getWidth(), getHeight(), background);
        if (style == Style.SELECTED) Theme.outline(g, getX(), getY(), getWidth(), getHeight(), Theme.ACCENT);
        if (isFocused() && active) Theme.outline(g, getX(), getY(), getWidth(), getHeight(), Theme.ACCENT_TEXT);
        int color = !active ? Theme.FAINT : style == Style.DANGER ? Theme.DANGER : style == Style.SELECTED ? Theme.ACCENT_TEXT
                : style == Style.PRIMARY ? 0xFFFFFFFF : Theme.TEXT;
        content(g, getX(), getY(), getWidth(), getHeight(), getMessage().getString(), icon, color);
    }
    /** 图标与文字整体居中；带图标时文字放不下就只显示图标（名称保留在旁白与提示中），避免出现半截文字。 */
    static void content(GuiGraphics g, int x, int y, int w, int h, String text, Icon icon, int color) {
        var font = Minecraft.getInstance().font;
        int textY = y + (h - 8) / 2;
        if (icon == null) {
            g.drawCenteredString(font, Theme.elide(font, text, w - 8), x + w / 2, textY, color);
            return;
        }
        int room = w - Icon.SIZE - 12;
        if (room < 14 || text.isEmpty() || font.width(text) > room) { Theme.iconCentered(g, icon, x, y, w, h, color); return; }
        String shown = text;
        int total = Icon.SIZE + 4 + font.width(shown), start = x + (w - total) / 2;
        Theme.icon(g, icon, start, y + (h - Icon.SIZE) / 2, color);
        g.drawString(font, shown, start + Icon.SIZE + 4, textY, color, false);
    }
}
