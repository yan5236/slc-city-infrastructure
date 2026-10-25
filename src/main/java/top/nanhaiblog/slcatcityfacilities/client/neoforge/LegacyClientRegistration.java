//? if neoforge && <1.21.11 {
/*package top.nanhaiblog.slcatcityfacilities.client.neoforge;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import top.nanhaiblog.slcatcityfacilities.client.SignalDigitRenderType;
import top.nanhaiblog.slcatcityfacilities.client.SignalDisplayRenderer;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficEntities;

// 旧版客户端事件只在物理客户端订阅，专用服务端不加载渲染类型。
@EventBusSubscriber(modid = "slcatcityfacilities", value = Dist.CLIENT)
public final class LegacyClientRegistration {
    // 事件均为静态回调，不创建客户端管理对象。
    private LegacyClientRegistration() {}
    // 旧世界事件立即提取并绘制道路几何，不为每个虚拟点创建实体。
    @SubscribeEvent public static void road(net.neoforged.neoforge.client.event.RenderLevelStageEvent event) {
        if(event.getStage()==net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_ENTITIES)
            top.nanhaiblog.slcatcityfacilities.client.RoadClient.renderLegacy(event.getPoseStack(),
                    net.minecraft.client.Minecraft.getInstance().renderBuffers().bufferSource(),event.getCamera().getPosition());
    }
    // 在资源重载时注册专用数字着色器，原生负责关闭旧实例。
    @SubscribeEvent public static void shaders(RegisterShadersEvent event) throws java.io.IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(), top.nanhaiblog.slcatcityfacilities.compat.Ids.of("slcatcityfacilities", "signal_digit"), DefaultVertexFormat.NEW_ENTITY), SignalDigitRenderType::shader);
    }
    // 注册共享信号与道闸渲染器，跨版本不复制显示算法。
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(top.nanhaiblog.slcatcityfacilities.registry.SignBlocks.ENTITY.get(), top.nanhaiblog.slcatcityfacilities.client.SignRenderer::new);
        event.registerBlockEntityRenderer(TrafficEntities.SIGNAL.get(), SignalDisplayRenderer::new);
        event.registerBlockEntityRenderer(TrafficEntities.BARRIER.get(), top.nanhaiblog.slcatcityfacilities.client.BarrierRenderer::new);
        event.registerBlockEntityRenderer(TrafficEntities.RECOGNIZER.get(), top.nanhaiblog.slcatcityfacilities.client.RecognizerRenderer::new);
    }
    // 在原生变换与纹理解析完成后包装本模组模型，保持原模型的覆盖与随机语义。
    @SubscribeEvent public static void models(ModelEvent.ModifyBakingResult event) {
        event.getModels().replaceAll((id, model) -> id.id().getNamespace().equals("slcatcityfacilities") ? new LegacySignalModel(model) : model);
    }
}
*///?}
