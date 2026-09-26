//? if neoforge && <1.21.11 {
/*package top.nanhaiblog.slcatcityfacilities.client.neoforge;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import top.nanhaiblog.slcatcityfacilities.client.LegacySignalFaceLighting;

// 包装每次重载生成的原模型，保留随机选择、材质层和模型数据传递。
public final class LegacySignalModel extends BakedModelWrapper<BakedModel> {
    private final ConcurrentHashMap<BakedQuad, List<BakedQuad>> faces = new ConcurrentHashMap<>();
    // 缓存只随当前烘焙模型存活，资源包重载后自然丢弃。
    public LegacySignalModel(BakedModel original) { super(original); }
    // 原生三参数入口同样保持随机状态与剔除面，按四边形身份复用分区结果。
    @Override public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
        return illuminate(super.getQuads(state, side, random));
    }
    // NeoForge 方块渲染使用扩展入口，透传模型数据和当前渲染层。
    @Override public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType type) {
        return illuminate(super.getQuads(state, side, random, data, type));
    }
    // 每个源四边形只扫描一次实际贴图，后续绘制不再逐像素处理。
    private List<BakedQuad> illuminate(List<BakedQuad> original) {
        return original.stream().flatMap(quad -> faces.computeIfAbsent(quad, LegacySignalFaceLighting::split).stream()).toList();
    }
}
*///?}
