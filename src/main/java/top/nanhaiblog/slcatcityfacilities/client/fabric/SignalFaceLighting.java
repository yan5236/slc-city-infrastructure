//? if fabric && >=1.21.11 {
/*package top.nanhaiblog.slcatcityfacilities.client.fabric;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.model.BakedQuad;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/^* 在资源烘焙阶段沿图案像素边界拆分灯面，使灰底与彩色图案独立接受照明。 ^/
final class SignalFaceLighting {
    /^* 无运行时状态，所有区域均从当前资源包的实际贴图计算。 ^/
    private SignalFaceLighting() {}

    /^* 转换原生四边形格式，像素分区与位置计算统一交给共享算法。 ^/
    static List<BakedQuad> split(BakedQuad quad) {
        var sprite = quad.sprite();
        Vector3fc[] original = {quad.position0(), quad.position1(), quad.position2(), quad.position3()};
        float[] u = new float[4], v = new float[4];
        for (int i = 0; i < 4; i++) { u[i] = UVPair.unpackU(quad.packedUV(i)); v[i] = UVPair.unpackV(quad.packedUV(i)); }
        return top.nanhaiblog.slcatcityfacilities.client.SignalFaceGeometry.split(original, u, v,
                sprite.contents().width(), sprite.contents().height(), (x, y) -> sprite.contents().originalImage.getPixel(x, y),
                value -> sprite.getU((float) value), value -> sprite.getV((float) value))
                .stream().map(face -> crop(quad, face)).toList();
    }
    /^* 保留原生法线、颜色、剔除和材质属性，仅调整图案照明与裁剪坐标。 ^/
    private static BakedQuad crop(BakedQuad quad, top.nanhaiblog.slcatcityfacilities.client.SignalFaceGeometry.Face face) {
        var positions = face.positions();
        boolean lit = face.lit();
        long[] uv = new long[4];
        for (int i = 0; i < 4; i++) uv[i] = UVPair.pack(face.u()[i], face.v()[i]);
        //? if >=26.1 {
        /^var original = quad.materialInfo();
        var material = new BakedQuad.MaterialInfo(original.sprite(), original.layer(), original.itemRenderType(),
                original.tintIndex(), lit ? false : original.shade(), lit ? 15 : original.lightEmission());
        return new BakedQuad(positions[0], positions[1], positions[2], positions[3],
                uv[0], uv[1], uv[2], uv[3], quad.direction(), material);
        ^///?} else {
        return new BakedQuad(positions[0], positions[1], positions[2], positions[3],
                uv[0], uv[1], uv[2], uv[3], quad.tintIndex(), quad.direction(), quad.sprite(),
                lit ? false : quad.shade(), lit ? 15 : quad.lightEmission());
        //?}
    }

    /^* 精确识别彩色灯面和数字，仅图案像素关闭方向阴影与环境遮蔽，背景接受原照明。 ^/
    static java.util.List<BakedQuad> illuminate(BakedQuad quad) {
        var texture = quad.sprite().contents().name();
        String path = texture.getPath();
        if (!texture.getNamespace().equals("slcatcityfacilities")
                || !(path.matches("block/(circle|left|right|straight|uturn)_(red|yellow|green)")
                || path.matches("block/digit_(red|yellow|green)_[0-9]")
                || path.equals("block/stop_red") || path.equals("block/walk_green"))) return java.util.List.of(quad);
        return split(quad);
    }
}
*///?}
