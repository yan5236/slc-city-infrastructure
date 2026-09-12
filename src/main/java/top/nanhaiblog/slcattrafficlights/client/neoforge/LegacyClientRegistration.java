//? if neoforge && <1.21.11 {
/*package top.nanhaiblog.slcattrafficlights.client.neoforge;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import top.nanhaiblog.slcattrafficlights.client.SignalDigitRenderType;
import top.nanhaiblog.slcattrafficlights.client.SignalDisplayRenderer;
import top.nanhaiblog.slcattrafficlights.registry.TrafficEntities;

// 旧版客户端事件只在物理客户端订阅，专用服务端不加载渲染类型。
@EventBusSubscriber(modid = "slcattrafficlights", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class LegacyClientRegistration {
    // 事件均为静态回调，不创建客户端管理对象。
    private LegacyClientRegistration() {}
    // 在资源重载时注册专用数字着色器，原生负责关闭旧实例。
    @SubscribeEvent public static void shaders(RegisterShadersEvent event) throws java.io.IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(), top.nanhaiblog.slcattrafficlights.compat.Ids.of("slcattrafficlights", "signal_digit"), DefaultVertexFormat.NEW_ENTITY), SignalDigitRenderType::shader);
    }
    // 共用信号实体渲染器，数字与连接线算法不复制。
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(TrafficEntities.SIGNAL.get(), SignalDisplayRenderer::new);
    }
    // 在原生变换与纹理解析完成后包装本模组模型，保持原模型的覆盖与随机语义。
    @SubscribeEvent public static void models(ModelEvent.ModifyBakingResult event) {
        event.getModels().replaceAll((id, model) -> id.id().getNamespace().equals("slcattrafficlights") ? new LegacySignalModel(model) : model);
    }
}
*///?}
