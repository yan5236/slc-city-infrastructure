package top.nanhaiblog.slcattrafficlights.client;

import net.minecraft.client.gui.GuiGraphics;
import top.nanhaiblog.slcattrafficlights.client.ui.Theme;

/** 删除或覆盖草稿的简短确认；取消始终返回原页面对象。 */
public final class ConfirmationScreen extends ModernScreen {
    private final ModernScreen parent;
    private final String message;
    private final Runnable confirm;
    /** 确认动作由原页面提供，不复制设备草稿。 */
    public ConfirmationScreen(ModernScreen parent, String message, Runnable confirm) {
        super("确认操作", parent.session); this.parent = parent; this.message = message; this.confirm = confirm;
    }
    /** 用户确认后先恢复原页面，再发送操作，使结果反馈仍有接收者。 */
    @Override protected void init() {
        super.init(); button("确认", left + 10, footer, 100, true, () -> { minecraft.setScreen(parent); confirm.run(); });
        button("取消", left + panelWidth - 110, footer, 100, false, this::onClose);
    }
    /** 在面板内绘制自动换行的短确认文本。 */
    @Override public void render(GuiGraphics g, int x, int y, float partialTick) {
        super.render(g, x, y, partialTick);
        g.drawWordWrap(font, net.minecraft.network.chat.Component.literal(message), left + 12, top + 48, panelWidth - 24, Theme.TEXT);
    }
    /** 关闭确认等同取消，不执行目录变更。 */
    @Override public void onClose() { minecraft.setScreen(parent); }
}
