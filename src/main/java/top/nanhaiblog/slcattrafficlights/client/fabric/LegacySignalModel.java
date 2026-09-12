//? if fabric && <1.21.11 {
/*package top.nanhaiblog.slcattrafficlights.client.fabric;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import top.nanhaiblog.slcattrafficlights.client.LegacySignalFaceLighting;

// 旧 Fabric 原生模型包装：保留随机与剔除，灯面划分复用唯一算法。
public final class LegacySignalModel extends ForwardingBakedModel {
    private final ConcurrentHashMap<BakedQuad, List<BakedQuad>> faces = new ConcurrentHashMap<>();
    // 每个重载模型独立持有缓存，不跨资源包保留像素结果。
    private LegacySignalModel(BakedModel original) { wrapped = original; }
    // 在资源模型烘焙后安装包装，顶层引用继续使用相同原模型实例。
    public static void register() {
        ModelLoadingPlugin.register(context -> context.modifyModelAfterBake().register((model, info) ->
                model != null && info.resourceId() != null && info.resourceId().getNamespace().equals("slcattrafficlights")
                        && !(model instanceof LegacySignalModel) ? new LegacySignalModel(model) : model));
    }
    // 真实渲染走发射回调，以便彩色区域独立关闭环境遮蔽。
    @Override public boolean isVanillaAdapter() { return false; }
    // 旧原生模型查询路径同样返回裁剪面，缓存只扫描一次每个原四边形。
    @Override public List<BakedQuad> getQuads(BlockState state, Direction face, RandomSource random) {
        return wrapped.getQuads(state, face, random).stream()
                .flatMap(quad -> faces.computeIfAbsent(quad, LegacySignalFaceLighting::split).stream()).toList();
    }
    // 方块上下文由 Fabric 消费器提供，保留随机种子和各剔除方向的查询次序。
    @Override public void emitBlockQuads(BlockAndTintGetter level, BlockState state, BlockPos pos, Supplier<RandomSource> random, RenderContext context) { emit(context); }
    // 物品上下文仍使用同一材质规则，不改变变换或图标方向。
    @Override public void emitItemQuads(ItemStack stack, Supplier<RandomSource> random, RenderContext context) { emit(context); }
    // 只对已经识别的满亮且无方向阴影笔画关闭环境遮蔽，灰底继承原材质。
    private void emit(RenderContext context) {
        context.pushTransform(quad -> {
            if (quad.lightmap(0) == 0x00f000f0 && quad.material().disableDiffuse()) {
                var material = RendererAccess.INSTANCE.getRenderer().materialFinder().copyFrom(quad.material())
                        .emissive(0, true).disableDiffuse(0, true).disableAo(0, true).find();
                quad.material(material);
            }
            return true;
        });
        try { context.fallbackConsumer().accept(this); }
        finally { context.popTransform(); }
    }
}
*///?}
