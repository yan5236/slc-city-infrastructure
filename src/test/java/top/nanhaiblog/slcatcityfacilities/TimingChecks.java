package top.nanhaiblog.slcatcityfacilities;

import java.util.*;
import top.nanhaiblog.slcatcityfacilities.control.*;
import top.nanhaiblog.slcatcityfacilities.group.GroupCatalog;
import top.nanhaiblog.slcatcityfacilities.block.SignalPhase;

/** 配时与删除重放的独立边界回归。 */
public final class TimingChecks {
    /** 检查旧配时、空阶段、长列表和卸载恢复的一致结果。 */
    public static void main(String[] args) {
        CatalogChecks.main(args);
        ParkingChecks.main(args);
        blinkModes();
        var buffer = new top.nanhaiblog.slcatcityfacilities.network.PlanTransfer();
        byte[] block = "边界传输".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        buffer.append(0, block, 1024);
        check(buffer.finish(block.length, top.nanhaiblog.slcatcityfacilities.network.PlanTransfer.digest(block)).equals("边界传输"), "Transfer digest");
        try { buffer.append(0, block, 1024); throw new AssertionError("Duplicate sequence accepted"); } catch (IllegalArgumentException expected) { }
        try { buffer.append(1, block, 0); throw new AssertionError("Budget ignored"); } catch (IllegalArgumentException expected) { }
        var legacy = TimingPlan.parse("3:25;1:10;4:15", 3, 2);
        check(legacy.cycleTicks() == 1300 && legacy.sample(0, 0, false).seconds() == 40, "Legacy timing");
        check(legacy.sample(500, 1, true).phase() == SignalPhase.RED, "Pedestrian transition");
        GroupCatalog c = new GroupCatalog(); UUID a = c.legacyId(0), b = c.legacyId(1);
        var p = new TimingPlan(List.of(stage(1, a), stage(1, b), stage(1)), 1, 1);
        check(p.cycleTicks() == 180, "Empty set participates in transition");
        var empty = new TimingPlan(List.of(stage(1), stage(2)), 1, 1);
        check(empty.cycleTicks() == 60 && empty.sample(0, a, false).remainingTicks() == 0, "Adjacent empty stages");
        var timeline = new ControllerTimeline(p, 0);
        c.deleteGroup(a, c.group(a).revision(), true, 10);
        timeline.synchronize(c, 10, true);
        check(timeline.sample(60, b, false, true).phase() == SignalPhase.GREEN, "Other group retains phase");
        var restored = new ControllerTimeline(timeline.state());
        var unloaded = new ControllerTimeline(p, 0);
        for (long t : new long[]{10, 59, 60, 179, 180, 181, 500}) {
            timeline.synchronize(c, t, true); restored.synchronize(c, t, true); unloaded.synchronize(c, t, true);
            check(timeline.sample(t, b, false, true).equals(restored.sample(t, b, false, true)), "Saved pending replay");
            check(timeline.sample(t, b, false, true).equals(unloaded.sample(t, b, false, true)), "Unloaded deletion replay");
        }
        var events = new GroupCatalog(); UUID ea = events.legacyId(0), eb = events.legacyId(1);
        var transitions = new TimingPlan(List.of(stage(1, ea), stage(1), stage(1, eb)), 1, 1);
        var live = new ControllerTimeline(transitions, 0);
        events.deleteGroup(ea, events.group(ea).revision(), true, 10); live.synchronize(events, 179, true);
        check(live.sample(179, eb, false, true).remainingTicks() == 81, "Pending countdown joins new boundary");
        events.deleteGroup(eb, events.group(eb).revision(), true, 180); live.synchronize(events, 180, true);
        check(live.state().switchAt() == 320, "Same-tick deletion follows completed boundary");
        var late = new ControllerTimeline(transitions, 0); late.synchronize(events, 1000, true); live.synchronize(events, 1000, true);
        check(late.sample(1000, eb, false, true).equals(live.sample(1000, eb, false, true)), "Consecutive deletion unload replay");
        var stopped = new ControllerTimeline(transitions, 0); stopped.synchronize(events, 1000, false);
        check(stopped.plan().groups().isEmpty() && stopped.state().pending().isEmpty(), "Stopped deletion clears immediately");
        var longRows = new ArrayList<TimingPlan.Stage>();
        for (int i = 0; i < 200; i++) longRows.add(stage(600, i % 2 == 0 ? a : b));
        var large = new TimingPlan(longRows, 10, 10);
        check(TimingPlan.decode(large.encode()).stages().size() == 200, "Long plan roundtrip");
        System.out.println("Timing checks passed");
    }
    /** 逐刻覆盖三秒范围、九秒提示及灯色边界，确保仅绿灯限制不影响其他开关。 */
    private static void blinkModes() {
        for (SignalPhase phase : new SignalPhase[]{SignalPhase.OFF, SignalPhase.RED, SignalPhase.YELLOW, SignalPhase.GREEN}) {
            for (int ticks = 0; ticks <= 200; ticks++) {
                var sample = new TimingPlan.Sample(phase, ticks);
                boolean colored = phase == SignalPhase.RED || phase == SignalPhase.GREEN;
                boolean darkHalf = ticks > 0 && (ticks - 1) % 20 >= 10;
                boolean ending = ticks >= 1 && ticks <= 60;
                boolean warning = ticks >= 161 && ticks <= 180;
                check(!SignalBlinkPolicy.isOff(sample, 0), "Disabled blink");
                check(SignalBlinkPolicy.isOff(sample, 4) == (colored && ending && darkHalf), "Legacy red/green blink");
                check(SignalBlinkPolicy.isOff(sample, 12) == (phase == SignalPhase.GREEN && ending && darkHalf), "Green-only blink");
                check(SignalBlinkPolicy.isOff(sample, 15) == (colored && darkHalf
                        && (warning || (phase == SignalPhase.GREEN && ending))), "Independent nine-second warning");
            }
        }
    }
    /** 构造稳定身份阶段，空可变参数代表全红。 */
    private static TimingPlan.Stage stage(int seconds, UUID... groups) { return new TimingPlan.Stage(UUID.randomUUID(), seconds, Set.of(groups)); }
    /** 失败时报告具体业务边界。 */
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
