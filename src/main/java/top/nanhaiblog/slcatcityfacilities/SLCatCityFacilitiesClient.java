//? if neoforge && >=1.21.11 {
package top.nanhaiblog.slcatcityfacilities;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import top.nanhaiblog.slcatcityfacilities.client.SignalScreen;
import top.nanhaiblog.slcatcityfacilities.network.SignalSettingsPayload;

/** 仅在物理客户端加载，负责将服务端设置交给面板。 */
@Mod(value = SLCatCityFacilities.MODID, dist = Dist.CLIENT)
public final class SLCatCityFacilitiesClient {
    /** 通过客户端专属事件注册消息处理，专用服务端不引用界面类。 */
    public SLCatCityFacilitiesClient(IEventBus modEventBus) {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                //? if >=26.1 {
                /*(net.neoforged.neoforge.client.event.RenderLevelStageEvent.AfterOpaqueFeatures event) ->
                *///?} else {
                (net.neoforged.neoforge.client.event.RenderLevelStageEvent.AfterEntities event) ->
                //?}
                        top.nanhaiblog.slcatcityfacilities.client.RoadClient.render(event.getLevelRenderState(), event.getPoseStack(),
                                Minecraft.getInstance().renderBuffers().bufferSource(), event.getLevelRenderState().cameraRenderState.pos));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent event) ->
                        top.nanhaiblog.slcatcityfacilities.client.RoadClient.extract(event.getRenderState(),event.getRenderState().cameraRenderState.pos));
        modEventBus.addListener(SLCatCityFacilitiesClient::registerPayloads);
        modEventBus.addListener(SLCatCityFacilitiesClient::registerRenderers);
        modEventBus.addListener(SLCatCityFacilitiesClient::registerModelLoaders);
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent event) ->
                top.nanhaiblog.slcatcityfacilities.client.SignalDigitRenderType.register(event::registerPipeline));
    }

    /** 为六款信号灯注册烘焙加载器，仅影响客户端灯面照明。 */
    private static void registerModelLoaders(net.neoforged.neoforge.client.event.ModelEvent.RegisterLoaders event) {
        event.register(top.nanhaiblog.slcatcityfacilities.compat.Ids.of(SLCatCityFacilities.MODID, "signal"),
                new top.nanhaiblog.slcatcityfacilities.client.neoforge.SignalModelLoader());
    }

    /** 为数字、连线、道闸杆件和识别器注册共享实体渲染器。 */
    private static void registerRenderers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(top.nanhaiblog.slcatcityfacilities.registry.SignBlocks.ENTITY.get(), top.nanhaiblog.slcatcityfacilities.client.SignRenderer::new);
        event.registerBlockEntityRenderer(top.nanhaiblog.slcatcityfacilities.registry.TrafficEntities.SIGNAL.get(),
                top.nanhaiblog.slcatcityfacilities.client.SignalDisplayRenderer::new);
        event.registerBlockEntityRenderer(top.nanhaiblog.slcatcityfacilities.registry.TrafficEntities.BARRIER.get(),
                top.nanhaiblog.slcatcityfacilities.client.BarrierRenderer::new);
        event.registerBlockEntityRenderer(top.nanhaiblog.slcatcityfacilities.registry.TrafficEntities.RECOGNIZER.get(),
                top.nanhaiblog.slcatcityfacilities.client.RecognizerRenderer::new);
    }

    /** 收到合法设置后在默认主线程打开面板。 */
    private static void registerPayloads(RegisterClientPayloadHandlersEvent event) {
        event.register(top.nanhaiblog.slcatcityfacilities.network.ConfigResponse.TYPE,
                (payload, context) -> top.nanhaiblog.slcatcityfacilities.client.EditorSession.receive(payload));
    }
}

//?}
