package top.nanhaiblog.slcatcityfacilities.group;

import java.util.*;

/** 存档级目录规则；不持有世界、玩家或灯态，所有变更先校验再提交。 */
public final class GroupCatalog {
    public static final UUID UNCATEGORIZED = new UUID(0, 0);
    private final Map<UUID, Category> categories = new LinkedHashMap<>();
    private final Map<UUID, Group> groups = new LinkedHashMap<>();
    private final Map<UUID, Deletion> deletions = new HashMap<>();
    private final List<UUID> legacyIds;
    private long revision;
    /** 分类修订仅因自身修改而变化。 */
    public record Category(UUID id, String name, long revision) {}
    /** 历史引用标记不能当作当前引用计数。 */
    public record Group(UUID id, String name, UUID categoryId, long revision, boolean everReferenced) {}
    /** 删除事件以主世界游戏刻及序号排序，用于恢复未加载柜体。 */
    public record Deletion(UUID id, long time, long sequence) {}
    /** 不可变存档快照，旧组映射永远保留。 */
    public record Snapshot(List<Category> categories, List<Group> groups, List<UUID> legacyIds,
                           List<Deletion> deletions, long revision) {}
    /** 仅在首次创建目录时初始化八组，禁止用于损坏存档回退。 */
    public GroupCatalog() {
        categories.put(UNCATEGORIZED, new Category(UNCATEGORIZED, "未分类", 0));
        var ids = new ArrayList<UUID>();
        for (int i = 0; i < 8; i++) {
            UUID id = UUID.randomUUID(); ids.add(id);
            groups.put(id, new Group(id, Character.toString('A' + i), UNCATEGORIZED, 0, true));
        }
        legacyIds = List.copyOf(ids);
    }
    /** 严格恢复快照，拒绝重复身份、悬空分类和丢失的迁移映射。 */
    public GroupCatalog(Snapshot s) {
        legacyIds = List.copyOf(s.legacyIds()); revision = s.revision();
        if (legacyIds.size() != 8 || new HashSet<>(legacyIds).size() != 8 || revision < 0)
            throw new IllegalArgumentException("Invalid catalog mapping");
        for (Category c : s.categories()) {
            if (!validateName(c.name()).equals(c.name()) || c.revision() < 0 || c.revision() > revision || categories.putIfAbsent(c.id(), c) != null)
                throw new IllegalArgumentException("Invalid category");
        }
        if (!categories.containsKey(UNCATEGORIZED)
                || categories.values().stream().map(Category::name).distinct().count() != categories.size())
            throw new IllegalArgumentException("Invalid categories");
        Set<String> groupNames = new HashSet<>();
        for (Group g : s.groups()) {
            requireCategory(g.categoryId());
            if (!groupNames.add(g.categoryId() + ":" + g.name())) throw new IllegalArgumentException("Duplicate group name");
            if (!validateName(g.name()).equals(g.name()) || g.revision() < 0 || g.revision() > revision || groups.putIfAbsent(g.id(), g) != null)
                throw new IllegalArgumentException("Invalid group");
        }
        Set<Long> sequences = new HashSet<>();
        for (Deletion d : s.deletions()) {
            if (groups.containsKey(d.id()) || d.sequence() <= 0 || d.sequence() > revision
                    || !sequences.add(d.sequence()) || deletions.putIfAbsent(d.id(), d) != null)
                throw new IllegalArgumentException("Invalid deletion");
        }
        if (legacyIds.stream().anyMatch(id -> !groups.containsKey(id) && !deletions.containsKey(id)))
            throw new IllegalArgumentException("Missing legacy identity");
    }
    /** 导出只读快照，调用方不能绕过修订规则写入。 */
    public Snapshot snapshot() {
        return new Snapshot(List.copyOf(categories.values()), List.copyOf(groups.values()), legacyIds,
                deletions.values().stream().sorted(Comparator.comparingLong(Deletion::sequence)).toList(), revision);
    }
    /** 返回分页快照修订，不用于单对象冲突判断。 */
    public long revision() { return revision; }
    /** 解析有效组；已删除和未分配均返回空。 */
    public Group group(UUID id) { return groups.get(id); }
    /** 返回分类，缺失时为空。 */
    public Category category(UUID id) { return categories.get(id); }
    /** 按引用身份查询删除事件，不扫描全局墓碑。 */
    public Deletion deletion(UUID id) { return deletions.get(id); }
    /** 旧组编号映射永久不变，目标删除也不重建。 */
    public UUID legacyId(int index) { return legacyIds.get(index); }
    /** 新增分类前验证名称唯一性，失败不改变修订。 */
    public Category addCategory(String raw) {
        String name = validateName(raw); uniqueCategory(name, null);
        Category value = new Category(UUID.randomUUID(), name, 0);
        categories.put(value.id(), value); revision++; return value;
    }
    /** 分类改名只比较该分类修订，无关变更不产生冲突。 */
    public Category renameCategory(UUID id, long expected, String raw) {
        Category old = editableCategory(id, expected); String name = validateName(raw); uniqueCategory(name, id);
        Category value = new Category(id, name, old.revision() + 1);
        categories.put(id, value); revision++; return value;
    }
    /** 新组使用随机身份，不复活旧映射或墓碑。 */
    public Group addGroup(String raw, UUID categoryId) {
        String name = validateName(raw); requireCategory(categoryId); uniqueGroup(name, categoryId, null);
        Group value = new Group(UUID.randomUUID(), name, categoryId, 0, false);
        groups.put(value.id(), value); revision++; return value;
    }
    /** 主动改名和移动始终拒绝重名，保留身份与引用历史。 */
    public Group updateGroup(UUID id, long expected, String raw, UUID categoryId) {
        Group old = requireGroup(id, expected); String name = validateName(raw);
        requireCategory(categoryId); uniqueGroup(name, categoryId, id);
        Group value = new Group(id, name, categoryId, old.revision() + 1, old.everReferenced());
        groups.put(id, value); revision++; return value;
    }
    /** 首次引用递增对象修订，使之前的删除确认失效。 */
    public void markReferenced(UUID id) {
        Group old = groups.get(id);
        if (old != null && !old.everReferenced()) {
            groups.put(id, new Group(id, old.name(), old.categoryId(), old.revision() + 1, true)); revision++;
        }
    }
    /** 网络层验证玩家令牌后调用；历史引用组要求显式确认。 */
    public void deleteGroup(UUID id, long expected, boolean confirmed, long time) {
        Group old = requireGroup(id, expected);
        if (old.everReferenced() && !confirmed) throw new IllegalArgumentException("error.slcatcityfacilities.confirm_delete");
        groups.remove(id); deletions.put(id, new Deletion(id, time, ++revision));
    }
    /** 先预留本批不冲突原名，再分配序号，完整计算成功才提交合并。 */
    public void deleteCategory(UUID id, long expected) { applyRemoval(CategoryRemoval.prepare(snapshot(), id, expected)); }
    /** 主线程复核本批组和目标名称，失败不移动任何组，无关目录修改不造成冲突。 */
    public void applyRemoval(CategoryRemoval.Prepared prepared) {
        editableCategory(prepared.category(), prepared.revision());
        var moving = groups.values().stream().filter(g -> g.categoryId().equals(prepared.category())).toList();
        if (moving.size() != prepared.originals().size() || moving.stream().anyMatch(g -> !g.equals(prepared.originals().get(g.id()))))
            throw new IllegalArgumentException("error.slcatcityfacilities.category_groups_changed");
        Set<String> names = new HashSet<>();
        groups.values().stream().filter(g -> g.categoryId().equals(UNCATEGORIZED)).forEach(g -> names.add(g.name()));
        for (var group : moving) if (!names.add(prepared.names().get(group.id()))) throw new IllegalArgumentException("error.slcatcityfacilities.uncategorized_changed");
        for (var group : moving) groups.put(group.id(), new Group(group.id(), prepared.names().get(group.id()), UNCATEGORIZED,
                group.revision() + 1, group.everReferenced()));
        categories.remove(prepared.category()); revision++;
    }
    /** 分配未占用名称，按码点截断主体，完整保留序号后缀。 */
    public static String availableName(String name, Set<String> occupied) {
        if (occupied.add(name)) return name;
        for (long i = 2; ; i++) {
            String suffix = "（" + i + "）";
            int count = Math.min(name.codePointCount(0, name.length()), 64 - suffix.length());
            String candidate = name.substring(0, name.offsetByCodePoints(0, count)) + suffix;
            if (occupied.add(candidate)) return candidate;
        }
    }
    /** 名称按码点计长，拒绝控制符、格式码、换行及孤立代理项。 */
    public static String validateName(String raw) {
        if (raw.codePoints().anyMatch(c -> Character.isISOControl(c) || Character.getType(c) == Character.FORMAT || c == 0x2028 || c == 0x2029))
            throw new IllegalArgumentException("error.slcatcityfacilities.name_controls");
        String name = raw.strip(); int count = name.codePointCount(0, name.length());
        if (count < 1 || count > 64 || name.codePoints().anyMatch(c -> Character.isISOControl(c)
                || Character.getType(c) == Character.FORMAT || Character.getType(c) == Character.SURROGATE
                || c == 0x2028 || c == 0x2029)) throw new IllegalArgumentException("error.slcatcityfacilities.name_length");
        return name;
    }
    /** 验证目标存在且对象修订匹配，否则保留原数据。 */
    public Group requireGroup(UUID id, long expected) {
        Group value = groups.get(id);
        if (value == null) throw new IllegalArgumentException("error.slcatcityfacilities.group_deleted");
        if (value.revision() != expected) throw new IllegalArgumentException("error.slcatcityfacilities.config_changed");
        return value;
    }
    /** 拒绝悬空分类引用。 */
    private void requireCategory(UUID id) {
        if (!categories.containsKey(id)) throw new IllegalArgumentException("error.slcatcityfacilities.category_deleted");
    }
    /** 保留分类不可修改，其他分类要求对象修订匹配。 */
    private Category editableCategory(UUID id, long expected) {
        requireCategory(id); Category old = categories.get(id);
        if (id.equals(UNCATEGORIZED)) throw new IllegalArgumentException("error.slcatcityfacilities.uncategorized_readonly");
        if (old.revision() != expected) throw new IllegalArgumentException("error.slcatcityfacilities.category_changed");
        return old;
    }
    /** 分类全局判重，允许目标自身保留原名。 */
    private void uniqueCategory(String name, UUID except) {
        if (categories.values().stream().anyMatch(c -> !c.id().equals(except) && c.name().equals(name)))
            throw new IllegalArgumentException("error.slcatcityfacilities.category_duplicate");
    }
    /** 灯组只在同分类内判重，跨分类同名合法。 */
    private void uniqueGroup(String name, UUID categoryId, UUID except) {
        if (groups.values().stream().anyMatch(g -> !g.id().equals(except) && g.categoryId().equals(categoryId) && g.name().equals(name)))
            throw new IllegalArgumentException("error.slcatcityfacilities.group_duplicate");
    }
}
