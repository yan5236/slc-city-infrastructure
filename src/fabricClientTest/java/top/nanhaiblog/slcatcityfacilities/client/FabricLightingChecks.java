package top.nanhaiblog.slcatcityfacilities.client;

import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.EmptyBlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/** 检查 Fabric 实际发射的面材质，补充原生烘焙面没有环境遮蔽字段的适配差异。 */
public final class FabricLightingChecks {
    /** 只检查当前模型，不保存跨重载数据。 */
    private FabricLightingChecks() {}
    /** 真实模型进入官方发射器后，核对发光面数量和无方向光、无环境遮蔽设置。 */
    public static void verify(BlockStateModel model, BlockState state) {
        var mesh = Renderer.get().mutableMesh();
        model.emitQuads(mesh.emitter(), EmptyBlockAndTintGetter.INSTANCE, BlockPos.ZERO, state,
                RandomSource.create(0), face -> false);
        int expected = 0;
        for (var part : model.collectParts(RandomSource.create(0))) {
            expected += (int) part.getQuads(null).stream().filter(q -> q.lightEmission() == 15).count();
            for (var face : net.minecraft.core.Direction.values())
                expected += (int) part.getQuads(face).stream().filter(q -> q.lightEmission() == 15).count();
        }
        int[] actual = {0};
        mesh.forEach(quad -> {
            if (quad.emissive()) {
                actual[0]++;
                if (quad.diffuseShade() || quad.ambientOcclusion() != TriState.FALSE)
                    throw new AssertionError("Emitted signal pattern must disable shading and AO: " + state);
            }
        });
        if (actual[0] != expected) throw new AssertionError("Emitted light face count differs from baked model: " + state);
    }
}
