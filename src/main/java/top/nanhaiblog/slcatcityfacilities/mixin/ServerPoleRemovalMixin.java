//? if fabric {
/*package top.nanhaiblog.slcatcityfacilities.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import top.nanhaiblog.slcatcityfacilities.block.PoleSignalBlock;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks;

/^* 将 Fabric 玩家拆灯的移除步骤替换为恢复杆体，其余权限、工具与掉落仍执行原生流程。 ^/
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPoleRemovalMixin {
    /^* 只处理内部安装态，保留原生已捕获的灯实体和旧状态供后续掉落使用。 ^/
    @WrapOperation(method = "destroyBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean restorePole(ServerLevel level, BlockPos pos, boolean moving, Operation<Boolean> original) {
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof PoleSignalBlock) {
            return level.setBlock(pos, TrafficBlocks.DOUBLE_SIGNAL_POLE.get().defaultBlockState()
                    .setValue(FacilityBlock.FACING, state.getValue(FacilityBlock.FACING)), 3);
        }
        return original.call(level, pos, moving);
    }
}

*///?}
