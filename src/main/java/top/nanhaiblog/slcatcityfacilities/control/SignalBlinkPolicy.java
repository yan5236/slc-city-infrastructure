package top.nanhaiblog.slcatcityfacilities.control;

import top.nanhaiblog.slcatcityfacilities.block.SignalPhase;

/** 普通倒计时闪烁规则；位 8 仅限制三秒闪烁的灯色，九秒提示保持独立。 */
public final class SignalBlinkPolicy {
    /** 纯规则工具不保存设备状态。 */
    private SignalBlinkPolicy() {}

    /** 根据剩余刻数决定本刻是否熄灭；无倒计时、黄灯与熄灭状态均不参与。 */
    public static boolean isOff(TimingPlan.Sample sample, int flags) {
        if (sample.phase() != SignalPhase.RED && sample.phase() != SignalPhase.GREEN) return false;
        int seconds = sample.seconds();
        boolean warning = (flags & 2) != 0 && seconds == 9;
        boolean ending = (flags & 4) != 0 && seconds >= 1 && seconds <= 3
                && ((flags & 8) == 0 || sample.phase() == SignalPhase.GREEN);
        return (warning || ending) && (sample.remainingTicks() - 1) % 20 >= 10;
    }
}
