//? if <1.21.11 {
/*package top.nanhaiblog.slcatcityfacilities.client;

import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import org.joml.Vector3f;
import org.joml.Vector3fc;

// 旧版整数顶点与共享像素分区的边界，不改变原顶点颜色、法线与剔除方向。
public final class LegacySignalFaceLighting {
    // 每次烘焙结果包装器独立缓存，本类没有贴图缓存。
    private LegacySignalFaceLighting() {}
    // 只匹配原有彩色灯面和数字，灰色灯壳与其他模组不参与提亮。
    public static List<BakedQuad> split(BakedQuad quad) {
        var sprite = quad.getSprite();
        var texture = sprite.contents().name();
        String path = texture.getPath();
        if (!texture.getNamespace().equals("slcatcityfacilities")
                || !(path.matches("block/(circle|left|right|straight|uturn)_(red|yellow|green)")
                || path.matches("block/digit_(red|yellow|green)_[0-9]")
                || path.equals("block/stop_red") || path.equals("block/walk_green"))) return List.of(quad);
        int[] data = quad.getVertices();
        int stride = data.length / 4;
        Vector3fc[] positions = new Vector3fc[4];
        float[] u = new float[4], v = new float[4];
        for (int i = 0; i < 4; i++) {
            int offset = i * stride;
            positions[i] = new Vector3f(Float.intBitsToFloat(data[offset]), Float.intBitsToFloat(data[offset + 1]), Float.intBitsToFloat(data[offset + 2]));
            u[i] = Float.intBitsToFloat(data[offset + 4]); v[i] = Float.intBitsToFloat(data[offset + 5]);
        }
        return SignalFaceGeometry.split(positions, u, v, sprite.contents().width(), sprite.contents().height(),
                (x, y) -> pixel(quad, x, y), value -> sprite.getU0() + (sprite.getU1() - sprite.getU0()) * value,
                value -> sprite.getV0() + (sprite.getV1() - sprite.getV0()) * value)
                .stream().map(face -> crop(quad, face)).toList();
    }
    // 旧 NativeImage 使用 ABGR，转成算法要求的 ARGB 后再判断彩色笔画。
    private static int pixel(BakedQuad quad, int x, int y) {
        //? if neoforge {
        int value = quad.getSprite().getPixelRGBA(0, x, y);
        //?} else {
        /^int value = quad.getSprite().contents().originalImage.getPixelRGBA(x, y);
        ^///?}
        return (value & 0xff00ff00) | ((value & 255) << 16) | ((value >>> 16) & 255);
    }
    // 克隆原顶点数组，只改坐标、UV 与亮区光照；保留其他格式字段。
    private static BakedQuad crop(BakedQuad original, SignalFaceGeometry.Face face) {
        int[] data = original.getVertices().clone();
        int stride = data.length / 4;
        for (int i = 0; i < 4; i++) {
            int offset = i * stride; var point = face.positions()[i];
            data[offset] = Float.floatToRawIntBits(point.x()); data[offset + 1] = Float.floatToRawIntBits(point.y()); data[offset + 2] = Float.floatToRawIntBits(point.z());
            data[offset + 4] = Float.floatToRawIntBits(face.u()[i]); data[offset + 5] = Float.floatToRawIntBits(face.v()[i]);
            if (face.lit()) data[offset + 6] = 0x00f000f0;
        }
        return new BakedQuad(data, original.getTintIndex(), original.getDirection(), original.getSprite(), face.lit() ? false : original.isShade()
                //? if neoforge
                , face.lit() ? false : original.hasAmbientOcclusion()
        );
    }
}
*///?}
