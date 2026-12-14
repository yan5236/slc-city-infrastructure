//? if fabric {
/*package top.nanhaiblog.slcatcityfacilities.platform.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
//? if >=1.21.11 {
import net.minecraft.client.renderer.RenderPipelines;
//?}
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import top.nanhaiblog.slcatcityfacilities.client.EditorSession;
import top.nanhaiblog.slcatcityfacilities.client.SignalDigitRenderType;
import top.nanhaiblog.slcatcityfacilities.client.SignalDisplayRenderer;
//? if >=1.21.11 {
import top.nanhaiblog.slcatcityfacilities.client.fabric.SignalModelLoader;
//?}
import top.nanhaiblog.slcatcityfacilities.network.ConfigResponse;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficEntities;

/^* Fabric 客户端装配，专用服务端不加载模型、面板或渲染管线。 ^/
public final class FabricClientEntrypoint implements ClientModInitializer {
    /^* 在客户端注册共享响应处理、停车卡提示、数字和道闸渲染及灯面烘焙。 ^/
    @Override
    public void onInitializeClient() {
        top.nanhaiblog.slcatcityfacilities.vehicle.VehicleEvents.bind();
        //? if >=26.1 {
        /^net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.END_EXTRACTION.register(context ->
                top.nanhaiblog.slcatcityfacilities.client.RoadClient.extract(context.levelState(),context.levelState().cameraRenderState.pos));
        net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.AFTER_SOLID_FEATURES.register(context ->
                top.nanhaiblog.slcatcityfacilities.client.RoadClient.render(context.levelState(),context.poseStack(),
                        context.bufferSource(),context.levelState().cameraRenderState.pos));
        ^///?} else if >=1.21.11 {
        net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.END_EXTRACTION.register(context ->
                top.nanhaiblog.slcatcityfacilities.client.RoadClient.extract(context.worldState(),context.worldState().cameraRenderState.pos));
        net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.AFTER_ENTITIES.register(context ->
                top.nanhaiblog.slcatcityfacilities.client.RoadClient.render(context.worldState(), context.matrices(),
                        net.minecraft.client.Minecraft.getInstance().renderBuffers().bufferSource(), context.worldState().cameraRenderState.pos));
        //?} else {
        /^net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(context ->
                top.nanhaiblog.slcatcityfacilities.client.RoadClient.renderLegacy(context.matrixStack(),
                        net.minecraft.client.Minecraft.getInstance().renderBuffers().bufferSource(), context.camera().getPosition()));
        ^///?}
        net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register(
                //? if >=1.21.1 {
                (stack, context, flag, lines) ->
                //?} else {
                /^(stack, flag, lines) ->^/
                //?}
                        top.nanhaiblog.slcatcityfacilities.item.ParkingCardItem.appendTooltip(stack, lines));
        //? if >=1.21.1 {
        ClientPlayNetworking.registerGlobalReceiver(ConfigResponse.TYPE, (response, context) -> EditorSession.receive(response));
        //?} else {
        /^ClientPlayNetworking.registerGlobalReceiver(ConfigResponse.TYPE.id(), (client, handler, buffer, sender) -> {
            var response = ConfigResponse.STREAM_CODEC.decode(buffer);
            client.execute(() -> EditorSession.receive(response));
        });
        ^///?}
        BlockEntityRenderers.register(TrafficEntities.SIGNAL.get(), SignalDisplayRenderer::new);
        BlockEntityRenderers.register(TrafficEntities.BARRIER.get(), top.nanhaiblog.slcatcityfacilities.client.BarrierRenderer::new);
        BlockEntityRenderers.register(top.nanhaiblog.slcatcityfacilities.registry.SignBlocks.ENTITY.get(), top.nanhaiblog.slcatcityfacilities.client.SignRenderer::new);
        BlockEntityRenderers.register(TrafficEntities.RECOGNIZER.get(), top.nanhaiblog.slcatcityfacilities.client.RecognizerRenderer::new);
        //? if >=1.21.11 {
        SignalDigitRenderType.register(RenderPipelines::register);
        SignalModelLoader.register();
        //?} else {
        /^net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback.EVENT.register(context ->
                context.register(top.nanhaiblog.slcatcityfacilities.compat.Ids.of("slcatcityfacilities", "signal_digit"),
                        com.mojang.blaze3d.vertex.DefaultVertexFormat.NEW_ENTITY, SignalDigitRenderType::shader));
        top.nanhaiblog.slcatcityfacilities.client.fabric.LegacySignalModel.register();
        ^///?}
        //? if >=1.21.11 && <26.1 {
        top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks.ALL.forEach(block ->
                net.fabricmc.fabric.api.client.rendering.v1.BlockRenderLayerMap.putBlock(block.get(),
                        net.minecraft.client.renderer.chunk.ChunkSectionLayer.CUTOUT));
        net.fabricmc.fabric.api.client.rendering.v1.BlockRenderLayerMap.putBlock(
                top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks.POLE_SIGNAL.get(),
                net.minecraft.client.renderer.chunk.ChunkSectionLayer.CUTOUT);
        //?} else if <1.21.11 {
        /^top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks.ALL.forEach(block ->
                net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(block.get(), net.minecraft.client.renderer.rendertype.RenderType.cutout()));
        net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(
                top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks.POLE_SIGNAL.get(), net.minecraft.client.renderer.rendertype.RenderType.cutout());
        ^///?}
    }
}

*///?}
