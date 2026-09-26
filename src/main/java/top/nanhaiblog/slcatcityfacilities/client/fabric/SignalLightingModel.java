//? if fabric && >=1.21.11 {
/*package top.nanhaiblog.slcatcityfacilities.client.fabric;

import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/^* 将烘焙时已划分的满亮图案设为无环境遮蔽，背景与灯壳仍走原生照明。 ^/
final class SignalLightingModel extends WrapperBlockStateModel {
    /^* 包装原生模型，不复制几何或修改随机状态。 ^/
    SignalLightingModel(BlockStateModel original) { super(original); }
    /^* 只修改满亮且关闭方向光的图案面，变换栈在异常时同样恢复。 ^/
    @Override
    public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state,
            RandomSource random, Predicate<Direction> cullTest) {
        emitter.pushTransform(quad -> {
            if (quad.emissive() && !quad.diffuseShade()) quad.ambientOcclusion(TriState.FALSE);
            return true;
        });
        try { wrapped.emitQuads(emitter, level, pos, state, random, cullTest); }
        finally { emitter.popTransform(); }
    }
}

*///?}
