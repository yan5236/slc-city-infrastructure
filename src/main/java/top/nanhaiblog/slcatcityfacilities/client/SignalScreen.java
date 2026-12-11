package top.nanhaiblog.slcatcityfacilities.client;

import static top.nanhaiblog.slcatcityfacilities.client.UiText.text;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import top.nanhaiblog.slcatcityfacilities.block.*;
import top.nanhaiblog.slcatcityfacilities.client.ui.*;

/** 单灯草稿保留图案、灯色、数字与独立开关，连接由服务端快照展示。 */
public final class SignalScreen extends ModernScreen {
    private final int kind;
    private final boolean linked;
    private int option, phase, flags, formScroll;
    private UUID group;
    private boolean flash;
    /** 读取服务端设备类型和选项，后续仅修改本页面草稿。 */
    public SignalScreen(EditorSession session) {
        super(text("title"), session); var d = session.device;
        kind = d.get("deviceKind").getAsInt(); linked = d.get("linked").getAsBoolean();
        option = d.get("option").getAsInt(); phase = d.get("phase").getAsInt(); flags = d.get("flags").getAsInt(); flash = d.get("yellowFlash").getAsBoolean();
        group = d.get("group").getAsString().isEmpty() ? null : UUID.fromString(d.get("group").getAsString());
        if (group != null && d.has("groupName")) session.groupNames.put(group, UiText.group(d.getAsJsonObject("groupName")));
    }
    /** 页眉显示信号灯图标。 */
    @Override protected Icon icon() { return Icons.SIGNAL; }
    /** 设备内容较少，窗口收窄。 */
    @Override protected int preferredWidth() { return 420; }
    /** 连接状态条、灯组选择、外观与显示开关分组展示；表单在小窗口内可滚动。 */
    @Override protected void init() {
        super.init();
        var form = form(bodyLeft, bodyTop + 22, bodyWidth, bodyHeight - 22, formScroll, value -> formScroll = value);
        int x = bodyLeft, w = form.inner(), half = (w - 6) / 2;
        form.section(text("group_section"));
        int y = form.row(Theme.CONTROL_HEIGHT);
        form.add(button(group == null ? text("unassigned_group") : session.groupNames.getOrDefault(group, text("select_group")), Icons.FOLDER, FlatButton.Style.SECONDARY, x, y, w, () -> minecraft.setScreen(new GroupCatalogScreen(this,
                group == null ? new HashSet<>() : new HashSet<>(Set.of(group)), true, ids -> group = ids.stream().findFirst().orElse(null)))));
        form.space(4); form.section(text("appearance"));
        y = form.row(Theme.CONTROL_HEIGHT);
        if (kind == 0) {
            var pattern = Component.translatable("signal.slcatcityfacilities.pattern." + SignalPattern.values()[option].getSerializedName());
            form.add(cycle(text("pattern", pattern), text("pattern_label"), pattern, x, y, half, () -> { option = (option + 1) % SignalPattern.values().length; rebuildWidgets(); }));
        }
        if (kind == 2) {
            form.label(text("digit_label"), x, y + 5, 40, Theme.MUTED);
            form.add(number(option, x + 40, y, half - 40, value -> option = value)).active = !linked;
        }
        var phaseName = Component.translatable("signal.slcatcityfacilities.phase." + SignalPhase.values()[phase].getSerializedName());
        var color = form.add(cycle(text("phase", phaseName), text("phase_label"), phaseName, kind == 1 ? x : x + half + 6, y, kind == 1 ? w : half, () -> {
            phase = (phase + 1) % 4; if (kind == 1 && phase == SignalPhase.YELLOW.ordinal()) phase = (phase + 1) % 4; rebuildWidgets();
        }));
        color.active = !linked && !flash;
        form.space(4); form.section(text("display"));
        if (kind == 0) {
            y = form.row(Theme.CONTROL_HEIGHT);
            form.add(bit(text("embedded"), 1, x, y, half));
            form.add(toggle(text("yellow_flash"), flash, x + half + 6, y, half, () -> { flash = !flash; rebuildWidgets(); }));
        }
        y = form.row(Theme.CONTROL_HEIGHT);
        form.add(bit(text("flash9"), 2, x, y, half));
        String blinkMode = (flags & 4) == 0 ? "off" : (flags & 8) == 0 ? "both" : "green";
        form.add(cycle(text("flash3_" + blinkMode), text("flash3"), text("blink_" + blinkMode), x + half + 6, y, half, this::cycleBlinkMode));
        form.finish();
        footerIcon(text("manage_groups"), Icons.FOLDER, () -> minecraft.setScreen(new GroupCatalogScreen(this, null, false, null)));
        footerIcon(text("refresh"), Icons.REFRESH, this::refreshPrompt);
        footerRight(text("cancel"), Icons.CLOSE, FlatButton.Style.SECONDARY, this::onClose);
        footerRight(text("save"), Icons.CHECK, FlatButton.Style.PRIMARY, this::save);
    }
    /** 三秒闪烁依次切换关闭、红绿灯、仅绿灯，保留数字与九秒提示配置。 */
    private void cycleBlinkMode() {
        int next = (flags & 4) == 0 ? 4 : (flags & 8) == 0 ? 12 : 0;
        flags = (flags & ~12) | next;
        rebuildWidgets();
    }
    /** 每个显示位独立切换，不改变其他开关。 */
    private SwitchButton bit(Component text, int bit, int x, int y, int w) {
        return toggle(text, (flags & bit) != 0, x, y, w, () -> { flags ^= bit; rebuildWidgets(); });
    }
    /** 保存失败保留本地草稿；成功才结束设备编辑。 */
    private void save() {
        if (session.busy) return; session.busy = true;
        session.request("signal", EditorSession.object("revision", session.device.get("revision").getAsLong(),
                "group", group == null ? "" : group, "option", option, "phase", phase, "flags", flags, "yellowFlash", flash),
                ignored -> minecraft.setScreen(null));
    }
    /** 改名和删除仅更新展示名称，陈旧设备草稿仍在保存时由服务端拒绝。 */
    @Override public void catalogChanged() {
        if (group == null) return; UUID requested = group;
        session.request("resolve", EditorSession.object("id", requested), result -> {
            session.groupNames.put(requested, UiText.group(result.getAsJsonObject("name")));
            if (minecraft.screen == this) rebuildWidgets();
        });
    }
    /** 顶部连接状态条：已连接显示绿色圆点与控制柜坐标，未连接显示灰色提示。 */
    @Override public void render(GuiGraphics g, int x, int y, float partialTick) {
        super.render(g, x, y, partialTick);
        Theme.soft(g, bodyLeft, bodyTop, bodyWidth, 16, Theme.PANEL);
        g.fill(bodyLeft + 6, bodyTop + 6, bodyLeft + 10, bodyTop + 10, linked ? Theme.SUCCESS : Theme.FAINT);
        g.drawString(font, Theme.elide(font, UiText.connection(session.device).getString(), bodyWidth - 20), bodyLeft + 15, bodyTop + 4, linked ? Theme.TEXT : Theme.MUTED, false);
    }
}
