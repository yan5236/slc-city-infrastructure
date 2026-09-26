package top.nanhaiblog.slcatcityfacilities.client;

import static top.nanhaiblog.slcatcityfacilities.client.UiText.text;
import net.minecraft.client.gui.GuiGraphics;
import top.nanhaiblog.slcatcityfacilities.client.ui.Theme;

/** 删除或覆盖草稿的简短确认；取消始终返回原页面对象。 */
public final class ConfirmationScreen extends ModernScreen {
    private final ModernScreen parent;
    private final net.minecraft.network.chat.Component message;
    private final Runnable confirm;
    /** 确认动作由原页面提供，不复制设备草稿。 */
    public ConfirmationScreen(ModernScreen parent, net.minecraft.network.chat.Component message, Runnable confirm) {
        super(text("confirm_title"), parent.session); this.parent = parent; this.message = message; this.confirm = confirm;
    }
    /** 用户确认后先恢复原页面，再发送操作，使结果反馈仍有接收者。 */
    @Override protected void init() {
        super.init(); button(text("confirm"), left + 10, footer, 100, true, () -> { minecraft.setScreen(parent); confirm.run(); });
        button(text("cancel"), left + panelWidth - 110, footer, 100, false, this::onClose);
    }
    /** 在面板内绘制自动换行的短确认文本。 */
    @Override public void render(GuiGraphics g, int x, int y, float partialTick) {
        super.render(g, x, y, partialTick);
        g.drawWordWrap(font, message, left + 12, top + 48, panelWidth - 24, Theme.TEXT);
    }
    /** 关闭确认等同取消，不执行目录变更。 */
    @Override public void onClose() { minecraft.setScreen(parent); }
}
