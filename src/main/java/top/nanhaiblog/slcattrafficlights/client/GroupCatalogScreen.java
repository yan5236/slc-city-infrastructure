package top.nanhaiblog.slcattrafficlights.client;

import com.google.gson.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import top.nanhaiblog.slcattrafficlights.client.ui.*;
import top.nanhaiblog.slcattrafficlights.group.GroupCatalog;

/** 单层文件夹浏览器；左侧定位文件夹，右侧管理灯组，设备选择保存在独立草稿中。 */
public final class GroupCatalogScreen extends ModernScreen {
    private final ModernScreen parent;
    private final Set<UUID> selection;
    private final boolean single;
    private final Consumer<Set<UUID>> chosen;
    private final CatalogPage folders, groups;
    private final Map<FlatButton, BooleanSupplier> availability = new HashMap<>();
    private JsonObject folder = defaultFolder(), selected, movingGroup, originFolder;
    private String folderName = "", name = "", search = "";
    private boolean started;
    private long searchAt;

    /** 选择集合是独立副本，取消选择不会改变父页面草稿。 */
    public GroupCatalogScreen(ModernScreen parent, Set<UUID> selection, boolean single, Consumer<Set<UUID>> chosen) {
        super(selection == null ? "灯组管理" : "选择灯组", parent.session);
        this.parent = parent; this.selection = selection == null ? null : new HashSet<>(selection);
        this.single = single; this.chosen = chosen;
        folders = new CatalogPage(session, true); groups = new CatalogPage(session, false);
    }
    /** 未分类作为系统文件夹保留，与原目录的零身份兼容，不能改名或删除。 */
    private static JsonObject defaultFolder() { return EditorSession.object("id", GroupCatalog.UNCATEGORIZED, "name", "未分类", "revision", 0); }
    /** 双窗格在最小窗口仍有独立名称框、操作区和分页按钮，底部保留返回动作。 */
    @Override protected void init() {
        super.init(); availability.clear();
        int x = left + 8, w = panelWidth - 16, fw = Math.max(94, w / 3), gx = x + fw + 8, gw = w - fw - 8;
        action("新建文件夹", x, top + 34, fw, () -> !folderName.isBlank() && movingGroup == null, this::addFolder);
        field(search, gx, top + 34, gw - 48, 128, value -> { search = value; searchAt = System.currentTimeMillis() + 150; })
                .setHint(Component.literal("搜索当前文件夹"));
        button("刷新", gx + gw - 44, top + 34, 44, false, this::refreshCatalog);
        paging(folders, x + fw - 44); paging(groups, gx + gw - 44);
        int listTop = top + 80, listHeight = Math.max(24, footer - listTop - 66);
        addRenderableWidget(new RowList(x, listTop, fw, listHeight, folders.rows::size,
                i -> folders.rows.get(i).get("name").getAsString(), i -> id(folders.rows.get(i)).equals(id(folder)),
                this::selectFolder, folders.scroll, value -> folders.scroll = value));
        addRenderableWidget(new RowList(gx, listTop, gw, listHeight, groups.rows::size,
                i -> (selection != null && selection.contains(id(groups.rows.get(i))) ? "✓ " : "") + groups.rows.get(i).get("name").getAsString(),
                i -> selected != null && id(groups.rows.get(i)).equals(id(selected)), this::selectGroup, groups.scroll, value -> groups.scroll = value));
        field(folderName, x, footer - 64, fw, 128, value -> folderName = value).setHint(Component.literal("文件夹名称"));
        field(name, gx, footer - 64, gw, 128, value -> name = value).setHint(Component.literal("灯组名称"));
        action("改名", x, footer - 38, fw / 2 - 2, this::editableFolder, this::renameFolder);
        action("删除", x + fw / 2 + 2, footer - 38, fw / 2 - 2, this::editableFolder, this::deleteFolder);
        int bw = (gw - 12) / 4;
        action("新增", gx, footer - 38, bw, () -> movingGroup == null && !name.isBlank(), this::addGroup);
        action("改名", gx + bw + 4, footer - 38, bw, this::editableGroup, this::renameGroup);
        action("删除", gx + (bw + 4) * 2, footer - 38, bw, this::editableGroup, this::deleteGroup);
        action("移动", gx + (bw + 4) * 3, footer - 38, bw, this::editableGroup, () -> {
            movingGroup = selected.deepCopy(); originFolder = folder.deepCopy(); rebuildWidgets();
        });
        action(movingGroup != null ? "移入此文件夹" : selection == null ? "返回" : "完成选择", x, footer, w / 2 - 3,
                () -> movingGroup == null || !movingGroup.get("categoryId").getAsString().equals(id(folder).toString()), () -> {
            if (movingGroup != null) { move(); return; }
            if (chosen != null) chosen.accept(Set.copyOf(selection)); onClose();
        });
        button(movingGroup != null ? "取消移动" : selection != null && single ? "未分配" : "取消", x + w / 2 + 3, footer, w / 2 - 3, false, () -> {
            if (movingGroup != null) { folder = originFolder; movingGroup = null; originFolder = null; openFolder(); return; }
            if (selection != null && single) { selection.clear(); chosen.accept(Set.of()); }
            onClose();
        });
        updateActions();
        if (!started) { started = true; folders.open(null, ""); groups.open(id(folder), search); }
    }
    /** 操作按钮的启用条件随输入和异步分页更新，避免响应时重建控件打断中文输入。 */
    private FlatButton action(String text, int x, int y, int width, BooleanSupplier enabled, Runnable run) {
        FlatButton result = button(text, x, y, width, y == footer, () -> { if (enabled.getAsBoolean()) run.run(); });
        availability.put(result, enabled); return result;
    }
    /** 每个窗格使用自己的翻页历史，翻页不会改变另一窗格的文件夹或选择。 */
    private void paging(CatalogPage page, int x) {
        action("‹", x, top + 56, 20, page::canBack, () -> page.turn(false));
        action("›", x + 24, top + 56, 20, () -> page.next >= 0, () -> page.turn(true));
    }
    /** 渲染前更新可操作状态，不依赖控件重建，也不清除输入框焦点。 */
    private void updateActions() { availability.forEach((button, enabled) -> button.active = enabled.getAsBoolean()); }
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
        else minecraft.setScreen(new ConfirmationScreen(this, "刷新将放弃当前目录输入", refresh));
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
        minecraft.setScreen(new ConfirmationScreen(this, "删除文件夹并将灯组移入未分类？", () ->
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
            minecraft.setScreen(new ConfirmationScreen(this, result.get("message").getAsString(), () ->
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
    /** 路径明确显示右侧文件夹，移动时标题显示源灯组，长名称按可用宽度省略。 */
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        updateActions(); super.render(g, mouseX, mouseY, partialTick);
        int x = left + 8, w = panelWidth - 16, fw = Math.max(94, w / 3), gx = x + fw + 8, gw = w - fw - 8;
        g.drawString(font, "文件夹", x, top + 62, Theme.MUTED, false);
        g.drawString(font, Theme.elide(font, folder.get("name").getAsString() + " /", gw - 48), gx, top + 62, Theme.TEXT, false);
        if (movingGroup != null) g.drawString(font, Theme.elide(font, "移动：" + movingGroup.get("name").getAsString(), w / 2), x + w / 2, top + 12, Theme.MUTED, false);
        else if (selection != null) g.drawString(font, "已选 " + selection.size(), x + w - 60, top + 12, Theme.MUTED, false);
    }
    /** 从服务端条目解析身份，不用显示名称建立连接。 */
    private static UUID id(JsonObject row) { return UUID.fromString(row.get("id").getAsString()); }
    /** 目录页面退出返回原设备对象，已确认全局变更不会回滚。 */
    @Override public void onClose() { folders.cancel(); groups.cancel(); minecraft.setScreen(parent); }
}
