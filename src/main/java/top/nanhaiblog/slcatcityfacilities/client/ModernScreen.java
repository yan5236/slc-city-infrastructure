package top.nanhaiblog.slcatcityfacilities.client;

import static top.nanhaiblog.slcatcityfacilities.client.UiText.text;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import top.nanhaiblog.slcatcityfacilities.parking.ParkingLinks;
import top.nanhaiblog.slcatcityfacilities.control.InteractionRange;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import top.nanhaiblog.slcatcityfacilities.client.ui.*;

/** 配置页面共同的窗口框架、底栏动作与可滚动表单工厂，不持有目录或配时业务规则。 */
public abstract class ModernScreen extends Screen {
    public final EditorSession session;
    /** 窗口外框；footer 为底栏按钮的纵坐标，沿用旧字段名便于各页面计算。 */
    protected int left, top, panelWidth, panelHeight, footer;
    /** 页眉与底栏之间的内容区。 */
    protected int bodyLeft, bodyTop, bodyWidth, bodyHeight;
    private int footerStart, footerEnd;
    private final List<Form> forms = new ArrayList<>();
    /** 每个页面共享当前设备会话，页面内部独立保存编辑草稿。 */
    protected ModernScreen(Component title, EditorSession session) { super(title); this.session = session; }
    /** 窗口最大尺寸，具体页面可按内容量调整；小窗口自动贴边铺满。 */
    protected int preferredWidth() { return 560; }
    /** 窗口最大高度。 */
    protected int preferredHeight() { return 340; }
    /** 页眉左侧图标，返回空则只显示标题。 */
    protected Icon icon() { return null; }
    /** 以三百二十乘二百四十为最小布局基准：页眉、底栏固定可访问，内容区独立滚动。 */
    @Override protected void init() {
        forms.clear(); availability.clear();
        int margin = width < 400 || height < 280 ? 4 : 12;
        panelWidth = Math.min(preferredWidth(), width - margin * 2); panelHeight = Math.min(preferredHeight(), height - margin * 2);
        left = (width - panelWidth) / 2; top = (height - panelHeight) / 2;
        layoutFrame();
    }
    /** 根据窗口外框计算底栏与内容区；全屏工作区修改外框后再次调用。 */
    protected void layoutFrame() {
        footer = top + panelHeight - Theme.FOOTER_HEIGHT + (Theme.FOOTER_HEIGHT - Theme.CONTROL_HEIGHT) / 2;
        bodyLeft = left + 10; bodyTop = top + Theme.HEADER_HEIGHT + 6; bodyWidth = panelWidth - 20;
        bodyHeight = top + panelHeight - Theme.FOOTER_HEIGHT - 6 - bodyTop;
        footerStart = left + 8; footerEnd = left + panelWidth - 8;
    }
    /** 创建统一外观的文字按钮，坐标由具体页面布局提供。 */
    protected FlatButton button(Component text, int x, int y, int w, boolean accent, Runnable action) {
        return addRenderableWidget(new FlatButton(x, y, w, Theme.CONTROL_HEIGHT, text, null, accent ? FlatButton.Style.PRIMARY : FlatButton.Style.SECONDARY, action));
    }
    /** 带图标与风格的按钮。 */
    protected FlatButton button(Component text, Icon icon, FlatButton.Style style, int x, int y, int w, Runnable action) {
        return addRenderableWidget(new FlatButton(x, y, w, Theme.CONTROL_HEIGHT, text, icon, style, action));
    }
    /** 选中/未选中两态的分段按钮，用于页签式选择和开关值。 */
    protected FlatButton choice(Component text, Icon icon, boolean selected, int x, int y, int w, Runnable action) {
        return button(text, icon, selected ? FlatButton.Style.SELECTED : FlatButton.Style.SECONDARY, x, y, w, action);
    }
    /** 开关控件；旁白消息为“名称 · 开/关”，与既有文案和测试查找方式一致。 */
    protected SwitchButton toggle(Component label, boolean on, int x, int y, int w, Runnable action) {
        return addRenderableWidget(new SwitchButton(x, y, w, Theme.CONTROL_HEIGHT, UiText.toggle(label, on), label, on, action));
    }
    /** 循环取值控件；message 保留原完整文案供旁白与查找，caption/value 用于分栏显示。 */
    protected ValueButton cycle(Component message, Component caption, Component value, int x, int y, int w, Runnable action) {
        return addRenderableWidget(new ValueButton(x, y, w, Theme.CONTROL_HEIGHT, message, caption, value, action));
    }
    /** 底栏按钮宽度按文字计算，并限制在可用空间内。 */
    private int footerWidth(Component text, Icon icon) {
        return Math.max(52, font.width(text) + (icon == null ? 0 : Icon.SIZE + 4) + 18);
    }
    /** 底栏右侧动作，从右向左排列；先添加的按钮位于最右侧，通常为主要动作。 */
    protected FlatButton footerRight(Component text, Icon icon, FlatButton.Style style, Runnable action) {
        int w = Math.min(footerWidth(text, icon), Math.max(24, (footerEnd - footerStart) / 2));
        footerEnd -= w; var result = button(text, icon, style, footerEnd, footer, w, action); footerEnd -= 6; return result;
    }
    /** 底栏左侧动作，从左向右排列，用于刷新、翻页等辅助操作。 */
    protected FlatButton footerLeft(Component text, Icon icon, FlatButton.Style style, Runnable action) {
        int w = Math.min(footerWidth(text, icon), Math.max(24, (footerEnd - footerStart) / 2));
        var result = button(text, icon, style, footerStart, footer, w, action); footerStart += w + 6; return result;
    }
    /** 只显示图标的底栏左侧按钮，名称保留在旁白和提示中。 */
    protected ToolbarButton footerIcon(Component text, Icon icon, Runnable action) {
        var result = addRenderableWidget(new ToolbarButton(footerStart, footer, 20, Theme.CONTROL_HEIGHT, text, icon, action));
        footerStart += 22; return result;
    }
    /** 底栏左侧的纯文本占位，例如页码；返回绘制横坐标。 */
    protected int footerReserve(int width) { int x = footerStart; footerStart += width + 6; return x; }
    /** 同包辅助类（检查器、面板构建器）登记控件的入口，等同原生 addRenderableWidget。 */
    <T extends net.minecraft.client.gui.components.events.GuiEventListener & net.minecraft.client.gui.components.Renderable
            & net.minecraft.client.gui.narration.NarratableEntry> T widget(T widget) { return addRenderableWidget(widget); }
    /** 登记随状态变化的启用条件，每帧渲染前刷新，不需要重建控件也不会打断输入焦点。 */
    protected <T extends net.minecraft.client.gui.components.AbstractWidget> T enabledWhen(T widget, java.util.function.BooleanSupplier enabled) {
        availability.add(() -> widget.active = enabled.getAsBoolean()); widget.active = enabled.getAsBoolean(); return widget;
    }
    private final List<Runnable> availability = new ArrayList<>();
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
    /** 在给定区域创建按行滚动的表单；必须先于其中控件注册，使文字绘制在控件下层。 */
    protected Form form(int x, int y, int w, int h, int scroll, IntConsumer changed) {
        var result = addRenderableWidget(new Form(x, y, w, h, scroll, changed)); forms.add(result); return result;
    }
    /** 窗口、页眉与底栏框架，随后绘制控件，最后在底栏空隙显示短错误。 */
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        availability.forEach(Runnable::run);
        //? if <1.21.11 {
        /*g.fill(0, 0, width, height, Theme.SCRIM);
        *///?}
        drawFrame(g);
        super.render(g, mouseX, mouseY, partialTick);
        drawStatus(g);
    }
    /** 悬浮卡片窗口：页眉底色、标题图标与分隔线，底栏分隔线。 */
    protected void drawFrame(GuiGraphics g) {
        Theme.window(g, left, top, panelWidth, panelHeight);
        g.fill(left + 1, top + 1, left + panelWidth - 1, top + Theme.HEADER_HEIGHT, Theme.HEADER);
        Theme.divider(g, left, top + Theme.HEADER_HEIGHT, panelWidth);
        int x = left + 10;
        if (icon() != null) { Theme.icon(g, icon(), x, top + (Theme.HEADER_HEIGHT - Icon.SIZE) / 2, Theme.ACCENT_TEXT); x += Icon.SIZE + 6; }
        g.drawString(font, Theme.elide(font, title.getString(), panelWidth - (x - left) - headerReserve()), x, top + (Theme.HEADER_HEIGHT - 8) / 2, Theme.TEXT, false);
        Theme.divider(g, left, top + panelHeight - Theme.FOOTER_HEIGHT, panelWidth);
    }
    /** 页眉右侧被页面占用的宽度，标题据此省略。 */
    protected int headerReserve() { return 16; }
    /** 错误优先显示在底栏左右按钮之间；空隙过窄时浮在内容区底部。 */
    protected void drawStatus(GuiGraphics g) {
        if (!session.error.isEmpty()) footerText(g, UiText.error(session.error).getString(), Icons.INFO, Theme.DANGER, true);
    }
    /** 在底栏按钮之间显示一行状态；空隙不足且为重要信息时改为内容区底部的浮条。 */
    protected void footerText(GuiGraphics g, String message, Icon icon, int color, boolean important) {
        int space = footerEnd - footerStart - 8;
        if (space >= 80) {
            int x = footerStart + 2;
            if (icon != null) { Theme.icon(g, icon, x, footer + (Theme.CONTROL_HEIGHT - Icon.SIZE) / 2, color); x += Icon.SIZE + 4; }
            g.drawString(font, Theme.elide(font, message, footerEnd - 6 - x), x, footer + 5, color, false);
        } else if (important) {
            int y = top + panelHeight - Theme.FOOTER_HEIGHT - 16;
            Theme.soft(g, left + 6, y, panelWidth - 12, 14, Theme.DANGER_SOFT);
            g.drawString(font, Theme.elide(font, message, panelWidth - 24), left + 12, y + 3, color, false);
        }
    }
    //? if >=1.20.4 && <1.21.11 {
    /*// 这些版本在父类 render 内再次绘制背景，会遮盖已经完成的面板及标题。
    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {}
    *///?}
    /** 控件未消费的滚轮交给所在表单按行滚动。 */
    //? if >=1.20.4 {
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (super.mouseScrolled(x, y, horizontal, vertical)) return true;
    //?} else {
    /*@Override public boolean mouseScrolled(double x, double y, double vertical) {
        if (super.mouseScrolled(x, y, vertical)) return true;
    *///?}
        for (var form : forms) if (form.contains(x, y)) return form.scrollRows(vertical > 0 ? -1 : 1);
        return false;
    }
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
