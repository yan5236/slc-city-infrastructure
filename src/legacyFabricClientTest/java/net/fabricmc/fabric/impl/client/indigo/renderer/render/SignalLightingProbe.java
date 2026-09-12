package net.fabricmc.fabric.impl.client.indigo.renderer.render;

import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.util.TriState;
import net.fabricmc.fabric.impl.client.indigo.renderer.mesh.EncodingFormat;
import net.fabricmc.fabric.impl.client.indigo.renderer.mesh.MutableQuadViewImpl;
import net.fabricmc.fabric.impl.renderer.VanillaModelEncoder;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** 仅测试：复用 Indigo 的真实变换栈、发射器和原生模型编码器，检查最终灯面材质。 */
public final class SignalLightingProbe extends AbstractRenderContext {
    private BlockState state;
    private int lit;
    private final MutableQuadViewImpl emitter = new MutableQuadViewImpl() {
        { data = new int[EncodingFormat.TOTAL_STRIDE]; clear(); }
        /** 官方编码器完成面转换后，执行生产包装器注册的真实变换。 */
        @Override public void emitDirectly() {
            if (!transform(this)) throw new AssertionError("Signal geometry was filtered");
            boolean expected = lightmap(0) == 0x00f000f0;
            if (material().emissive() != expected) throw new AssertionError("Incorrect emitted light flag");
            if (expected) {
                lit++;
                if (!material().disableDiffuse() || material().ambientOcclusion() != TriState.FALSE)
                    throw new AssertionError("Signal pattern receives diffuse shading or ambient occlusion");
            }
        }
    };
    /** 每个模型检查使用独立变换栈，不保留重载缓存。 */
    private SignalLightingProbe(BlockState state) { this.state = state; }
    /** 返回官方可写面，复用其原生模型数据解码。 */
    @Override public QuadEmitter getEmitter() { emitter.clear(); return emitter; }
    /** 提供与 Indigo 方块上下文相同的原生模型消费路径。 */
    @Override public BakedModelConsumer bakedModelConsumer() {
        return new BakedModelConsumer() {
            /** 使用本次实际方块状态读取模型。 */
            @Override public void accept(BakedModel model) { accept(model, state); }
            /** 官方编码器负责剔除、随机、顶点和材质转换。 */
            @Override public void accept(BakedModel model, BlockState current) {
                VanillaModelEncoder.emitBlockQuads(model, current, () -> RandomSource.create(0), SignalLightingProbe.this);
            }
        };
    }
    /** 调用实际注册模型的发射入口，并对比烘焙面和最终发射面的数量。 */
    public static void verify(BakedModel model, BlockState state) {
        var probe = new SignalLightingProbe(state);
        model.emitBlockQuads(null, state, BlockPos.ZERO, () -> RandomSource.create(0), probe);
        int expected = 0;
        var faces = new java.util.ArrayList<>(model.getQuads(state, null, RandomSource.create(0)));
        for (Direction direction : Direction.values()) faces.addAll(model.getQuads(state, direction, RandomSource.create(0)));
        for (var face : faces) if (face.getVertices()[6] == 0x00f000f0) expected++;
        if (probe.hasTransform() || probe.lit != expected) throw new AssertionError("Emitted signal geometry differs from baked model");
    }
}
