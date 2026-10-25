package top.nanhaiblog.slcatcityfacilities.client;

import static top.nanhaiblog.slcatcityfacilities.client.UiText.text;
import net.minecraft.client.gui.GuiGraphics;
import top.nanhaiblog.slcatcityfacilities.client.ui.*;

/** 删除或覆盖草稿的简短确认；取消始终返回原页面对象。 */
public final class ConfirmationScreen extends ModernScreen {
    private final ModernScreen parent;
    private final net.minecraft.network.chat.Component message;
    private final Runnable confirm;
    /** 确认动作由原页面提供，不复制设备草稿。 */
    public ConfirmationScreen(ModernScreen parent, net.minecraft.network.chat.Component message, Runnable confirm) {
        super(text("confirm_title"), parent.session); this.parent = parent; this.message = message; this.confirm = confirm;
    }
    /** 对话框只需容纳一段说明。 */
    @Override protected int preferredWidth() { return 340; }
    /** 对话框高度随说明行数调整。 */
    @Override protected int preferredHeight() { return Math.max(110, 84 + font.split(message, 296).size() * 10); }
    /** 页眉警示图标。 */
    @Override protected Icon icon() { return Icons.INFO; }
    /** 用户确认后先恢复原页面，再发送操作，使结果反馈仍有接收者。 */
    @Override protected void init() {
        super.init();
        footerRight(text("cancel"), Icons.CLOSE, FlatButton.Style.SECONDARY, this::onClose);
        footerRight(text("confirm"), Icons.CHECK, FlatButton.Style.PRIMARY, () -> { minecraft.setScreen(parent); confirm.run(); });
    }
    /** 半透明遮罩下浮出对话框，说明文字自动换行。 */
    @Override public void render(GuiGraphics g, int x, int y, float partialTick) {
        g.fill(0, 0, width, height, Theme.SCRIM);
        super.render(g, x, y, partialTick);
        g.drawWordWrap(font, message, bodyLeft + 2, bodyTop + 4, bodyWidth - 4, Theme.TEXT);
    }
    /** 关闭确认等同取消，不执行目录变更。 */
    @Override public void onClose() { minecraft.setScreen(parent); }
}
