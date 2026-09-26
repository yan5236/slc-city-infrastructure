package top.nanhaiblog.slcatcityfacilities.client;

import static top.nanhaiblog.slcatcityfacilities.client.UiText.text;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import top.nanhaiblog.slcatcityfacilities.control.TimingPlan;
import top.nanhaiblog.slcatcityfacilities.client.ui.*;

/** 控制柜阶段列表与详情；草稿不随窗口重建或进入目录页面丢失。 */
public final class ControllerScreen extends ModernScreen {
    private final List<TimingPlan.Stage> stages;
    private int selected, scroll, yellow, clearance;
    private boolean running, yellowFlash;
    /** 使用已校验的完整下载方案建立独立草稿。 */
    public ControllerScreen(EditorSession session, TimingPlan plan) {
        super(text("controller"), session); stages = new ArrayList<>(plan.stages());
        yellow = plan.yellow(); clearance = plan.clearance();
        running = session.device.get("running").getAsBoolean(); yellowFlash = session.device.get("yellowFlash").getAsBoolean();
    }
    /** 最小窗口保留左右列表详情，底栏独立于滚动区域。 */
    @Override protected void init() {
        super.init(); int x = left + 8, y = top + 36;
        int listWidth = Math.max(90, panelWidth / 3 - 12), detail = x + listWidth + 8, dw = panelWidth - listWidth - 24;
        selected = net.minecraft.util.Mth.clamp(selected, 0, Math.max(0, stages.size() - 1));
        addRenderableWidget(new RowList(x, y, listWidth, Math.max(48, footer - y - 70), stages::size,
                i -> text("stage", i + 1, stages.get(i).seconds()).getString(), i -> i == selected,
                i -> { selected = i; rebuildWidgets(); }, scroll, value -> scroll = value));
        button(text("add"), x, footer - 64, listWidth / 2 - 2, false, () -> {
            stages.add(new TimingPlan.Stage(UUID.randomUUID(), 20, Set.of())); selected = stages.size() - 1;
            scroll = Math.max(0, selected - 2) * RowList.ROW_HEIGHT; rebuildWidgets();
        });
        button(text("delete"), x + listWidth / 2 + 2, footer - 64, listWidth / 2 - 2, false, () -> {
            if (!stages.isEmpty()) stages.remove(selected); rebuildWidgets();
        });
        if (!stages.isEmpty()) {
            number(stages.get(selected).seconds(), detail, y + 14, dw / 3 - 3, value -> replace(value, stages.get(selected).greenGroups()));
            number(yellow, detail + dw / 3 + 2, y + 14, dw / 3 - 3, value -> yellow = value);
            number(clearance, detail + dw * 2 / 3 + 4, y + 14, dw / 3 - 4, value -> clearance = value);
            button(text("green_groups", stages.get(selected).greenGroups().size()), detail, y + 42, dw, false, () -> {
                UUID stageId = stages.get(selected).id(); Set<UUID> chosen = new HashSet<>(stages.get(selected).greenGroups());
                minecraft.setScreen(new GroupCatalogScreen(this, chosen, false, ids -> {
                    for (int i = 0; i < stages.size(); i++) if (stages.get(i).id().equals(stageId))
                        stages.set(i, new TimingPlan.Stage(stageId, stages.get(i).seconds(), ids));
                }));
            });

        }
        button(UiText.toggle(text("running"), running), detail, footer - 64, dw / 2 - 2, running, () -> { running = !running; rebuildWidgets(); });
        button(UiText.toggle(text("yellow_flash"), yellowFlash), detail + dw / 2 + 2, footer - 64, dw / 2 - 2, yellowFlash, () -> { yellowFlash = !yellowFlash; rebuildWidgets(); });
        button(text("move_before"), x, footer - 38, listWidth / 2 - 2, false, () -> move(-1)).active = selected > 0;
        button(text("move_after"), x + listWidth / 2 + 2, footer - 38, listWidth / 2 - 2, false, () -> move(1)).active = selected < stages.size() - 1;
        button(text("manage_groups"), detail, footer - 38, dw / 2 - 2, false, () -> minecraft.setScreen(new GroupCatalogScreen(this, null, false, null)));
        button(text("refresh"), detail + dw / 2 + 2, footer - 38, dw / 2 - 2, false, this::refreshPrompt);
        button(text("save"), x, footer, panelWidth / 2 - 12, true, this::save);
        button(text("cancel"), left + panelWidth / 2 + 4, footer, panelWidth / 2 - 12, false, this::onClose);
    }
    /** 修改所选阶段时保留身份与顺序。 */
    private void replace(int seconds, Set<UUID> groups) {
        stages.set(selected, new TimingPlan.Stage(stages.get(selected).id(), seconds, groups));
    }
    /** 有界移动保持同一阶段选中，空草稿不会发生越界。 */
    private void move(int delta) {
        int target = selected + delta;
        if (target >= 0 && target < stages.size()) {
            Collections.swap(stages, selected, target); selected = target;
            int visible = Math.max(48, footer - (top + 36) - 70), rowTop = selected * RowList.ROW_HEIGHT;
            if (rowTop < scroll) scroll = rowTop;
            if (rowTop + RowList.ROW_HEIGHT > scroll + visible) scroll = rowTop + RowList.ROW_HEIGHT - visible;
            rebuildWidgets();
        }
    }
    /** 保存只提交校验通过的完整草稿，服务端成功前保持页面。 */
    private void save() {
        try { session.savePlan(new TimingPlan(stages, yellow, clearance), running, yellowFlash, false); }
        catch (IllegalArgumentException invalid) { session.error = invalid.getMessage(); }
    }
    /** 字段标签与列表说明保持简洁，不显示内部组身份。 */
    @Override public void render(GuiGraphics g, int x, int y, float partialTick) {
        super.render(g, x, y, partialTick);
        int listWidth = Math.max(90, panelWidth / 3 - 12), detail = left + 16 + listWidth, dw = panelWidth - listWidth - 24;
        g.drawString(font, text("green_seconds"), detail, top + 37, Theme.MUTED, false);
        g.drawString(font, text("yellow_seconds"), detail + dw / 3 + 2, top + 37, Theme.MUTED, false);
        g.drawString(font, text("clearance_seconds"), detail + dw * 2 / 3 + 4, top + 37, Theme.MUTED, false);
    }
}
