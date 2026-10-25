package top.nanhaiblog.slcatcityfacilities.client;

import static top.nanhaiblog.slcatcityfacilities.client.UiText.text;
import java.util.function.Consumer;
import top.nanhaiblog.slcatcityfacilities.parking.ParkingLinks;
import top.nanhaiblog.slcatcityfacilities.control.InteractionRange;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import top.nanhaiblog.slcatcityfacilities.client.ui.*;

/** 配置页面共同布局与控件工厂，不持有目录或配时业务规则。 */
public abstract class ModernScreen extends Screen {
    public final EditorSession session;
    protected int left, top, panelWidth, panelHeight, footer;
    /** 每个页面共享当前设备会话，页面内部独立保存编辑草稿。 */
    protected ModernScreen(Component title, EditorSession session) { super(title); this.session = session; }
    /** 以三百二十乘二百四十为最小布局基准，底栏固定可访问。 */
    @Override protected void init() {
        panelWidth = Math.min(640, width - 16); panelHeight = Math.min(440, height - 16);
        left = (width - panelWidth) / 2; top = (height - panelHeight) / 2; footer = top + panelHeight - 28;
    }
    /** 创建统一外观的文字按钮，坐标由具体页面布局提供。 */
    protected FlatButton button(Component text, int x, int y, int w, boolean accent, Runnable action) {
        return addRenderableWidget(new FlatButton(x, y, w, text, accent, action));
    }
    /** 原生输入处理保留中文输入法，草稿在每次输入时同步。 */
    protected EditBox field(String text, int x, int y, int w, int max, Consumer<String> change) {
        EditBox box = new FlatEditBox(font, x, y, w);
        box.setMaxLength(max); box.setValue(text); box.setResponder(change); box.setTextColor(Theme.TEXT);
        return addRenderableWidget(box);
    }
    /** 数字框允许临时空值，最终业务范围留到保存统一验证。 */
    protected EditBox number(int value, int x, int y, int w, Consumer<Integer> change) {
        EditBox box = field(Integer.toString(value), x, y, w, 3, text -> change.accept(text.isEmpty() ? 0 : Integer.parseInt(text)));
        ((FlatEditBox) box).digitsOnly(); return box;
    }
    /** 深灰面板、清晰标题与操作附近短错误，禁止常驻教学横幅。 */
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Theme.panel(g, left, top, panelWidth, panelHeight, Theme.BACKGROUND);
        g.drawString(font, title, left + 10, top + 12, Theme.TEXT, false);
        if (!session.error.isEmpty()) g.drawString(font, Theme.elide(font, UiText.error(session.error).getString(), panelWidth - 20), left + 10, footer - 12, 0xFFFF9292, false);
        super.render(g, mouseX, mouseY, partialTick);
    }
    //? if >=1.20.4 && <1.21.11 {
    /*// 这些版本在父类 render 内再次绘制背景，会遮盖已经完成的面板及标题。
    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {}
    *///?}
    /** 页面打开期间自动续期；离开设备或目标已移除时关闭，服务端仍独立校验每个请求。 */
    @Override public void tick() {
        session.keepAlive();
        if (minecraft.player == null || minecraft.level == null || !InteractionRange.within(minecraft.player, session.pos, 1)) { onClose(); return; }
        var entity = minecraft.level.getBlockEntity(session.pos);
        String identity = entity instanceof top.nanhaiblog.slcatcityfacilities.roadsign.SignEntity sign ? sign.identity : entity instanceof top.nanhaiblog.slcatcityfacilities.control.ControllerEntity c ? c.identity()
                : entity instanceof top.nanhaiblog.slcatcityfacilities.control.SignalEntity lamp ? lamp.identity() : ParkingLinks.identity(entity);
        if (!session.device.has("identity") || !java.util.Objects.equals(identity,session.device.get("identity").getAsString())) onClose();
    }
    /** 退出设备页立即释放未提交传输；子目录返回父页面时覆盖此方法。 */
    @Override public void onClose() {
        if (minecraft.getConnection() != null) session.request("abort", new com.google.gson.JsonObject(), ignored -> {});
        super.onClose();
    }
    /** 目录变更默认保留设备草稿，具体选择页面可刷新只读列表。 */
    public void catalogChanged() {}
    /** 配置过程中世界继续运行，与多人行为一致。 */
    @Override public boolean isPauseScreen() { return false; }
    /** 返回设备页前可使用相同草稿对象，只有最外层关闭才结束编辑。 */
    protected void refreshPrompt() { minecraft.setScreen(new ConfirmationScreen(this, text("refresh_device"), session::refresh)); }
}
