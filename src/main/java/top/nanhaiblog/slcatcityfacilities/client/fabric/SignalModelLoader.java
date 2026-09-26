//? if fabric && >=1.21.11 {
/*package top.nanhaiblog.slcatcityfacilities.client.fabric;

import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.resources.model.UnbakedGeometry;
import net.minecraft.client.resources.model.QuadCollection;
import net.minecraft.core.Direction;

/^* Fabric 模型加载边界：保留原生解析和当前资源包贴图，在烘焙时精确划分灯面。 ^/
public final class SignalModelLoader {
    /^* 每次重载由模型系统创建几何，无跨重载贴图缓存。 ^/
    private SignalModelLoader() {}
    /^* 包装本模组有几何的模型，继承纹理在烘焙时解析，覆盖资源包同样生效。 ^/
    public static void register() {
        ModelLoadingPlugin.register(context -> {
            context.modifyBlockModelAfterBake().register((model, baked) ->
                    baked.state().getBlock() instanceof top.nanhaiblog.slcatcityfacilities.block.MountedSignalBlock
                            ? new SignalLightingModel(model) : model);
            context.modifyModelOnLoad().register((model, load) -> {
            if (!load.id().getNamespace().equals("slcatcityfacilities") || !(model instanceof BlockModel block)
                    || block.geometry() == null) return model;
            UnbakedGeometry geometry = (slots, baker, state, debug) -> {
                var source = block.geometry().bake(slots, baker, state, debug);
                var result = new QuadCollection.Builder();
                for (var quad : source.getQuads(null)) SignalFaceLighting.illuminate(quad).forEach(result::addUnculledFace);
                for (Direction face : Direction.values()) {
                    for (var quad : source.getQuads(face)) SignalFaceLighting.illuminate(quad).forEach(part -> result.addCulledFace(face, part));
                }
                return result.build();
            };
            return new BlockModel(geometry, block.guiLight(), block.ambientOcclusion(), block.transforms(), block.textureSlots(), block.parent());
            });
        });
    }
}

*///?}
