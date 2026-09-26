package top.nanhaiblog.slcatcityfacilities.client;

import static top.nanhaiblog.slcatcityfacilities.client.UiText.text;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import top.nanhaiblog.slcatcityfacilities.block.*;
import top.nanhaiblog.slcatcityfacilities.client.ui.Theme;

/** 单灯草稿保留图案、灯色、数字与独立开关，连接由服务端快照展示。 */
public final class SignalScreen extends ModernScreen {
    private final int kind;
    private final boolean linked;
    private int option, phase, flags;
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
    /** 紧凑双列选项确保最小窗口仍可访问保存与取消。 */
    @Override protected void init() {
        super.init(); int x = left + 10, w = panelWidth - 20, half = w / 2 - 3, y = top + 54;
        button(group == null ? text("unassigned_group") : session.groupNames.getOrDefault(group, text("select_group")), x, y, w, true, () -> minecraft.setScreen(new GroupCatalogScreen(this,
                group == null ? new HashSet<>() : new HashSet<>(Set.of(group)), true, ids -> group = ids.stream().findFirst().orElse(null))));
        if (kind == 0) button(text("pattern", net.minecraft.network.chat.Component.translatable("signal.slcatcityfacilities.pattern." + SignalPattern.values()[option].getSerializedName())),
                x, y + 26, half, false, () -> { option = (option + 1) % SignalPattern.values().length; rebuildWidgets(); });
        if (kind == 2) number(option, x, y + 26, half, value -> option = value).active = !linked;
        var color = button(text("phase", net.minecraft.network.chat.Component.translatable("signal.slcatcityfacilities.phase." + SignalPhase.values()[phase].getSerializedName())),
                x + half + 6, y + 26, half, false, () -> { phase = (phase + 1) % 4; if (kind == 1 && phase == SignalPhase.YELLOW.ordinal()) phase = (phase + 1) % 4; rebuildWidgets(); });
        color.active = !linked && !flash;
        if (kind == 0) {
            toggle(text("embedded"), 1, x, y + 52, half);
            button(UiText.toggle(text("yellow_flash"), flash), x + half + 6, y + 52, half, flash, () -> { flash = !flash; rebuildWidgets(); });
        }
        toggle(text("flash9"), 2, x, y + 78, half);
        String blinkMode = (flags & 4) == 0 ? "off" : (flags & 8) == 0 ? "both" : "green";
        button(text("flash3_" + blinkMode), x + half + 6, y + 78, half, (flags & 4) != 0, this::cycleBlinkMode);
        button(text("manage_groups"), x, footer - 38, half, false, () -> minecraft.setScreen(new GroupCatalogScreen(this, null, false, null)));
        button(text("refresh"), x + half + 6, footer - 38, half, false, this::refreshPrompt);
        button(text("save"), x, footer, half, true, this::save); button(text("cancel"), x + half + 6, footer, half, false, this::onClose);
    }
    /** 三秒闪烁依次切换关闭、红绿灯、仅绿灯，保留数字与九秒提示配置。 */
    private void cycleBlinkMode() {
        int next = (flags & 4) == 0 ? 4 : (flags & 8) == 0 ? 12 : 0;
        flags = (flags & ~12) | next;
        rebuildWidgets();
    }
    /** 每个显示位独立切换，不改变其他开关。 */
    private void toggle(net.minecraft.network.chat.Component text, int bit, int x, int y, int w) {
        button(UiText.toggle(text, (flags & bit) != 0), x, y, w, (flags & bit) != 0, () -> { flags ^= bit; rebuildWidgets(); });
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
    /** 显示必要连接状态，较长坐标在单行内省略。 */
    @Override public void render(GuiGraphics g, int x, int y, float partialTick) {
        super.render(g, x, y, partialTick);
        g.drawString(font, Theme.elide(font, UiText.connection(session.device).getString(), panelWidth - 20), left + 10, top + 34, Theme.MUTED, false);
    }
}
