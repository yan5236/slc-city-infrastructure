package top.nanhaiblog.slcatcityfacilities.client;

import static top.nanhaiblog.slcatcityfacilities.client.UiText.text;
import net.minecraft.client.gui.GuiGraphics;
import top.nanhaiblog.slcatcityfacilities.client.ui.*;

/** 读取长方案时使用的小页面，读取失败可刷新或取消。 */
public final class LoadingScreen extends ModernScreen {
    /** 会话由服务端打开快照建立。 */
    public LoadingScreen(EditorSession session) { super(text("loading"), session); }
    /** 小对话框即可。 */
    @Override protected int preferredWidth() { return 300; }
    /** 小对话框高度。 */
    @Override protected int preferredHeight() { return 110; }
    /** 页眉刷新图标。 */
    @Override protected Icon icon() { return Icons.REFRESH; }
    /** 固定底栏，错误沿用共同短提示。 */
    @Override protected void init() {
        super.init();
        footerIcon(text("refresh"), Icons.REFRESH, session::refresh);
        footerRight(text("cancel"), Icons.CLOSE, FlatButton.Style.SECONDARY, this::onClose);
    }
    /** 内容区绘制循环移动的进度条，读取期间给出可见反馈。 */
    @Override public void render(GuiGraphics g, int x, int y, float partialTick) {
        super.render(g, x, y, partialTick);
        int barY = bodyTop + bodyHeight / 2 - 2, segment = bodyWidth / 4;
        Theme.soft(g, bodyLeft, barY, bodyWidth, 4, Theme.PANEL);
        int offset = (int) (System.currentTimeMillis() / 8 % (bodyWidth + segment)) - segment;
        int start = Math.max(bodyLeft, bodyLeft + offset), end = Math.min(bodyLeft + bodyWidth, bodyLeft + offset + segment);
        if (end > start) Theme.soft(g, start, barY, end - start, 4, Theme.ACCENT);
    }
}
