package top.nanhaiblog.slcatcityfacilities.control;

import java.util.*;
import java.util.function.UnaryOperator;
import com.google.gson.Gson;
import top.nanhaiblog.slcatcityfacilities.block.SignalPhase;

/** 不可变阶段方案；稳定组身份替代掩码，计算由编译时间轴承担。 */
public final class TimingPlan {
    public static final String PRESET = "1:30;2:15;4:30;8:15";
    private static final Gson JSON = new Gson();
    private final List<Stage> stages;
    private final int yellow;
    private final int clearance;
    private final CompiledTiming compiled;
    /** 阶段身份在重排和编辑后保持不变；空集合代表全红阶段。 */
    public record Stage(UUID id, int seconds, Set<UUID> greenGroups) {
        /** 防御性复制集合，草稿不能改变已运行的方案。 */
        public Stage { Objects.requireNonNull(id); greenGroups = Set.copyOf(greenGroups); }
        /** 仅供旧存档和现有回归入口生成待迁移占位身份。 */
        public Stage(int mask, int seconds) { this(UUID.randomUUID(), seconds, legacyGroups(mask)); }
        /** 旧格式桥接只接受八个占位组；正式方案保存使用稳定身份集合。 */
        public int mask() {
            int mask = 0;
            for (UUID id : greenGroups) { int index = legacyIndex(id); if (index >= 0) mask |= 1 << index; }
            return mask;
        }
    }
    /** 剩余刻数为零表示持续同色，显示出口限制数值而不截断时钟。 */
    public record Sample(SignalPhase phase, long remainingTicks) {
        /** 向上取整并限制到现有显示字段范围，避免长周期溢出。 */
        public int seconds() { return (int) Math.min(Integer.MAX_VALUE, remainingTicks / 20 + (remainingTicks % 20 == 0 ? 0 : 1)); }
    }
    /** 编码对象只保存阶段和时长，编译索引按加载重建。 */
    private record Data(List<Stage> stages, int yellow, int clearance) {}
    /** 校验阶段身份和时长；阶段数量由传输资源预算控制，不设业务上限。 */
    public TimingPlan(List<Stage> stages, int yellow, int clearance) {
        if (stages.isEmpty() || yellow < 1 || yellow > 10 || clearance < 1 || clearance > 10)
            throw new IllegalArgumentException("error.slcatcityfacilities.plan_stages");
        Set<UUID> ids = new HashSet<>();
        for (Stage s : stages) if (s.seconds() < 1 || s.seconds() > 600 || !ids.add(s.id()))
            throw new IllegalArgumentException("error.slcatcityfacilities.plan_duration");
        this.stages = List.copyOf(stages); this.yellow = yellow; this.clearance = clearance;
        compiled = new CompiledTiming(this.stages, yellow, clearance);
    }
    /** 仅解析原八组存档格式，保留原非法掩码和长度校验。 */
    public static TimingPlan parse(String text, int yellow, int clearance) {
        if (text.startsWith("{")) return decode(text);
        if (text.length() > 256) throw new IllegalArgumentException("Legacy plan too long");
        List<Stage> rows = new ArrayList<>();
        for (String row : text.split(";", -1)) {
            String[] fields = row.split(":", -1);
            if (fields.length != 2) throw new IllegalArgumentException("Invalid legacy stage");
            int mask = Integer.parseInt(fields[0]);
            if (mask < 1 || mask > 255) throw new IllegalArgumentException("Invalid legacy mask");
            rows.add(new Stage(mask, Integer.parseInt(fields[1])));
        }
        return new TimingPlan(rows, yellow, clearance);
    }
    /** 新格式解码后重新执行全部业务验证，拒绝损坏或缺失字段。 */
    public static TimingPlan decode(String text) {
        try { Data data = JSON.fromJson(text, Data.class); return new TimingPlan(data.stages(), data.yellow(), data.clearance()); }
        catch (RuntimeException invalid) { throw new IllegalArgumentException("error.slcatcityfacilities.invalid_plan", invalid); }
    }
    /** 完整方案供存档及分块传输使用，不放入区块显示包。 */
    public String encode() { return JSON.toJson(new Data(stages, yellow, clearance)); }
    /** 返回不可变阶段表供客户端复制草稿。 */
    public List<Stage> stages() { return stages; }
    /** 返回黄灯秒数。 */
    public int yellow() { return yellow; }
    /** 返回清空间隔秒数。 */
    public int clearance() { return clearance; }
    /** 返回使用精确运算编译的长整型周期。 */
    public long cycleTicks() { return compiled.cycleTicks(); }
    /** 返回本方案引用身份，用于删除事件查询和持久引用标记。 */
    public Set<UUID> groups() {
        Set<UUID> ids = new HashSet<>(); stages.forEach(s -> ids.addAll(s.greenGroups())); return Set.copyOf(ids);
    }
    /** 按身份映射阶段，空结果移除引用但保留阶段及顺序。 */
    public TimingPlan mapGroups(UnaryOperator<UUID> resolve) {
        List<Stage> rows = new ArrayList<>();
        for (Stage s : stages) {
            Set<UUID> groups = new HashSet<>();
            for (UUID id : s.greenGroups()) { UUID value = resolve.apply(id); if (value != null) groups.add(value); }
            rows.add(new Stage(s.id(), s.seconds(), groups));
        }
        return new TimingPlan(rows, yellow, clearance);
    }
    /** 按稳定组身份二分采样，人行黄灯转换为红灯后合并倒计时。 */
    public Sample sample(long elapsed, UUID group, boolean pedestrian) { return compiled.sample(elapsed, group, pedestrian); }
    /** 原八组回归入口通过占位身份调用同一计算路径。 */
    public Sample sample(long elapsed, int group, boolean pedestrian) { return sample(elapsed, legacyId(group), pedestrian); }
    /** 旧编号占位身份只存在于迁移前，不能直接成为新目录组。 */
    public static UUID legacyId(int index) { return new UUID(0, index + 1); }
    /** 识别旧占位身份，普通随机身份返回负一。 */
    public static int legacyIndex(UUID id) {
        return id.getMostSignificantBits() == 0 && id.getLeastSignificantBits() >= 1 && id.getLeastSignificantBits() <= 8
                ? (int) id.getLeastSignificantBits() - 1 : -1;
    }
    /** 将旧掩码转换为占位集合，后续由存档唯一映射解析。 */
    private static Set<UUID> legacyGroups(int mask) {
        Set<UUID> ids = new HashSet<>(); for (int i = 0; i < 8; i++) if ((mask & (1 << i)) != 0) ids.add(legacyId(i)); return ids;
    }
}
