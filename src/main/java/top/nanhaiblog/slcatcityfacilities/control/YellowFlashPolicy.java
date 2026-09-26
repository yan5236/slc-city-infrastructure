package top.nanhaiblog.slcatcityfacilities.control;

import top.nanhaiblog.slcatcityfacilities.block.SignalPhase;

/** 纯黄闪输出规则，不保存设备或访问世界；空结果表示继续使用原有输出。 */
public final class YellowFlashPolicy {
    /** 固定规则无需实例。 */
    private YellowFlashPolicy() {}

    /** 根据设备类型和两个独立开关判定覆盖；游戏时间每二十刻循环，前十刻亮灯。 */
    public static SignalPhase resolve(boolean motor, boolean local, boolean cabinet, long gameTime) {
        if (cabinet && !motor) return SignalPhase.OFF;
        if (motor && (local || cabinet)) return Math.floorMod(gameTime, 20) < 10 ? SignalPhase.YELLOW : SignalPhase.OFF;
        return null;
    }
}
