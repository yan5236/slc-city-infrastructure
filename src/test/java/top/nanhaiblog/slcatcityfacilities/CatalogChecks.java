package top.nanhaiblog.slcatcityfacilities;

import java.util.*;
import top.nanhaiblog.slcatcityfacilities.group.GroupCatalog;

/** 无游戏依赖的目录边界验证，不复制玩家等价流程。 */
public final class CatalogChecks {
    /** 聚合分类合并、陈旧写入、删除恢复及码点边界。 */
    public static void main(String[] args) {
        GroupCatalog c = new GroupCatalog();
        var category = c.addCategory("路口");
        var a = c.addGroup("A", category.id());
        var a2 = c.addGroup("A（2）", category.id());
        c.deleteCategory(category.id(), category.revision());
        check(c.group(a.id()).name().equals("A（3）"), "Suffix reserved original name");
        check(c.group(a2.id()).name().equals("A（2）"), "Original suffix preserved");
        var g = c.addGroup("  南北直行  ", GroupCatalog.UNCATEGORIZED);
        check(g.name().equals("南北直行"), "Name stripped");
        long before = c.revision();
        reject(() -> c.updateGroup(g.id(), 99, "更名", GroupCatalog.UNCATEGORIZED));
        check(c.revision() == before && c.group(g.id()).equals(g), "Conflict atomic");
        c.markReferenced(g.id());
        reject(() -> c.deleteGroup(g.id(), g.revision(), true, 12));
        reject(() -> c.deleteGroup(g.id(), c.group(g.id()).revision(), false, 12));
        c.deleteGroup(g.id(), c.group(g.id()).revision(), true, 12);
        UUID old = c.legacyId(0); c.deleteGroup(old, c.group(old).revision(), true, 20);
        GroupCatalog restored = new GroupCatalog(c.snapshot());
        check(restored.legacyId(0).equals(old) && restored.group(old) == null, "Deleted legacy not recreated");
        check(restored.deletion(g.id()).time() == 12, "Deletion time preserved");
        check(!new GroupCatalog().legacyId(0).equals(old), "Independent saves");
        String name = "灯".repeat(64);
        String renamed = GroupCatalog.availableName(name, new HashSet<>(Set.of(name)));
        check(renamed.codePointCount(0, renamed.length()) == 64 && renamed.endsWith("（2）"), "Suffix within bound");
        for (String invalid : List.of("", " ", "灯\n组", "灯\u200B组", "灯".repeat(65))) reject(() -> GroupCatalog.validateName(invalid));
        check(GroupCatalog.validateName("😀".repeat(64)).codePointCount(0, 128) == 64, "Unicode codepoints");
        var batch = new GroupCatalog(); var folder = batch.addCategory("批量"); var item = batch.addGroup("移动", folder.id());
        var prepared = top.nanhaiblog.slcatcityfacilities.group.CategoryRemoval.prepare(batch.snapshot(), folder.id(), folder.revision());
        batch.addCategory("无关修改"); batch.applyRemoval(prepared);
        check(batch.group(item.id()).categoryId().equals(GroupCatalog.UNCATEGORIZED), "Unrelated change allows prepared removal");
        var conflict = batch.addCategory("冲突"); var child = batch.addGroup("原名", conflict.id());
        var stale = top.nanhaiblog.slcatcityfacilities.group.CategoryRemoval.prepare(batch.snapshot(), conflict.id(), conflict.revision());
        batch.updateGroup(child.id(), child.revision(), "新名", conflict.id());
        reject(() -> batch.applyRemoval(stale));
        check(batch.category(conflict.id()) != null && batch.group(child.id()).categoryId().equals(conflict.id()), "Prepared removal conflict atomic");
        // 系统分类身份与语言无关，恢复旧中文或其他历史名称均保留组引用。
        var snapshot = c.snapshot();
        var categories = snapshot.categories().stream().map(value -> value.id().equals(GroupCatalog.UNCATEGORIZED)
                ? new GroupCatalog.Category(value.id(), "Uncategorized", value.revision()) : value).toList();
        var localized = new GroupCatalog(new GroupCatalog.Snapshot(categories, snapshot.groups(), snapshot.legacyIds(), snapshot.deletions(), snapshot.revision()));
        check(localized.snapshot().groups().equals(snapshot.groups()), "Localized system folder preserves group identities");
        reject(() -> localized.renameCategory(GroupCatalog.UNCATEGORIZED, 0, "Other"));
        check(new GroupCatalog(c.snapshot()).category(GroupCatalog.UNCATEGORIZED).name().equals("未分类"), "Old system folder remains loadable");
        System.out.println("Catalog checks passed");
    }
    /** 断言必须描述具体状态，失败立即结束验证。 */
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    /** 拒绝场景必须抛出业务校验异常，不能仅检查执行完毕。 */
    private static void reject(Runnable action) {
        try { action.run(); } catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Expected rejection");
    }
}
