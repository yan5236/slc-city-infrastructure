package top.nanhaiblog.slcattrafficlights.client;

/** 读取长方案时使用的小页面，读取失败可刷新或取消。 */
public final class LoadingScreen extends ModernScreen {
    /** 会话由服务端打开快照建立。 */
    public LoadingScreen(EditorSession session) { super("读取配置", session); }
    /** 固定底栏，错误沿用共同短提示。 */
    @Override protected void init() {
        super.init(); button("刷新", left + 8, footer, 80, false, session::refresh);
        button("取消", left + panelWidth - 88, footer, 80, false, this::onClose);
    }
}
