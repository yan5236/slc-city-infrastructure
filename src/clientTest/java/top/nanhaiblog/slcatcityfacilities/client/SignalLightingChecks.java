package top.nanhaiblog.slcatcityfacilities.client;

import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.model.BakedQuad;

/** 从真实烘焙面逐像素检查发光范围，防止整张灯盘再次被提亮。 */
public final class SignalLightingChecks {
    /** 测试工具不创建实例。 */
    private SignalLightingChecks() {}

    /** 检查面覆盖的每个像素：彩色图案应满亮，灰色背景和透明区域必须保持环境照明。 */
    public static void verifyPixels(BakedQuad quad) {
        var sprite = quad.sprite();
        int width = sprite.contents().width(), height = sprite.contents().height();
        float minU = 1, minV = 1, maxU = 0, maxV = 0;
        for (int i = 0; i < 4; i++) {
            float u = (UVPair.unpackU(quad.packedUV(i)) - sprite.getU0()) / (sprite.getU1() - sprite.getU0());
            float v = (UVPair.unpackV(quad.packedUV(i)) - sprite.getV0()) / (sprite.getV1() - sprite.getV0());
            minU = Math.min(minU, u); maxU = Math.max(maxU, u);
            minV = Math.min(minV, v); maxV = Math.max(maxV, v);
        }
        for (int y = Math.max(0, (int) (minV * height)); y < Math.min(height, Math.ceil(maxV * height)); y++)
            for (int x = Math.max(0, (int) (minU * width)); x < Math.min(width, Math.ceil(maxU * width)); x++) {
            if ((x + 0.5F) / width < minU || (x + 0.5F) / width > maxU
                    || (y + 0.5F) / height < minV || (y + 0.5F) / height > maxV) continue;
            int pixel = sprite.getPixelRGBA(0, x, y);
            int red = pixel >> 16 & 255, green = pixel >> 8 & 255, blue = pixel & 255;
            // 逐像素包含彩色抗锯齿边缘；灰色／蓝灰色背景保持环境照明。
            boolean lit = (pixel >>> 24) != 0 && (red > blue || green > blue);
            if (quad.lightEmission() != (lit ? 15 : 0)) {
                throw new AssertionError("Wrong pixel emission: " + sprite.contents().name()
                        + " at " + x + "," + y + " expected=" + (lit ? 15 : 0)
                        + " actual=" + quad.lightEmission());
            }
        }
    }
}
