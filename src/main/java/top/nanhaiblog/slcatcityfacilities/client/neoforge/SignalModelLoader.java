//? if neoforge && >=1.21.11 {
package top.nanhaiblog.slcatcityfacilities.client.neoforge;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.TextureSlots;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.QuadCollection;
import net.minecraft.client.resources.model.UnbakedGeometry;
import net.minecraft.core.Direction;
import net.minecraft.util.context.ContextMap;
import net.neoforged.neoforge.client.model.ExtendedUnbakedGeometry;
import net.neoforged.neoforge.client.model.UnbakedModelLoader;

/** 仅在资源烘焙时将已点亮的信号贴图设为自发光，保持原模型、安装变换和熄灭面的照明。 */
public final class SignalModelLoader implements UnbakedModelLoader<BlockModel> {
    /** 创建无缓存加载器，资源重载时由模型系统重新烘焙全部灯态。 */
    public SignalModelLoader() {}

    /** 使用原生解析器读取几何与属性，仅包装灯具基础模型的烘焙步骤；不递归调用自定义加载器。 */
    @Override
    public BlockModel read(JsonObject json, JsonDeserializationContext context) throws JsonParseException {
        BlockModel model = context.deserialize(json, BlockModel.class);
        if (model.geometry() == null) throw new JsonParseException("Signal model requires elements");
        return new BlockModel(new Geometry(model.geometry()), model.guiLight(), model.ambientOcclusion(),
                model.transforms(), model.textureSlots(), model.parent(), model.rootTransform(),
                //? if <26.1 {
                model.renderTypeGroup(),
                //?}
                model.partVisibility());
    }

    /** 包装原生几何，保留通过子模型继承的最终纹理、根变换和剔除方向。 */
    private record Geometry(UnbakedGeometry original) implements ExtendedUnbakedGeometry {
        /** 原生烘焙完成后划分亮灯图案与背景，保留几何范围和法线，不增加逐帧处理。 */
        @Override
        public QuadCollection bake(TextureSlots slots, ModelBaker baker, ModelState state,
                ModelDebugName debugName, ContextMap properties) {
            QuadCollection source = original.bake(slots, baker, state, debugName, properties);
            QuadCollection.Builder result = new QuadCollection.Builder();
            for (BakedQuad quad : source.getQuads(null)) illuminate(quad).forEach(result::addUnculledFace);
            for (Direction face : Direction.values()) {
                for (BakedQuad quad : source.getQuads(face)) illuminate(quad).forEach(part -> result.addCulledFace(face, part));
            }
            return result.build();
        }
    }

    /** 精确识别彩色灯面和数字，仅图案像素关闭方向阴影与环境遮蔽，背景接受原照明。 */
    private static java.util.List<BakedQuad> illuminate(BakedQuad quad) {
        var texture = quad.sprite().contents().name();
        String path = texture.getPath();
        if (!texture.getNamespace().equals("slcatcityfacilities")
                || !(path.matches("block/(circle|left|right|straight|uturn)_(red|yellow|green)")
                || path.matches("block/digit_(red|yellow|green)_[0-9]")
                || path.equals("block/stop_red") || path.equals("block/walk_green"))) return java.util.List.of(quad);
        return SignalFaceLighting.split(quad);
    }
}

//?}
