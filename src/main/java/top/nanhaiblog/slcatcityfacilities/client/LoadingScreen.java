package top.nanhaiblog.slcatcityfacilities.client;

import static top.nanhaiblog.slcatcityfacilities.client.UiText.text;

/** 读取长方案时使用的小页面，读取失败可刷新或取消。 */
public final class LoadingScreen extends ModernScreen {
    /** 会话由服务端打开快照建立。 */
    public LoadingScreen(EditorSession session) { super(text("loading"), session); }
    /** 固定底栏，错误沿用共同短提示。 */
    @Override protected void init() {
        super.init(); button(text("refresh"), left + 8, footer, 80, false, session::refresh);
        button(text("cancel"), left + panelWidth - 88, footer, 80, false, this::onClose);
    }
}
