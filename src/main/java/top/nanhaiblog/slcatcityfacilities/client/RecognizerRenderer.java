package top.nanhaiblog.slcatcityfacilities.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity;



import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.compat.Ids;
//? if >=1.21.11 {
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
//?}

/** 原生实体渲染三款识别器；几何与文本共用旋转，文字每帧按当前客户端语言排版。 */
//? if >=1.21.11 {
public final class RecognizerRenderer implements BlockEntityRenderer<RecognizerEntity, RecognizerRenderer.State> {
//?} else {
/*public final class RecognizerRenderer implements BlockEntityRenderer<RecognizerEntity> {
*///?}
    private static final Mesh[] MESHES = {new Mesh("license_plate_recognizer"), new Mesh("license_plate_recognizer_post"), new Mesh("license_plate_recognizer_gold")};
    private static final Mesh[] CARD_MESHES = {new Mesh("parking_card_reader"), new Mesh("parking_card_reader_silver"), new Mesh("parking_card_reader_orange")};
    private final net.minecraft.client.gui.Font font;
    /** 快照只包含本帧外观，不在延迟提交期间读取世界。 */
    //? if >=1.21.11 {
    public static final class State extends BlockEntityRenderState {
    //?} else {
    /*public static final class State {
    *///?}
        int model, status, light;
        boolean cardReader;
        net.minecraft.core.BlockPos origin, gate, server;
        String[] lines=new String[4];
        int[] colors=new int[4];
        float rotation;
    }
    /** 取得原生字体；不安装 ticker，不扫描附近道闸。 */
    public RecognizerRenderer(BlockEntityRendererProvider.Context context) { font = net.minecraft.client.Minecraft.getInstance().font; }
    /** 为每台可见设备创建独立快照。 */
    //? if >=1.21.11
    @Override
    public State createRenderState() { return new State(); }
    /** 复制外观和显示文本；主副手持连接仪时保存已同步端点，连线不随模型旋转。 */
    private void extract(RecognizerEntity device, State state) {
        state.model = device.modelIndex(); state.status = device.status();
        state.cardReader = device.cardReader();
        state.origin=device.getBlockPos();
        var player=net.minecraft.client.Minecraft.getInstance().player;
        boolean links=player!=null && (player.getMainHandItem().getItem() instanceof top.nanhaiblog.slcatcityfacilities.item.SignalLinkerItem
                || player.getOffhandItem().getItem() instanceof top.nanhaiblog.slcatcityfacilities.item.SignalLinkerItem);
        state.gate=links?device.parking.gate:null; state.server=links?device.parking.server:null;
        var values=device.parking.values();
        for(int i=0;i<4;i++){state.lines[i]=device.parking.text.line(state.status,i,values);state.colors[i]=device.parking.text.color(state.status,i);}
        state.rotation = 180 - device.getBlockState().getValue(FacilityBlock.FACING).toYRot() - device.angleDegrees();
    }
    /** 新管线保留环境光和原生基础快照。 */
    //? if >=1.21.11 {
    @Override public void extractRenderState(RecognizerEntity device, State state, float partialTick, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(device, state, partialTick, camera, overlay);
        extract(device, state); state.light = state.lightCoords;
    }
    /** 同一变换下提交机身和字体，避免屏幕文字留在旧角度或旧型号上。 */
    @Override public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        draw(state, poses, (stack, type, emit) -> collector.submitCustomGeometry(stack, type, (pose, consumer) -> emit.accept(pose, consumer)));
        text(state, poses, (line, color) -> collector.submitText(poses, -font.width(line)/2F, 0, line.getVisualOrderText(), false,
                net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0xF000F0, color, 0, 0));
    }
    //?} else {
    /*// 旧管线直接使用同一份顶点和字体布局。
    @Override public void render(RecognizerEntity device, float partialTick, PoseStack poses, net.minecraft.client.renderer.MultiBufferSource buffers, int light, int overlay) {
        State state = createRenderState(); extract(device, state); state.light = light;
        draw(state, poses, (stack, type, emit) -> emit.accept(stack.last(), buffers.getBuffer(type)));
        text(state, poses, (line, color) -> font.drawInBatch(line, -font.width(line)/2F, 0, color, false, poses.last().pose(), buffers,
                net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, 0xF000F0));
    }
    *///?}
    /** 先提交固定世界端点连线，再旋转机身与灯面；灯面按运行状态满亮染色。 */
    private static void draw(State state, PoseStack poses, SignalGeometrySink sink) {
        for(var endpoint:new net.minecraft.core.BlockPos[]{state.gate,state.server}) if(endpoint!=null)
            SignalDisplayRenderer.submitLink(poses,sink,.5F,.9F,.5F,
                    endpoint.getX()-state.origin.getX()+.5F,endpoint.getY()-state.origin.getY()+.9F,endpoint.getZ()-state.origin.getZ()+.5F);
        Mesh mesh = (state.cardReader ? CARD_MESHES : MESHES)[state.model];
        poses.pushPose(); poses.translate(.5, 0, .5); poses.mulPose(Axis.YP.rotationDegrees(state.rotation));
        //? if >=26.1 {
        /*var type = RenderTypes.entityCutout(mesh.texture);
        *///?} else if >=1.21.11 {
        var type = RenderTypes.entityCutoutNoCull(mesh.texture);
        //?} else {
        /*var type = net.minecraft.client.renderer.RenderType.entityCutoutNoCull(mesh.texture);
        *///?}
        sink.submitCustomGeometry(poses, type, (pose, consumer) -> {
            float[] v = mesh.vertices;
            for (int i = 0; i < v.length; i += 8) vertex(pose, consumer, v[i], v[i+1], v[i+2], v[i+3], v[i+4], v[i+5], v[i+6], v[i+7], state.light, 0xFFFFFFFF);
        });
        if (mesh.lampVertices.length > 0) sink.submitCustomGeometry(poses, SignalDigitRenderType.forTexture(mesh.texture), (pose, consumer) -> {
            float[] v = mesh.lampVertices;
            for (int i = 0; i < v.length; i += 8) vertex(pose, consumer, v[i], v[i+1], v[i+2], v[i+3], v[i+4], v[i+5], v[i+6], v[i+7], 0xF000F0, statusColor(state.status));
        });
        poses.popPose();
    }
    /** 顶部指示灯只有允许通行为绿，其余状态均为红；不限制正文逐行自定义颜色。 */
    private static int statusColor(int status) {
        return status == 1 ? 0xFF55FF88 : 0xFFFF5555;
    }
    /** 按本地语言绘制满亮、深度测试文字；已有贴图头部的型号跳过 P，保留原图标与灯的位置。 */
    private void text(State state, PoseStack poses, java.util.function.BiConsumer<net.minecraft.network.chat.Component, Integer> submit) {
        if (state.cardReader) return;
        Mesh mesh = MESHES[state.model];
        poses.pushPose(); poses.translate(.5, 0, .5); poses.mulPose(Axis.YP.rotationDegrees(state.rotation));
        float height = mesh.screen[2] - mesh.screen[1];
        float header=Math.max(.02F,mesh.headerFraction);
        for (int i=0;i<4;i++) {
            var line=net.minecraft.network.chat.Component.literal(state.lines[i]);
            float scale=Math.min(mesh.screen[0]*.88F/Math.max(1,font.width(line)),height*(1-header)/58);
            poses.pushPose();poses.translate(0,mesh.screen[2]-height*(header+.08+i*(.84-header)/4),mesh.screen[3]-.001);
            poses.mulPose(Axis.YP.rotationDegrees(180));poses.scale(scale,-scale,scale);
            submit.accept(line,state.colors[i]);poses.popPose();
        }
        poses.popPose();
    }
    /** 按调用方传入的 ARGB 和亮度写顶点，兼容各版本格式；不改变 UV 与法线。 */
    private static void vertex(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, float u, float v,
            float nx, float ny, float nz, int light, int color) {
        //? if >=1.21.1 {
        consumer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        //?} else {
        /*consumer.vertex(pose.pose(), x, y, z).color(color).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(pose.normal(), nx, ny, nz).endVertex();
        *///?}
    }
    /** 两格设施的上半部可能在底座离屏后可见，交由距离控制提交。 */
    @Override
    //? if >=1.21.11 {
    public boolean shouldRenderOffScreen() { return true; }
    //?} else {
    /*public boolean shouldRenderOffScreen(RecognizerEntity device) { return true; }
    *///?}
    /** 与连接仪的一百二十八格连接上限一致，不额外加载远端设备。 */
    @Override public int getViewDistance() { return 128; }
    /** NeoForge 视锥边界覆盖两格整体，避免摄像头突然消失。 */
    //? if neoforge
    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(RecognizerEntity device) {
        return new net.minecraft.world.phys.AABB(device.getBlockPos()).expandTowards(0, 1, 0);
    }
    /** 每款模型仅加载一次不可变顶点，纹理由原生资源管理器处理。 */
    private static final class Mesh {
        final Identifier texture;
        final float[] vertices, screen, lampVertices;
        final float headerFraction;
        /** 按型号资源名加载机身、灯面与屏幕布局；缺失资源明确失败，加载仅执行一次。 */
        Mesh(String name) {
            texture = Ids.of("slcatcityfacilities", "textures/block/" + name + ".png");
            var stream = RecognizerRenderer.class.getResourceAsStream("/assets/slcatcityfacilities/recognizers/" + name + ".json");
            if (stream == null) throw new IllegalStateException("Missing recognizer geometry: " + name);
            try (var reader = new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8)) {
                var json = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
                headerFraction = json.get("header_fraction").getAsFloat();
                lampVertices = new float[json.getAsJsonArray("lamp_vertices").size()];
                for (int i = 0; i < lampVertices.length; i++) lampVertices[i] = json.getAsJsonArray("lamp_vertices").get(i).getAsFloat();
                vertices = new float[json.getAsJsonArray("vertices").size()];
                for (int i = 0; i < vertices.length; i++) vertices[i] = json.getAsJsonArray("vertices").get(i).getAsFloat();
                screen = new float[4];
                for (int i = 0; i < screen.length; i++) screen[i] = json.getAsJsonArray("screen").get(i).getAsFloat();
            } catch (java.io.IOException error) { throw new IllegalStateException("Unable to read recognizer geometry", error); }
        }
    }
}
