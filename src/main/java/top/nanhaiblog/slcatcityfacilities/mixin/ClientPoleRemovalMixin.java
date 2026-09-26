//? if fabric {
/*package top.nanhaiblog.slcatcityfacilities.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import top.nanhaiblog.slcatcityfacilities.block.PoleSignalBlock;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks;

/^* 客户端拆灯预测与服务器恢复杆体一致，避免预测阶段整根杆闪烁消失。 ^/
@Mixin(MultiPlayerGameMode.class)
public abstract class ClientPoleRemovalMixin {
    /^* 仅替换内部灯的预测目标状态，挖掘完成和声音仍由游戏处理。 ^/
    @WrapOperation(method = "destroyBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean restorePole(Level level, BlockPos pos, BlockState replacement, int flags, Operation<Boolean> original) {
        var current = level.getBlockState(pos);
        if (current.getBlock() instanceof PoleSignalBlock) replacement = TrafficBlocks.DOUBLE_SIGNAL_POLE.get().defaultBlockState()
                .setValue(FacilityBlock.FACING, current.getValue(FacilityBlock.FACING));
        return original.call(level, pos, replacement, flags);
    }
}

*///?}
