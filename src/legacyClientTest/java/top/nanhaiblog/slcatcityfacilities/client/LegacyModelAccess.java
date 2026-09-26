package top.nanhaiblog.slcatcityfacilities.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** 只转换旧版真实烘焙模型的读取接口，几何与像素预期仍由原测试给出。 */
public record LegacyModelAccess(Minecraft minecraft) {
    /** 返回原生模型管理器本次资源加载产生的模型。 */
    public Model getBlockModel(BlockState state) {
        return new Model(minecraft.getBlockRenderer().getBlockModel(state), state);
    }
    /** 旧版本每个状态只有一个模型集合，剔除面仍分别读取。 */
    public record Model(net.minecraft.client.resources.model.BakedModel model, BlockState state) {
        /** 将原生单模型表示为原断言接受的部件序列。 */
        public List<Model> collectParts(RandomSource random) { return List.of(this); }
        /** 原样查询实际烘焙面，不重新计算几何或光照。 */
        public List<Quad> getQuads(Direction face) {
            return model.getQuads(state, face, RandomSource.create(0)).stream().map(Quad::new).toList();
        }
    }
    /** 解码游戏最终顶点数组，使新版断言能检查旧版数据。 */
    public record Quad(BakedQuad nativeQuad) {
        /** 读取实际图集精灵。 */
        public TextureAtlasSprite sprite() { return nativeQuad.getSprite(); }
        /** 读取方向光标志。 */
        public boolean shade() { return nativeQuad.isShade(); }
        /** 检查四个顶点的最终光照均一致，避免只检查第一个顶点。 */
        public int lightEmission() {
            int[] data = nativeQuad.getVertices(); int stride = data.length / 4;
            int first = data[6];
            for (int i = 1; i < 4; i++) if (data[i * stride + 6] != first)
                throw new AssertionError("Inconsistent quad lightmap");
            return first == 0x00f000f0 ? 15 : 0;
        }
        /** 从实际顶点数组解码三维位置。 */
        public org.joml.Vector3f position(int vertex) {
            int[] data = nativeQuad.getVertices(); int offset = vertex * data.length / 4;
            return new org.joml.Vector3f(Float.intBitsToFloat(data[offset]), Float.intBitsToFloat(data[offset+1]), Float.intBitsToFloat(data[offset+2]));
        }
        /** 读取实际图集横坐标。 */
        public float u(int vertex) { return Float.intBitsToFloat(nativeQuad.getVertices()[vertex * nativeQuad.getVertices().length / 4 + 4]); }
        /** 读取实际图集纵坐标。 */
        public float v(int vertex) { return Float.intBitsToFloat(nativeQuad.getVertices()[vertex * nativeQuad.getVertices().length / 4 + 5]); }
    }
}
