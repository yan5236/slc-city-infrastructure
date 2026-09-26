package top.nanhaiblog.slcatcityfacilities.control;

import java.util.*;
import top.nanhaiblog.slcatcityfacilities.block.SignalPhase;
import top.nanhaiblog.slcatcityfacilities.group.GroupCatalog;

/** 保存当前与待切换时间轴，按删除事件恢复卸载期间的周期边界。 */
public final class ControllerTimeline {
    private TimingPlan active;
    private TimingPlan pending;
    private long epoch;
    private long switchAt;
    private long processed;
    private long catalogRevision = -1;
    /** 持久化快照不包含编译缓存，重载后根据方案重建索引。 */
    public record State(String active, String pending, long epoch, long switchAt, long processed) {}
    /** 手动保存传入启动保护后的起点，待切换状态从空开始。 */
    public ControllerTimeline(TimingPlan plan, long epoch) { active = plan; this.epoch = epoch; }
    /** 恢复两条时间轴及原边界，不能按当前时间重新安排切换。 */
    public ControllerTimeline(State state) {
        active = TimingPlan.decode(state.active());
        pending = state.pending().isEmpty() ? null : TimingPlan.decode(state.pending());
        epoch = state.epoch(); switchAt = state.switchAt(); processed = state.processed();
        if (pending != null && switchAt <= epoch) throw new IllegalArgumentException("Invalid pending boundary");
    }
    /** 导出可重放的运行快照。 */
    public State state() { return new State(active.encode(), pending == null ? "" : pending.encode(), epoch, switchAt, processed); }
    /** 返回编辑视图，尚未切换时呈现过滤后的新方案。 */
    public TimingPlan plan() { return pending == null ? active : pending; }
    /** 获取当前起点用于迁移和验证。 */
    public long epoch() { return epoch; }
    /** 在每条相关事件前推进边界，同刻删除因此归入下一周期。 */
    public void synchronize(GroupCatalog catalog, long now, boolean running) {
        if (catalogRevision != catalog.revision()) {
            List<GroupCatalog.Deletion> events = active.groups().stream().map(catalog::deletion).filter(Objects::nonNull)
                    .filter(d -> d.sequence() > processed)
                    .sorted(Comparator.comparingLong(GroupCatalog.Deletion::time).thenComparingLong(GroupCatalog.Deletion::sequence)).toList();
            for (var event : events) {
                advance(event.time());
                TimingPlan base = pending == null ? active : pending;
                if (base.groups().contains(event.id())) {
                    TimingPlan filtered = base.mapGroups(id -> id.equals(event.id()) ? null : id);
                    if (!running) { active = filtered; pending = null; }
                    else {
                        if (pending == null) {
                            long cycles = event.time() < epoch ? 1 : Math.floorDiv(event.time() - epoch, active.cycleTicks()) + 1;
                            switchAt = Math.addExact(epoch, Math.multiplyExact(cycles, active.cycleTicks()));
                        }
                        pending = filtered;
                    }
                }
                processed = Math.max(processed, event.sequence());
            }
            catalogRevision = catalog.revision();
        }
        advance(now);
    }
    /** 到期按原边界更换时间轴，无逐刻补跑，也不追加启动红灯。 */
    private void advance(long now) {
        if (pending != null && now >= switchAt) { active = pending; pending = null; epoch = switchAt; }
    }
    /** 有效性由调用方判断；倒计时衔接待切换方案，不显示已取消的未来变色点。 */
    public TimingPlan.Sample sample(long now, UUID id, boolean pedestrian, boolean running) {
        if (!running || now < epoch) return new TimingPlan.Sample(SignalPhase.RED, 0);
        TimingPlan.Sample current = active.sample(now - epoch, id, pedestrian);
        if (pending == null) return current;
        long until = switchAt - now;
        if (current.remainingTicks() > 0 && current.remainingTicks() < until) return current;
        TimingPlan.Sample next = pending.sample(0, id, pedestrian);
        if (next.phase() != current.phase()) return new TimingPlan.Sample(current.phase(), until);
        return new TimingPlan.Sample(current.phase(), next.remainingTicks() == 0 ? 0 : Math.addExact(until, next.remainingTicks()));
    }
}
