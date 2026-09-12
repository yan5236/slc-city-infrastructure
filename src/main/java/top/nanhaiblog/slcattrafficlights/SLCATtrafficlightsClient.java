//? if neoforge && >=1.21.11 {
package top.nanhaiblog.slcattrafficlights;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import top.nanhaiblog.slcattrafficlights.client.SignalScreen;
import top.nanhaiblog.slcattrafficlights.network.SignalSettingsPayload;

/** 仅在物理客户端加载，负责将服务端设置交给面板。 */
@Mod(value = SLCATtrafficlights.MODID, dist = Dist.CLIENT)
public final class SLCATtrafficlightsClient {
    /** 通过客户端专属事件注册消息处理，专用服务端不引用界面类。 */
    public SLCATtrafficlightsClient(IEventBus modEventBus) {
        modEventBus.addListener(SLCATtrafficlightsClient::registerPayloads);
        modEventBus.addListener(SLCATtrafficlightsClient::registerRenderers);
        modEventBus.addListener(SLCATtrafficlightsClient::registerModelLoaders);
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent event) ->
                top.nanhaiblog.slcattrafficlights.client.SignalDigitRenderType.register(event::registerPipeline));
    }

    /** 为六款信号灯注册烘焙加载器，仅影响客户端灯面照明。 */
    private static void registerModelLoaders(net.neoforged.neoforge.client.event.ModelEvent.RegisterLoaders event) {
        event.register(top.nanhaiblog.slcattrafficlights.compat.Ids.of(SLCATtrafficlights.MODID, "signal"),
                new top.nanhaiblog.slcattrafficlights.client.neoforge.SignalModelLoader());
    }

    /** 数显和连接线使用客户端实体渲染器，不增加灯色模型状态组合。 */
    private static void registerRenderers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(top.nanhaiblog.slcattrafficlights.registry.TrafficEntities.SIGNAL.get(),
                top.nanhaiblog.slcattrafficlights.client.SignalDisplayRenderer::new);
    }

    /** 收到合法设置后在默认主线程打开面板。 */
    private static void registerPayloads(RegisterClientPayloadHandlersEvent event) {
        event.register(top.nanhaiblog.slcattrafficlights.network.ConfigResponse.TYPE,
                (payload, context) -> top.nanhaiblog.slcattrafficlights.client.EditorSession.receive(payload));
    }
}

//?}
