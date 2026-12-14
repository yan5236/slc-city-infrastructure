package top.nanhaiblog.slcatcityfacilities.vehicle;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
//? if fabric {
/*import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
//? if <1.21.11 {
/^import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
^///?}
*///?} else {
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.event.entity.*;
//?}

/** 将平台的跟踪和绘制回调接到相同的世界阶段，不在加载器侧决定车型和行为。 */
//? if neoforge {
@EventBusSubscriber(modid=Vehicles.ID,value=Dist.CLIENT)
//?}
public final class VehicleEvents {
    /** 提取本帧相机插值系数，网格和双灯投影必须使用相同时间。 */
    static float partial(){
        var mc=Minecraft.getInstance();
        //? if >=26.1 {
        /*return mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        *///?} else if >=1.20.4 {
        return mc.gameRenderer.getMainCamera().getPartialTickTime();
        //?} else {
        /*return mc.getFrameTime();
        *///?}
    }

    //? if fabric && <1.21.11 {
    /*// 旧渲染事件中相机旋转由矩阵栈提供，1.21.1 起转到渲染系统。
    private static Matrix4f legacyView(com.mojang.blaze3d.vertex.PoseStack stack){
        //? if >=1.21.1 {
        return RenderSystem.getModelViewMatrix();
        //?} else {
        /^return stack.last().pose();
        ^///?}
    }
    *///?}

    //? if fabric {
    /*// Fabric 专属客户端初始化，追踪列表、九个快捷键与网络回调只注册一次。
    public static void bind(){
        VehicleClientPackets.register();
        //? if >=1.21.11 {
        net.minecraft.client.renderer.entity.EntityRenderers.register(Vehicles.CAR.get(),CarRender::new);
        //?} else {
        /^EntityRendererRegistry.register(Vehicles.CAR.get(),CarRender::new);
        ^///?}
        ClientEntityEvents.ENTITY_LOAD.register((entity,level)->CarClient.join(entity));
        ClientEntityEvents.ENTITY_UNLOAD.register((entity,level)->CarClient.leave(entity));
        //? if >=26.1 {
        /^Dashboard.register(net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper::registerKeyMapping);
        net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.AFTER_OPAQUE_TERRAIN.register(ctx->RoadLights.begin());
        net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.AFTER_SOLID_FEATURES.register(ctx->
            CarRender.render(new Matrix4f(ctx.levelState().cameraRenderState.viewRotationMatrix),ctx.levelState().entityRenderStates));
        ^///?} else {
        Dashboard.register(net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper::registerKeyBinding);
        //? if >=1.21.11 {
        net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.BEFORE_ENTITIES.register(ctx->RoadLights.begin());
        net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.AFTER_ENTITIES.register(ctx->
            CarRender.render(RenderSystem.getModelViewMatrix(),ctx.worldState().entityRenderStates));
        //?} else {
        /^net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.BEFORE_ENTITIES.register(ctx->RoadLights.begin());
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(ctx->
            CarRender.render(legacyView(ctx.matrixStack())));
        ^///?}
        //?}
    }
    *///?} else {
    /** 实体进入客户端追踪范围后才能参与引擎声、影子和漂移计算。 */
    @SubscribeEvent public static void join(EntityJoinLevelEvent e){
        if(e.getLevel().isClientSide())CarClient.join(e.getEntity());
    }
    /** 忽略集成服务端的移除事件，避免从游戏线程外修改客户端集合。 */
    @SubscribeEvent public static void leave(EntityLeaveLevelEvent e){
        if(e.getLevel().isClientSide())CarClient.leave(e.getEntity());
    }
    /** 注册实体渲染器用于原版视锥筛选与地面阴影。 */
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event){
        event.registerEntityRenderer(Vehicles.CAR.get(),CarRender::new);
    }
    /** 与 Fabric 共享全部快捷键和分类。 */
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent event){Dashboard.register(event::register);}
    //? if >=1.21.11 {
    /** 新版载荷按客户端事件注册，避免服务端加载图形类。 */
    @SubscribeEvent public static void messages(net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent event){
        VehicleClientPackets.register(event);
    }
    /** 不透明方块绘制完成后收集本帧光源和遮挡模型。 */
    @SubscribeEvent public static void begin(RenderLevelStageEvent.AfterOpaqueBlocks event){RoadLights.begin();}
    /** 实体提交后绘制网格、光晕、车机和路面投影，最后绘制放车预览。 */
    //? if >=26.1 {
    /*@SubscribeEvent public static void render(RenderLevelStageEvent.AfterOpaqueFeatures event){
    *///?} else {
    @SubscribeEvent public static void render(RenderLevelStageEvent.AfterEntities event){
    //?}
        CarRender.render(new Matrix4f(event.getModelViewMatrix()),event.getLevelRenderState().entityRenderStates);
    }
    //?} else {
    /*// 旧版采用单一事件，按相同的两个世界阶段进行采集与合成。
    @SubscribeEvent public static void stage(RenderLevelStageEvent event){
        if(event.getStage()==RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS)RoadLights.begin();
        if(event.getStage()==RenderLevelStageEvent.Stage.AFTER_ENTITIES)CarRender.render(event.getModelViewMatrix());
    }
    *///?}
    //?}
}
