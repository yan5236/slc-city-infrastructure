package top.nanhaiblog.slcatcityfacilities.group;

import java.util.*;

/** 分类合并的纯计算准备阶段，可在工作线程计算名称后由主线程提交。 */
public final class CategoryRemoval {
    /** 保存分类版本和每个待移动组的原版本，提交时只比较相关对象。 */
    public record Prepared(UUID category, long revision, Map<UUID, GroupCatalog.Group> originals, Map<UUID, String> names) {}
    /** 纯规则工具无需实例。 */
    private CategoryRemoval() {}
    /** 保留未分类和本批不冲突原名，再为冲突组按稳定身份分配序号。 */
    public static Prepared prepare(GroupCatalog.Snapshot snapshot, UUID category, long expected) {
        var old = snapshot.categories().stream().filter(c -> c.id().equals(category)).findFirst().orElseThrow(() -> new IllegalArgumentException("error.slcatcityfacilities.category_deleted"));
        if (category.equals(GroupCatalog.UNCATEGORIZED) || old.revision() != expected) throw new IllegalArgumentException("error.slcatcityfacilities.category_readonly_changed");
        var moving = snapshot.groups().stream().filter(g -> g.categoryId().equals(category)).sorted(Comparator.comparing(g -> g.id().toString())).toList();
        Set<String> occupied = new HashSet<>();
        snapshot.groups().stream().filter(g -> g.categoryId().equals(GroupCatalog.UNCATEGORIZED)).forEach(g -> occupied.add(g.name()));
        Map<UUID, String> names = new HashMap<>(); Map<UUID, GroupCatalog.Group> originals = new HashMap<>();
        for (var g : moving) { originals.put(g.id(), g); if (occupied.add(g.name())) names.put(g.id(), g.name()); }
        for (var g : moving) if (!names.containsKey(g.id())) names.put(g.id(), GroupCatalog.availableName(g.name(), occupied));
        return new Prepared(category, expected, Map.copyOf(originals), Map.copyOf(names));
    }
}
