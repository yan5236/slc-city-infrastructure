//? if >=1.21.11 {
package top.nanhaiblog.slcatcityfacilities.client;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.function.Function;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

/** 数字专用裁切渲染层：保留满亮度光照贴图，移除普通实体方向光，使数字与静态亮灯面一致。 */
public final class SignalDigitRenderType {
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET)
            .withLocation(top.nanhaiblog.slcatcityfacilities.compat.Ids.of("slcatcityfacilities", "pipeline/signal_digit"))
            .withShaderDefine("ALPHA_CUTOUT", 0.1F)
            .withShaderDefine("NO_CARDINAL_LIGHTING")
            .withSampler("Sampler1")
            .withCull(false)
            .build();
    private static final Function<Identifier, RenderType> TYPES = Util.memoize(SignalDigitRenderType::create);

    /** 只提供固定渲染配置，不创建实例。 */
    private SignalDigitRenderType() {}

    /** 在客户端启动事件中注册管线，使原生资源重载和着色器预编译能够识别它。 */
    public static void register(java.util.function.Consumer<RenderPipeline> registry) {
        registry.accept(PIPELINE);
    }

    /** 按数字纹理复用渲染层，避免每帧创建材质；仍使用原生深度测试和深度写入。 */
    public static RenderType forTexture(Identifier texture) {
        return TYPES.apply(texture);
    }

    /** 沿用数字原有裁切、叠加和轮廓设置，只将方向光改为无衰减照明。 */
    private static RenderType create(Identifier texture) {
        return RenderType.create("slcatcityfacilities_signal_digit", RenderSetup.builder(PIPELINE)
                .withTexture("Sampler0", texture).useLightmap().useOverlay().affectsCrumbling()
                .setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE).createRenderSetup());
    }
//?} else {
/*package top.nanhaiblog.slcatcityfacilities.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.Identifier;
import java.util.function.Function;

// 旧渲染后端：同样关闭方向光，保留裁切、光照贴图、叠加和深度写入。
public final class SignalDigitRenderType extends RenderStateShard {
    private static ShaderInstance shader;
    private static final Function<Identifier, RenderType> TYPES = net.minecraft.util.Util.memoize(SignalDigitRenderType::create);
    // 仅访问原生渲染状态常量，不创建运行时控制器。
    private SignalDigitRenderType() { super("slcatcityfacilities_signal_digit", () -> {}, () -> {}); }
    // 每次资源重载替换着色器实例，材质通过供应器读取新实例。
    public static void shader(ShaderInstance value) { shader = value; }
    // 按原纹理身份复用数字材质。
    public static RenderType forTexture(Identifier texture) { return TYPES.apply(texture); }
    // 与现代管线保持一致的无混合裁切层，透明像素丢弃，其余像素写深度。
    private static RenderType create(Identifier texture) {
        return RenderType.create("slcatcityfacilities_signal_digit", DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS, 1536, true, false, RenderType.CompositeState.builder()
                .setShaderState(new ShaderStateShard(() -> shader))
                .setTextureState(new TextureStateShard(texture, false, false))
                .setTransparencyState(NO_TRANSPARENCY).setCullState(NO_CULL)
                .setLightmapState(LIGHTMAP).setOverlayState(OVERLAY)
                .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_DEPTH_WRITE)
                .createCompositeState(true));
    }
}
*///?}
//? if >=1.21.11 {
}
//?}
