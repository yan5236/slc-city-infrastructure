package top.nanhaiblog.slcatcityfacilities.control;

import java.util.*;
import top.nanhaiblog.slcatcityfacilities.block.SignalPhase;

/** 按实际引用组编译颜色区间；运行采样不遍历阶段或全局灯组目录。 */
public final class CompiledTiming {
    private record Span(long start, long end, SignalPhase phase) {}
    private record Colors(List<Span> motor, List<Span> pedestrian) {}
    private final Map<UUID, Colors> colors = new HashMap<>();
    private final long cycle;
    /** 累加阶段及集合变化后的过渡区间，精确加乘检测溢出。 */
    public CompiledTiming(List<TimingPlan.Stage> stages, int yellow, int clearance) {
        Map<UUID, List<Span>> lit = new HashMap<>(); long cursor = 0;
        for (int i = 0; i < stages.size(); i++) {
            var stage = stages.get(i); var next = stages.get((i + 1) % stages.size()).greenGroups();
            long end = Math.addExact(cursor, Math.multiplyExact((long) stage.seconds(), 20));
            add(lit, stage.greenGroups(), cursor, end, SignalPhase.GREEN); cursor = end;
            if (!stage.greenGroups().equals(next)) {
                Set<UUID> common = new HashSet<>(stage.greenGroups()); common.retainAll(next);
                Set<UUID> leaving = new HashSet<>(stage.greenGroups()); leaving.removeAll(next);
                long yellowEnd = Math.addExact(cursor, yellow * 20L);
                long clearEnd = Math.addExact(yellowEnd, clearance * 20L);
                add(lit, common, cursor, clearEnd, SignalPhase.GREEN);
                add(lit, leaving, cursor, yellowEnd, SignalPhase.YELLOW); cursor = clearEnd;
            }
        }
        cycle = cursor;
        lit.forEach((id, spans) -> colors.put(id, new Colors(fill(spans, false), fill(spans, true))));
    }
    /** 给实际亮灯组追加区间，不枚举从未引用的目录组。 */
    private static void add(Map<UUID, List<Span>> result, Set<UUID> groups, long start, long end, SignalPhase phase) {
        for (UUID id : groups) result.computeIfAbsent(id, ignored -> new ArrayList<>()).add(new Span(start, end, phase));
    }
    /** 补齐红灯间隙并合并相邻同色，人行黄灯在编译时归入红灯。 */
    private List<Span> fill(List<Span> lit, boolean pedestrian) {
        List<Span> rows = new ArrayList<>(); long cursor = 0;
        for (Span span : lit) {
            if (cursor < span.start()) append(rows, new Span(cursor, span.start(), SignalPhase.RED));
            append(rows, new Span(span.start(), span.end(), pedestrian && span.phase() == SignalPhase.YELLOW ? SignalPhase.RED : span.phase()));
            cursor = span.end();
        }
        if (cursor < cycle) append(rows, new Span(cursor, cycle, SignalPhase.RED));
        return List.copyOf(rows);
    }
    /** 合并连续同色，保证采样只需一次二分和最多一个跨周期检查。 */
    private static void append(List<Span> rows, Span span) {
        if (!rows.isEmpty() && rows.get(rows.size() - 1).phase() == span.phase()) {
            Span old = rows.remove(rows.size() - 1); rows.add(new Span(old.start(), span.end(), span.phase()));
        } else rows.add(span);
    }
    /** 返回完整周期刻数。 */
    public long cycleTicks() { return cycle; }
    /** 二分定位当前区间并拼接周期首尾同色；永久同色不显示倒计时。 */
    public TimingPlan.Sample sample(long elapsed, UUID id, boolean pedestrian) {
        Colors value = colors.get(id);
        if (value == null) return new TimingPlan.Sample(SignalPhase.RED, 0);
        List<Span> spans = pedestrian ? value.pedestrian() : value.motor();
        if (spans.size() == 1) return new TimingPlan.Sample(spans.get(0).phase(), 0);
        long offset = Math.floorMod(elapsed, cycle); int low = 0, high = spans.size() - 1;
        while (low < high) { int mid = (low + high) >>> 1; if (offset >= spans.get(mid).end()) low = mid + 1; else high = mid; }
        Span current = spans.get(low); long remaining = current.end() - offset;
        if (low == spans.size() - 1 && spans.get(0).phase() == current.phase()) remaining += spans.get(0).end();
        return new TimingPlan.Sample(current.phase(), remaining);
    }
}
