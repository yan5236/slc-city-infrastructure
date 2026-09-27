package top.nanhaiblog.slcatcityfacilities.control;

import top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import top.nanhaiblog.slcatcityfacilities.block.ControllerBlock;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficItems;

/** 集中处理柜体坐标及玩家编辑权限，不加载未加载的区块。 */
public final class ControlAccess {
    /** 纯工具类不保存玩家或世界。 */
    private ControlAccess() {}
    /** 将控制柜或识别器的上半部命中归一到保存数据的下半部。 */
    public static BlockPos base(Level level, BlockPos pos) {
        if(level.getBlockEntity(pos) instanceof top.nanhaiblog.slcatcityfacilities.barrier.BarrierEntity part && part.anchor==-1) {
            var gate=top.nanhaiblog.slcatcityfacilities.barrier.BarrierPartBlock.owner(level,pos);if(gate!=null)return gate.getBlockPos();
        }
        var state = level.getBlockState(pos);
        return (state.getBlock() instanceof ControllerBlock || state.getBlock() instanceof top.nanhaiblog.slcatcityfacilities.parking.ParkingServerBlock || state.getBlock() instanceof top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerBlock) && state.getValue(ControllerBlock.HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
    }
    /** 检查建造、领地交互、区块和距离；连接操作允许已选端点离开手臂距离。 */
    public static boolean allowed(ServerPlayer player, BlockPos pos, boolean near) {
        return !player.isSpectator() && player.mayBuild() && LoadedChunks.contains(player.level(), pos)
                && player.level().mayInteract(player, pos) && (!near || top.nanhaiblog.slcatcityfacilities.control.InteractionRange.within(player, pos, 1));
    }
    /** 配置扳手只作为面板入口钥匙，不消耗耐久或改变方块。 */
    public static boolean hasWrench(ServerPlayer player) {
        return player.getMainHandItem().is(TrafficItems.CONFIGURATION_WRENCH.get())
                || player.getOffhandItem().is(TrafficItems.CONFIGURATION_WRENCH.get());
    }
}
