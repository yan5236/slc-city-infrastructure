package top.nanhaiblog.slcatcityfacilities.client;

import com.google.gson.JsonObject;
import java.util.*;

/** 单个目录窗格的分页快照；不持有控件或修改目录，只负责查询与取消过期响应。 */
final class CatalogPage {
    final List<JsonObject> rows = new ArrayList<>();
    private final EditorSession session;
    private final boolean folders;
    private final Deque<Integer> previous = new ArrayDeque<>();
    private UUID request;
    private String category = "", search = "";
    private int offset, generation;
    private long revision = -1;
    int next = -1, scroll;

    /** 每个窗格独立持有页码与滚动位置；会话沿用父设备的权限上下文。 */
    CatalogPage(EditorSession session, boolean folders) { this.session = session; this.folders = folders; }
    /** 切换文件夹或搜索条件时清空分页历史，迟到响应不得混入新目录。 */
    void open(UUID category, String search) {
        this.category = category == null ? "" : category.toString(); this.search = search; refresh();
    }
    /** 显式刷新只重置浏览快照，不替换页面持有的编辑对象修订。 */
    void refresh() { offset = 0; previous.clear(); revision = -1; fetch(); }
    /** 只有存在前页历史时才能返回，避免构造无效偏移。 */
    boolean canBack() { return !previous.isEmpty(); }
    /** 分页只改变当前窗格；前页偏移使用服务端实际返回的分页边界。 */
    void turn(boolean forward) {
        if (forward) { if (next < 0) return; previous.push(offset); offset = next; }
        else { if (previous.isEmpty()) return; offset = previous.pop(); }
        fetch();
    }
    /** 清空旧行后发送有界查询，保存服务端修订并忽略已取消查询的回调。 */
    private void fetch() {
        cancel(); int current = generation;
        rows.clear(); scroll = 0; next = -1;
        request = session.request("page", EditorSession.object("revision", revision, "offset", offset,
                "search", search, "category", category, "categories", folders), result -> {
            if (current != generation) return;
            result.getAsJsonArray("rows").forEach(row -> rows.add(row.getAsJsonObject()));
            if (!folders) rows.forEach(row -> session.groupNames.put(UUID.fromString(row.get("id").getAsString()), UiText.group(row.getAsJsonObject("displayName"))));
            revision = result.get("revision").getAsLong(); next = result.get("next").getAsInt();
        });
    }
    /** 页面退出或新请求开始时注销回调，阻止迟到结果污染当前屏幕。 */
    void cancel() { generation++; session.cancel(request); request = null; }
}
