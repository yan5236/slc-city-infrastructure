package top.nanhaiblog.slcatcityfacilities.network;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import top.nanhaiblog.slcatcityfacilities.control.ControlAccess;
import top.nanhaiblog.slcatcityfacilities.control.ControllerEntity;
import top.nanhaiblog.slcatcityfacilities.control.TimingPlan;

/** 控制柜面板的服务端入口，只接收权限范围内的合法阶段表。 */
public final class ControllerNetworking {
    /** 注册工具类无需实例。 */
    private ControllerNetworking() {}
    /** 持扳手并可接触柜体时发送当前配置。 */
    public static void open(ServerPlayer player, BlockPos pos) {
        ConfigNetworking.open(player, pos);
    }
    /** 原子校验后保存；不合法配置不能部分写入或重启周期。 */
    public static boolean apply(ServerPlayer player, ControllerSettingsPayload payload) {
        if (!ControlAccess.allowed(player, payload.pos(), true) || !ControlAccess.hasWrench(player)
                || !(player.level().getBlockEntity(payload.pos()) instanceof ControllerEntity cabinet)) return false;
        try { cabinet.configure(TimingPlan.parse(payload.plan(), payload.yellow(), payload.clearance()), payload.running(), payload.yellowFlash()); return true; }
        catch (IllegalArgumentException invalid) { return false; }
    }
}
