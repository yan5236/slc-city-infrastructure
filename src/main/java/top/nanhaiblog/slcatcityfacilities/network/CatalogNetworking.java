package top.nanhaiblog.slcatcityfacilities.network;

import com.google.gson.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import net.minecraft.server.level.ServerPlayer;
import top.nanhaiblog.slcatcityfacilities.group.*;

/** 全局目录的分页和对象操作；权限由设备会话统一校验。 */
public final class CatalogNetworking {
    private static final Gson JSON = new Gson();
    /** 静态操作入口不保存业务状态。 */
    private CatalogNetworking() {}
    /** 依据目录修订返回最多六十四行，并限制实际编码大小。 */
    public static JsonObject page(GroupCatalog catalog, JsonObject data) {
        long expected = data.get("revision").getAsLong();
        if (expected >= 0 && expected != catalog.revision()) throw new IllegalArgumentException("error.slcatcityfacilities.catalog_changed");
        int offset = data.get("offset").getAsInt();
        if (offset < 0) throw new IllegalArgumentException("error.slcatcityfacilities.invalid_page");
        String search = data.get("search").getAsString().strip().toLowerCase(Locale.ROOT);
        if (search.codePointCount(0, search.length()) > 64) throw new IllegalArgumentException("error.slcatcityfacilities.search_length");
        String category = data.get("category").getAsString();
        boolean categories = data.get("categories").getAsBoolean();
        var snapshot = catalog.snapshot();
        List<?> rows = categories ? snapshot.categories().stream().filter(c -> c.name().toLowerCase(Locale.ROOT).contains(search))
                .sorted(Comparator.comparing(GroupCatalog.Category::name)).toList() : snapshot.groups().stream()
                .filter(g -> (category.isEmpty() || g.categoryId().toString().equals(category)) && g.name().toLowerCase(Locale.ROOT).contains(search))
                .sorted(Comparator.comparing(GroupCatalog.Group::name).thenComparing(g -> g.id().toString())).toList();
        JsonObject result = new JsonObject(); result.addProperty("revision", catalog.revision());
        JsonArray page = new JsonArray(); int end = Math.min(offset, rows.size()); int bytes = 256;
        while (end < rows.size() && page.size() < 64) {
            JsonElement row = JSON.toJsonTree(rows.get(end));
            if (!categories) {
                var group = (GroupCatalog.Group) rows.get(end);
                row.getAsJsonObject().add("displayName", groupName(catalog, group));
            }
            int size = row.toString().getBytes(StandardCharsets.UTF_8).length;
            if (bytes + size > 20 * 1024) break;
            page.add(row); bytes += size; end++;
        }
        result.add("rows", page); result.addProperty("next", end < rows.size() ? end : -1); return result;
    }
    /** 只传分类身份及原始名称；系统分类和路径格式交给各客户端翻译。 */
    public static JsonObject groupName(GroupCatalog catalog, GroupCatalog.Group group) {
        JsonObject result = new JsonObject();
        if (group != null) {
            result.addProperty("name", group.name());
            result.addProperty("categoryId", group.categoryId().toString());
            result.addProperty("categoryName", catalog.category(group.categoryId()).name());
        }
        return result;
    }
    /** 单对象变更不比较目录总修订；删除令牌绑定玩家会话和对象版本。 */
    public static JsonObject mutate(ServerPlayer player, ConfigSessions.Session session, GroupCatalog catalog, JsonObject data) {
        String operation = data.get("operation").getAsString();
        UUID id = data.has("id") ? UUID.fromString(data.get("id").getAsString()) : null;
        long expected = data.has("revision") ? data.get("revision").getAsLong() : 0;
        JsonObject result = new JsonObject();
        switch (operation) {
            case "addCategory" -> result.add("category", JSON.toJsonTree(catalog.addCategory(data.get("name").getAsString())));
            case "renameCategory" -> result.add("category", JSON.toJsonTree(catalog.renameCategory(id, expected, data.get("name").getAsString())));
            case "deleteCategory" -> catalog.deleteCategory(id, expected);
            case "addGroup" -> result.add("group", JSON.toJsonTree(catalog.addGroup(data.get("name").getAsString(), UUID.fromString(data.get("category").getAsString()))));
            case "updateGroup" -> result.add("group", JSON.toJsonTree(catalog.updateGroup(id, expected, data.get("name").getAsString(), UUID.fromString(data.get("category").getAsString()))));
            case "prepareDelete" -> {
                var group = catalog.requireGroup(id, expected);
                if (!group.everReferenced()) catalog.deleteGroup(id, expected, false, ConfigSessions.now(player));
                else {
                    session.deleteToken = UUID.randomUUID(); session.deleteGroup = id; session.deleteRevision = expected;
                    session.deleteExpires = ConfigSessions.now(player) + 1200;
                    result.addProperty("confirmation", session.deleteToken.toString());
                    result.addProperty("message", top.nanhaiblog.slcatcityfacilities.control.LoadedControlReferences.contains((net.minecraft.server.level.ServerLevel) player.level(), id)
                            ? "error.slcatcityfacilities.delete_referenced" : "error.slcatcityfacilities.delete_maybe_referenced");
                }
            }
            case "confirmDelete" -> {
                if (session.deleteToken == null || !session.deleteToken.toString().equals(data.get("confirmation").getAsString())
                        || !Objects.equals(session.deleteGroup, id) || session.deleteRevision != expected
                        || ConfigSessions.now(player) > session.deleteExpires) throw new IllegalArgumentException("error.slcatcityfacilities.delete_expired");
                catalog.deleteGroup(id, expected, true, ConfigSessions.now(player)); session.deleteToken = null;
            }
            default -> throw new IllegalArgumentException("error.slcatcityfacilities.unknown_catalog");
        }
        result.addProperty("revision", catalog.revision()); return result;
    }
}
