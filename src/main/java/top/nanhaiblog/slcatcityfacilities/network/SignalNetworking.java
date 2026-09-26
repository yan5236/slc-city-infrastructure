package top.nanhaiblog.slcatcityfacilities.network;

import top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import top.nanhaiblog.slcatcityfacilities.block.SignalBlock;
import top.nanhaiblog.slcatcityfacilities.block.MountedSignalBlock;
import top.nanhaiblog.slcatcityfacilities.block.PedestrianBlock;
import top.nanhaiblog.slcatcityfacilities.block.CountdownBlock;
import top.nanhaiblog.slcatcityfacilities.block.SignalPattern;
import top.nanhaiblog.slcatcityfacilities.block.SignalPhase;

/** 管理信号灯配置的服务端入口，保持客户端界面与方块逻辑隔离。 */
public final class SignalNetworking {
    /** 工具类不创建实例，所有状态均来自玩家和目标方块。 */
    private SignalNetworking() {}

    /** 校验交互权限、距离和区块；不为远程消息加载区块。 */
    private static boolean canEdit(ServerPlayer player, BlockPos pos) {
        return top.nanhaiblog.slcatcityfacilities.control.ControlAccess.hasWrench(player) && !player.isSpectator() && player.mayBuild()
                && top.nanhaiblog.slcatcityfacilities.control.InteractionRange.within(player, pos, 0)
                && LoadedChunks.contains(player.level(), pos)
                && player.level().mayInteract(player, pos)
                && player.level().getBlockState(pos).getBlock() instanceof MountedSignalBlock;
    }

    /** 右键时发送服务端当前状态，避免面板以客户端过期数据初始化。 */
    public static void open(ServerPlayer player, BlockPos pos) {
        ConfigNetworking.open(player, pos);
    }

    /** 从服务端实际方块判定设备类型，阻止客户端伪造跨设备配置。 */
    private static int kind(BlockState state) {
        if (state.getBlock() instanceof PedestrianBlock) return 1;
        if (state.getBlock() instanceof CountdownBlock) return 2;
        return 0;
    }

    /** 验证保存请求并保留朝向更新选项；原生方块更新负责联机同步和存档。 */
    public static boolean apply(ServerPlayer player, SignalSettingsPayload payload) {
        if (!payload.hasValidOptions() || !canEdit(player, payload.pos())) {
            return false;
        }
        BlockState state = player.level().getBlockState(payload.pos());
        if (payload.kind() != kind(state)) return false;
        var entity = player.level().getBlockEntity(payload.pos());
        if (!(entity instanceof top.nanhaiblog.slcatcityfacilities.control.SignalEntity signal)) return false;
        boolean wasFlashing = signal.yellowFlash();
        signal.configure(payload.group(), payload.flags(), payload.yellowFlash(), SignalPhase.values()[payload.phase()]);
        state = signal.getBlockState();
        BlockState updated = state.setValue(payload.kind() == 1 ? PedestrianBlock.PHASE : SignalBlock.PHASE,
                signal.controller() == null && !wasFlashing && !payload.yellowFlash() ? SignalPhase.values()[payload.phase()]
                        : state.getValue(payload.kind() == 1 ? PedestrianBlock.PHASE : SignalBlock.PHASE));
        if (payload.kind() == 0) updated = updated.setValue(SignalBlock.PATTERN, SignalPattern.values()[payload.pattern()]);
        if (payload.kind() == 2 && signal.controller() == null) updated = updated.setValue(CountdownBlock.NUMBER, payload.pattern());
        if (updated != state) {
            player.level().setBlock(payload.pos(), updated, Block.UPDATE_ALL);
        }
        signal.tickSignal();
        return true;
    }
}
