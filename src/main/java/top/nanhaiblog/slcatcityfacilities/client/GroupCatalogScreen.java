package top.nanhaiblog.slcatcityfacilities.client;

import static top.nanhaiblog.slcatcityfacilities.client.UiText.text;
import com.google.gson.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import top.nanhaiblog.slcatcityfacilities.client.ui.*;
import top.nanhaiblog.slcatcityfacilities.group.GroupCatalog;

/** 单层文件夹浏览器；左侧定位文件夹，右侧管理灯组，设备选择保存在独立草稿中。 */
public final class GroupCatalogScreen extends ModernScreen {
    private final ModernScreen parent;
    private final Set<UUID> selection;
    private final boolean single;
    private final Consumer<Set<UUID>> chosen;
    private final CatalogPage folders, groups;
    private JsonObject folder = defaultFolder(), selected, movingGroup, originFolder;
    private String folderName = "", name = "", search = "";
    private boolean started;
    private long searchAt;
    private int folderWidth;

    /** 选择集合是独立副本，取消选择不会改变父页面草稿。 */
    public GroupCatalogScreen(ModernScreen parent, Set<UUID> selection, boolean single, Consumer<Set<UUID>> chosen) {
        super(selection == null ? text("manage_groups") : text("select_group"), parent.session);
        this.parent = parent; this.selection = selection == null ? null : new HashSet<>(selection);
        this.single = single; this.chosen = chosen;
        folders = new CatalogPage(session, true); groups = new CatalogPage(session, false);
    }
    /** 未分类作为系统文件夹保留，与原目录的零身份兼容，不能改名或删除。 */
    private static JsonObject defaultFolder() { return EditorSession.object("id", GroupCatalog.UNCATEGORIZED, "name", "", "revision", 0); }
    /** 页眉图标表示目录。 */
    @Override protected Icon icon() { return Icons.FOLDER; }
    /** 目录内容较多，窗口更宽。 */
    @Override protected int preferredWidth() { return 600; }
    /** 页眉右侧放置搜索框。 */
    @Override protected int headerReserve() { return searchWidth() + 20; }
    /** 搜索框宽度随窗口变化。 */
    private int searchWidth() { return Math.min(180, panelWidth / 2 - 20); }
    /** 双窗格：上方标题行带翻页，中间列表，下方名称输入与图标动作；页眉搜索，底栏确认。 */
    @Override protected void init() {
        super.init();
        folderWidth = Math.max(100, bodyWidth * 2 / 5);
        int x = bodyLeft, fw = folderWidth, gx = x + fw + 10, gw = bodyWidth - fw - 10;
        int bottom = bodyTop + bodyHeight, actionY = bottom - Theme.CONTROL_HEIGHT, nameY = actionY - Theme.CONTROL_HEIGHT - 4;
        int listTop = bodyTop + Theme.CONTROL_HEIGHT + 4, listHeight = Math.max(24, nameY - 4 - listTop);
        field(search, left + panelWidth - searchWidth() - 8, top + 3, searchWidth(), 128, value -> { search = value; searchAt = System.currentTimeMillis() + 150; })
                .setHint(text("search_folder"));
        paging(folders, x + fw - 42); paging(groups, gx + gw - 42);
        addRenderableWidget(new RowList(x, listTop, fw, listHeight, folders.rows::size,
                i -> UiText.folder(folders.rows.get(i)).getString(), i -> id(folders.rows.get(i)).equals(id(folder)),
                this::selectFolder, folders.scroll, value -> folders.scroll = value));
        addRenderableWidget(new RowList(gx, listTop, gw, listHeight, groups.rows::size,
                i -> (selection != null && selection.contains(id(groups.rows.get(i))) ? "✓ " : "") + groups.rows.get(i).get("name").getAsString(),
                i -> selected != null && id(groups.rows.get(i)).equals(id(selected)), this::selectGroup, groups.scroll, value -> groups.scroll = value));
        field(folderName, x, nameY, fw, 128, value -> folderName = value).setHint(text("folder_name"));
        field(name, gx, nameY, gw, 128, value -> name = value).setHint(text("group_name"));
        int fb = (fw - 6) / 3;
        action(text("new_folder"), Icons.PLUS, x, actionY, fb, () -> !folderName.isBlank() && movingGroup == null, this::addFolder);
        action(text("rename"), Icons.EDIT, x + fb + 3, actionY, fb, this::editableFolder, this::renameFolder);
        action(text("delete"), Icons.TRASH, x + 2 * (fb + 3), actionY, fw - 2 * (fb + 3), this::editableFolder, this::deleteFolder);
        int bw = (gw - 9) / 4;
        action(text("add"), Icons.PLUS, gx, actionY, bw, () -> movingGroup == null && !name.isBlank(), this::addGroup);
        action(text("rename"), Icons.EDIT, gx + bw + 3, actionY, bw, this::editableGroup, this::renameGroup);
        action(text("delete"), Icons.TRASH, gx + (bw + 3) * 2, actionY, bw, this::editableGroup, this::deleteGroup);
        action(text("move"), Icons.MOVE, gx + (bw + 3) * 3, actionY, gw - 3 * (bw + 3), this::editableGroup, () -> {
            movingGroup = selected.deepCopy(); originFolder = folder.deepCopy(); rebuildWidgets();
        });
        footerIcon(text("refresh"), Icons.REFRESH, this::refreshCatalog);
        footerRight(movingGroup != null ? text("cancel_move") : selection != null && single ? text("unassigned") : text("cancel"),
                movingGroup != null || selection == null || !single ? Icons.CLOSE : Icons.MINUS, FlatButton.Style.SECONDARY, () -> {
            if (movingGroup != null) { folder = originFolder; movingGroup = null; originFolder = null; openFolder(); return; }
            if (selection != null && single) { selection.clear(); chosen.accept(Set.of()); }
            onClose();
        });
        BooleanSupplier canFinish = () -> movingGroup == null || !movingGroup.get("categoryId").getAsString().equals(id(folder).toString());
        enabledWhen(footerRight(movingGroup != null ? text("move_here") : selection == null ? text("back") : text("choose"),
                movingGroup != null ? Icons.MOVE : selection == null ? Icons.CHEVRON_LEFT : Icons.CHECK, FlatButton.Style.PRIMARY, () -> {
            if (!canFinish.getAsBoolean()) return;
            if (movingGroup != null) { move(); return; }
            if (chosen != null) chosen.accept(Set.copyOf(selection)); onClose();
        }), canFinish);
        if (!started) { started = true; folders.open(null, ""); groups.open(id(folder), search); }
    }
    /** 操作按钮的启用条件随输入和异步分页更新，避免响应时重建控件打断中文输入。 */
    private void action(Component text, Icon icon, int x, int y, int width, BooleanSupplier enabled, Runnable run) {
        enabledWhen(button(text, icon, FlatButton.Style.SECONDARY, x, y, width, () -> { if (enabled.getAsBoolean()) run.run(); }), enabled);
    }
    /** 每个窗格使用自己的翻页历史，翻页不会改变另一窗格的文件夹或选择。 */
    private void paging(CatalogPage page, int x) {
        enabledWhen(addRenderableWidget(new ToolbarButton(x, bodyTop, 20, Theme.CONTROL_HEIGHT, text("previous_page"), Icons.CHEVRON_LEFT, () -> { if (page.canBack()) page.turn(false); })), page::canBack);
        enabledWhen(addRenderableWidget(new ToolbarButton(x + 22, bodyTop, 20, Theme.CONTROL_HEIGHT, text("next_page"), Icons.CHEVRON_RIGHT, () -> { if (page.next >= 0) page.turn(true); })), () -> page.next >= 0);
    }
    /** 系统文件夹只接受移入灯组，普通文件夹才显示可用修改动作。 */
    private boolean editableFolder() { return movingGroup == null && !id(folder).equals(GroupCatalog.UNCATEGORIZED); }
    /** 移动目标浏览期间禁止修改右侧条目，保持待移动对象身份和版本。 */
    private boolean editableGroup() { return movingGroup == null && selected != null; }
    /** 单击文件夹即进入；名称和选中对象来自同一服务端快照。 */
    private void selectFolder(int index) { folder = folders.rows.get(index).deepCopy(); search = ""; openFolder(); }
    /** 切换文件夹重置右侧局部草稿，已勾选的跨文件夹灯组仍保留。 */
    private void openFolder() {
        folderName = id(folder).equals(GroupCatalog.UNCATEGORIZED) ? "" : folder.get("name").getAsString();
        selected = null; name = ""; searchAt = 0; groups.open(id(folder), search); rebuildWidgets();
    }
    /** 选择灯组同步名称草稿；灯组选取不触发服务端目录变更。 */
    private void selectGroup(int index) {
        if (movingGroup != null) return;
        selected = groups.rows.get(index).deepCopy(); name = selected.get("name").getAsString();
        if (selection != null) {
            UUID id = id(selected);
            if (selection.contains(id)) selection.remove(id);
            else { if (single) selection.clear(); selection.add(id); }
        }
        rebuildWidgets();
    }
    /** 显式刷新确认放弃目录输入；自动通知不替换已选对象的编辑修订。 */
    private void refreshCatalog() {
        Runnable refresh = () -> { folder = defaultFolder(); movingGroup = null; originFolder = null; search = ""; folders.refresh(); openFolder(); };
        if (selected == null && name.isEmpty() && folderName.isEmpty() && movingGroup == null) refresh.run();
        else minecraft.setScreen(new ConfirmationScreen(this, text("refresh_catalog"), refresh));
    }
    /** 目录通知只刷新浏览页，保留编辑快照供服务端检测并发冲突。 */
    @Override public void catalogChanged() { folders.refresh(); groups.refresh(); }
    /** 停止输入一百五十毫秒后查询当前文件夹，避免逐键发送请求。 */
    @Override public void tick() {
        super.tick();
        if (searchAt != 0 && System.currentTimeMillis() >= searchAt) {
            searchAt = 0; groups.open(id(folder), search);
        }
    }
    /** 新文件夹创建成功后直接进入，省去切换分类模式和再次寻找条目。 */
    private void addFolder() {
        session.request("mutate", EditorSession.object("operation", "addCategory", "name", folderName), result -> {
            folder = result.getAsJsonObject("category"); search = ""; folders.refresh(); openFolder();
        });
    }
    /** 新灯组直接创建在当前文件夹内，目录确认成功后才清空输入。 */
    private void addGroup() { mutateGroup(EditorSession.object("operation", "addGroup", "name", name, "category", id(folder))); }
    /** 文件夹改名只提交原对象修订，拒绝陈旧输入静默覆盖其他玩家更改。 */
    private void renameFolder() {
        session.request("mutate", EditorSession.object("operation", "renameCategory", "id", id(folder), "revision", folder.get("revision").getAsLong(), "name", folderName), result -> {
            folder = result.getAsJsonObject("category"); folders.refresh(); groups.refresh();
        });
    }
    /** 灯组改名使用选中快照中的文件夹和版本，保持灯组稳定身份。 */
    private void renameGroup() {
        mutateGroup(EditorSession.object("operation", "updateGroup", "id", id(selected), "revision", selected.get("revision").getAsLong(),
                "name", name, "category", selected.get("categoryId").getAsString()));
    }
    /** 删除文件夹前说明灯组去向，确认后保留灯组及连接并返回系统文件夹。 */
    private void deleteFolder() {
        JsonObject target = folder.deepCopy();
        minecraft.setScreen(new ConfirmationScreen(this, text("delete_folder"), () ->
                session.request("mutate", EditorSession.object("operation", "deleteCategory", "id", id(target), "revision", target.get("revision").getAsLong()), ignored -> {
                    folder = defaultFolder(); search = ""; folders.refresh(); openFolder();
                })));
    }
    /** 组删除先请求服务端判断引用历史并生成令牌，不能绕过已有确认保护。 */
    private void deleteGroup() {
        JsonObject target = selected.deepCopy();
        session.request("mutate", EditorSession.object("operation", "prepareDelete", "id", id(target), "revision", target.get("revision").getAsLong()), result -> {
            if (minecraft.screen != this) return;
            if (!result.has("confirmation")) { removed(id(target)); return; }
            minecraft.setScreen(new ConfirmationScreen(this, UiText.error(result.get("message").getAsString()), () ->
                session.request("mutate", EditorSession.object("operation", "confirmDelete", "id", id(target),
                        "revision", target.get("revision").getAsLong(), "confirmation", result.get("confirmation").getAsString()), ignored -> removed(id(target)))));
        });
    }
    /** 删除成功才清除当前勾选并刷新；取消确认保留对象和设备草稿。 */
    private void removed(UUID id) { if (selection != null) selection.remove(id); clearGroup(); }
    /** 使用开始移动时的组快照和当前文件夹作为目标，失败时保留移动状态以便重试。 */
    private void move() {
        JsonObject target = movingGroup;
        session.request("mutate", EditorSession.object("operation", "updateGroup", "id", id(target),
                "revision", target.get("revision").getAsLong(), "name", target.get("name").getAsString(), "category", id(folder)), ignored -> {
            movingGroup = null; originFolder = null; clearGroup();
        });
    }
    /** 成功后刷新当前灯组页；失败由会话保留名称和对象草稿。 */
    private void mutateGroup(JsonObject data) { session.request("mutate", data, ignored -> clearGroup()); }
    /** 只清除右侧编辑状态，保留当前文件夹、搜索及跨文件夹选择。 */
    private void clearGroup() { selected = null; name = ""; groups.refresh(); rebuildWidgets(); }
    /** 两个窗格的标题行：左侧“文件夹”，右侧当前文件夹路径；底栏显示移动对象或已选数量。 */
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int x = bodyLeft, fw = folderWidth, gx = x + fw + 10, gw = bodyWidth - fw - 10;
        Theme.icon(g, Icons.FOLDER, x, bodyTop + 3, Theme.MUTED);
        g.drawString(font, text("folder"), x + 15, bodyTop + 5, Theme.MUTED, false);
        Theme.icon(g, Icons.FOLDER, gx, bodyTop + 3, Theme.ACCENT_TEXT);
        g.drawString(font, Theme.elide(font, UiText.folder(folder).getString() + " /", gw - 64), gx + 15, bodyTop + 5, Theme.TEXT, false);
        Theme.separator(g, x + fw + 4, bodyTop, bodyHeight);
        if (!session.error.isEmpty()) return;
        if (movingGroup != null) footerText(g, text("moving", movingGroup.get("name").getAsString()).getString(), Icons.MOVE, Theme.WARNING, false);
        else if (selection != null) footerText(g, text("selected_count", selection.size()).getString(), Icons.CHECK, Theme.MUTED, false);
    }
    /** 从服务端条目解析身份，不用显示名称建立连接。 */
    private static UUID id(JsonObject row) { return UUID.fromString(row.get("id").getAsString()); }
    /** 目录页面退出返回原设备对象，已确认全局变更不会回滚。 */
    @Override public void onClose() { folders.cancel(); groups.cancel(); minecraft.setScreen(parent); }
}
