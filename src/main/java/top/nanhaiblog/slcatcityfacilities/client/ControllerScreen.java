package top.nanhaiblog.slcatcityfacilities.client;

import static top.nanhaiblog.slcatcityfacilities.client.UiText.text;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import top.nanhaiblog.slcatcityfacilities.control.TimingPlan;
import top.nanhaiblog.slcatcityfacilities.client.ui.*;

/** 控制柜阶段列表与详情；草稿不随窗口重建或进入目录页面丢失。 */
public final class ControllerScreen extends ModernScreen {
    private final List<TimingPlan.Stage> stages;
    private int selected, scroll, formScroll, yellow, clearance;
    private boolean running, yellowFlash;
    private int listWidth;
    /** 使用已校验的完整下载方案建立独立草稿。 */
    public ControllerScreen(EditorSession session, TimingPlan plan) {
        super(text("controller"), session); stages = new ArrayList<>(plan.stages());
        yellow = plan.yellow(); clearance = plan.clearance();
        running = session.device.get("running").getAsBoolean(); yellowFlash = session.device.get("yellowFlash").getAsBoolean();
    }
    /** 页眉显示信号灯图标。 */
    @Override protected Icon icon() { return Icons.SIGNAL; }
    /** 左侧阶段列表与排序工具，右侧可滚动的配时详情；底栏固定刷新、保存与取消。 */
    @Override protected void init() {
        super.init();
        listWidth = Math.max(96, bodyWidth * 2 / 5); int detail = bodyLeft + listWidth + 10, dw = bodyWidth - listWidth - 10;
        selected = net.minecraft.util.Mth.clamp(selected, 0, Math.max(0, stages.size() - 1));
        int listTop = bodyTop + 14, toolY = bodyTop + bodyHeight - Theme.CONTROL_HEIGHT;
        addRenderableWidget(new RowList(bodyLeft, listTop, listWidth, toolY - 4 - listTop, stages::size,
                i -> text("stage", i + 1, stages.get(i).seconds()).getString(), i -> i == selected,
                i -> { selected = i; formScroll = 0; rebuildWidgets(); }, scroll, value -> scroll = value));
        int tw = (listWidth - 9) / 4;
        tool(text("add"), Icons.PLUS, bodyLeft, toolY, tw, () -> {
            stages.add(new TimingPlan.Stage(UUID.randomUUID(), 20, Set.of())); selected = stages.size() - 1;
            scroll = Math.max(0, selected - 2) * RowList.ROW_HEIGHT; rebuildWidgets();
        });
        tool(text("delete"), Icons.TRASH, bodyLeft + (tw + 3), toolY, tw, () -> {
            if (!stages.isEmpty()) stages.remove(selected); rebuildWidgets();
        }).active = !stages.isEmpty();
        tool(text("move_before"), Icons.UP, bodyLeft + 2 * (tw + 3), toolY, tw, () -> move(-1)).active = selected > 0;
        tool(text("move_after"), Icons.DOWN, bodyLeft + 3 * (tw + 3), toolY, tw, () -> move(1)).active = selected < stages.size() - 1;
        var form = form(detail, bodyTop, dw, bodyHeight, formScroll, value -> formScroll = value);
        if (!stages.isEmpty()) {
            form.section(text("stage_timing", selected + 1));
            int cell = (form.inner() - 8) / 3, y = form.row(28);
            form.label(text("green_seconds"), detail, y, cell, Theme.MUTED);
            form.label(text("yellow_seconds"), detail + cell + 4, y, cell, Theme.MUTED);
            form.label(text("clearance_seconds"), detail + 2 * (cell + 4), y, cell, Theme.MUTED);
            form.add(number(stages.get(selected).seconds(), detail, y + 10, cell, value -> replace(value, stages.get(selected).greenGroups())));
            form.add(number(yellow, detail + cell + 4, y + 10, cell, value -> yellow = value));
            form.add(number(clearance, detail + 2 * (cell + 4), y + 10, cell, value -> clearance = value));
            y = form.row(Theme.CONTROL_HEIGHT);
            form.add(button(text("green_groups", stages.get(selected).greenGroups().size()), Icons.FOLDER, FlatButton.Style.SECONDARY, detail, y, form.inner(), () -> {
                UUID stageId = stages.get(selected).id(); Set<UUID> chosen = new HashSet<>(stages.get(selected).greenGroups());
                minecraft.setScreen(new GroupCatalogScreen(this, chosen, false, ids -> {
                    for (int i = 0; i < stages.size(); i++) if (stages.get(i).id().equals(stageId))
                        stages.set(i, new TimingPlan.Stage(stageId, stages.get(i).seconds(), ids));
                }));
            }));
            form.space(4);
        }
        form.section(text("operation"));
        int half = (form.inner() - 4) / 2, y = form.row(Theme.CONTROL_HEIGHT);
        form.add(toggle(text("running"), running, detail, y, half, () -> { running = !running; rebuildWidgets(); }));
        form.add(toggle(text("yellow_flash"), yellowFlash, detail + half + 4, y, half, () -> { yellowFlash = !yellowFlash; rebuildWidgets(); }));
        y = form.row(Theme.CONTROL_HEIGHT);
        form.add(button(text("manage_groups"), Icons.FOLDER, FlatButton.Style.SECONDARY, detail, y, form.inner(), () -> minecraft.setScreen(new GroupCatalogScreen(this, null, false, null))));
        form.finish();
        footerIcon(text("refresh"), Icons.REFRESH, this::refreshPrompt);
        footerRight(text("cancel"), Icons.CLOSE, FlatButton.Style.SECONDARY, this::onClose);
        footerRight(text("save"), Icons.CHECK, FlatButton.Style.PRIMARY, this::save);
    }
    /** 列表下方的紧凑图标工具，名称保留在提示与旁白中。 */
    private ToolbarButton tool(net.minecraft.network.chat.Component label, Icon icon, int x, int y, int w, Runnable action) {
        return addRenderableWidget(new ToolbarButton(x, y, w, Theme.CONTROL_HEIGHT, label, icon, action));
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
            int visible = bodyHeight - Theme.CONTROL_HEIGHT - 18, rowTop = selected * RowList.ROW_HEIGHT;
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
    /** 列表标题与阶段总数，字段标签由表单绘制。 */
    @Override public void render(GuiGraphics g, int x, int y, float partialTick) {
        super.render(g, x, y, partialTick);
        Theme.caption(g, font, text("stages").getString(), bodyLeft, bodyTop + 2, listWidth - 30);
        String total = Integer.toString(stages.size());
        g.drawString(font, total, bodyLeft + listWidth - font.width(total) - 2, bodyTop + 2, Theme.FAINT, false);
        Theme.separator(g, bodyLeft + listWidth + 4, bodyTop, bodyHeight);
    }
}
