package top.nanhaiblog.slcatcityfacilities.client;

import java.nio.ByteOrder;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.block.SignalBlock;
import top.nanhaiblog.slcatcityfacilities.block.SignalMount;
import top.nanhaiblog.slcatcityfacilities.block.SignalPhase;
import top.nanhaiblog.slcatcityfacilities.control.TimingPlan;
import top.nanhaiblog.slcatcityfacilities.network.ControllerSettingsPayload;
import top.nanhaiblog.slcatcityfacilities.network.SignalSettingsPayload;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks;

/** 在真实客户端中验证动态几何使用的顶点格式、贴合坐标与原生 GUI 控件。 */
public final class ControlClientTests {
    /** 测试工具无需实例。 */
    private ControlClientTests() {}
    /** 复用已加载客户端检查信号与道闸实际顶点缓冲，不启动额外游戏世界。 */
    public static void verify(Minecraft minecraft) {
        BarrierClientChecks.verify();
        RecognizerClientChecks.verify();
        ParkingClientChecks.verify();
        geometry();
        pedestrianGeometry();
        screens();
        FolderBrowserClientTests.verify();
    }
    /** 以真实顶点缓冲构建每种安装变换，缺失法线、亮度或线宽都会直接失败。 */
    private static void geometry() {
        var renderer = new SignalDisplayRenderer(null);
        for (boolean horizontal : new boolean[]{false, true}) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                for (SignalMount mount : SignalMount.values()) {
                    for (SignalPhase phase : new SignalPhase[]{SignalPhase.RED, SignalPhase.GREEN}) {
                        var state = renderer.createRenderState();
                        state.signalState = (horizontal ? TrafficBlocks.HORIZONTAL : TrafficBlocks.VERTICAL).get().defaultBlockState()
                                .setValue(FacilityBlock.FACING, facing).setValue(SignalBlock.MOUNT, mount);
                        state.digit = 9; state.phase = phase;
                        var collector = new GeometryCollector();
                        renderer.submit(state, new PoseStack(), collector, new CameraRenderState());
                        if (collector.count != 1) throw new AssertionError("One digit quad expected");
                        var expectedTexture = net.minecraft.resources.Identifier.fromNamespaceAndPath("slcatcityfacilities",
                                "textures/block/embedded_digit_" + phase.getSerializedName() + "_9.png");
                        if (collector.lastType != SignalDigitRenderType.forTexture(expectedTexture))
                            throw new AssertionError("Embedded digit must use transparent texture");
                        if (Minecraft.getInstance().getResourceManager().getResource(expectedTexture).isEmpty())
                            throw new AssertionError("Missing embedded digit texture: " + expectedTexture);
                        // 内嵌素材规定数显固定在中间灯面，红绿灯不得改变数显位置。
                        double localX = mount.lateralOffset();
                        double localZ = 5.55 / 16 - 0.5 + mount.blockOffset();
                        double expectedX = 0.5 - facing.getStepZ() * localX - facing.getStepX() * localZ;
                        double expectedZ = 0.5 + facing.getStepX() * localX - facing.getStepZ() * localZ;
                        close(collector.center[0], expectedX);
                        close(collector.center[1], 0.5);
                        close(collector.center[2], expectedZ);
                        collector.assertFrontUv(facing);
                        state.digit = 0; state.controller = new BlockPos(5, 2, 3);
                        var lines = new GeometryCollector();
                        renderer.submit(state, new PoseStack(), lines, new CameraRenderState());
                        if (lines.count != 1) throw new AssertionError("One connection line expected");
                        state.controller = null;
                        var empty = new GeometryCollector();
                        renderer.submit(state, new PoseStack(), empty, new CameraRenderState());
                        if (empty.count != 0) throw new AssertionError("Disabled display must submit nothing");
                    }
                }
            }
        }
    }
    /** 两款人行灯遍历四向和安装偏移，核对数字尺寸、窗口高度以及前表面深度。 */
    private static void pedestrianGeometry() {
        var renderer = new SignalDisplayRenderer(null);
        for (var block : java.util.List.of(TrafficBlocks.PEDESTRIAN_COUNTDOWN_TOP.get(), TrafficBlocks.PEDESTRIAN_COUNTDOWN_BOTTOM.get())) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                for (SignalMount mount : SignalMount.values()) {
                    var state = renderer.createRenderState();
                    state.signalState = block.defaultBlockState().setValue(FacilityBlock.FACING, facing).setValue(SignalBlock.MOUNT, mount);
                    state.pedestrianY = block.countdownY();
                    state.phase = SignalPhase.GREEN;
                    state.digit = 18;
                    var collector = new GeometryCollector();
                    renderer.submit(state, new PoseStack(), collector, new CameraRenderState());
                    if (collector.count != 2) throw new AssertionError("Two pedestrian digit quads expected");
                    double localZ = 5.51 / 16 - 0.5 + mount.blockOffset();
                    close(collector.center[0] / 2, 0.5 - facing.getStepX() * localZ + facing.getClockWise().getStepX() * mount.lateralOffset());
                    close(collector.center[1] / 2, block.countdownY() / 16);
                    close(collector.center[2] / 2, 0.5 - facing.getStepZ() * localZ + facing.getClockWise().getStepZ() * mount.lateralOffset());
                    collector.assertFrontUv(facing, 1.99 / 16, 3.4 / 16);
                    state.digit = 0;
                    var empty = new GeometryCollector();
                    renderer.submit(state, new PoseStack(), empty, new CameraRenderState());
                    if (empty.count != 0) throw new AssertionError("Inactive pedestrian countdown must stay dark");
                }
            }
        }
    }
    /** 直接使用游戏顶点格式收集提交几何，同时计算最终世界局部坐标中心。 */
    private static final class GeometryCollector extends SubmitNodeStorage {
        private RenderType lastType;
        private int count;
        private final double[] center = new double[3];
        private float[][] vertexData;
        /** 每次绘制使用独立缓冲，防止前一测试残留。 */
        private GeometryCollector() {}
        /** 执行真实渲染回调并完成顶点缓冲，检查每个位置分量均为有限值。 */
        @Override
        public void submitCustomGeometry(PoseStack poses, RenderType type, SubmitNodeCollector.CustomGeometryRenderer renderer) {
            lastType = type;
            count++;
            try (var allocator = new ByteBufferBuilder(4096)) {
                var buffer = new BufferBuilder(allocator, type.mode(), type.format());
                renderer.render(poses.last(), buffer);
                try (var mesh = buffer.buildOrThrow()) {
                    var bytes = mesh.vertexBuffer().order(ByteOrder.nativeOrder());
                    int size = type.format().getVertexSize();
                    int position = type.format().getOffset(VertexFormatElement.POSITION);
                    int vertices = mesh.drawState().vertexCount();
                    int uv = type.format().getOffset(VertexFormatElement.UV0);
                    int overlay = type.format().getOffset(VertexFormatElement.UV1);
                    int lightmap = type.format().getOffset(VertexFormatElement.UV2);
                    // 数字即使使用满亮度，普通实体方向光仍会压暗；直接检查实际提交管线的着色器分支。
                    if (uv >= 0) {
                        var flags = type.pipeline().getShaderDefines().flags();
                        if (!flags.contains("NO_CARDINAL_LIGHTING") || flags.contains("PER_FACE_LIGHTING")
                                || flags.contains("EMISSIVE"))
                            throw new AssertionError("Digit lighting differs from unshaded full-bright signal: " + flags);
                    }
                    vertexData = new float[vertices][5];
                    if (vertices < 2) throw new AssertionError("Missing vertices");
                    for (int i = 0; i < vertices; i++) {
                        for (int axis = 0; axis < 3; axis++) {
                            float value = bytes.getFloat(i * size + position + axis * 4);
                            if (!Float.isFinite(value)) throw new AssertionError("Non-finite vertex");
                            center[axis] += value / vertices;
                            vertexData[i][axis] = value;
                        }
                        // 实体材质的零叠加坐标会采到受伤红色，不能仅检查顶点字段是否齐全。
                        if (overlay >= 0) {
                            int u = Short.toUnsignedInt(bytes.getShort(i * size + overlay));
                            int v = Short.toUnsignedInt(bytes.getShort(i * size + overlay + 2));
                            if ((u | v << 16) != net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                                throw new AssertionError("Digit receives color overlay: " + u + "," + v);
                        }
                        if (uv >= 0) {
                            if (lightmap < 0 || bytes.getInt(i * size + lightmap) != net.minecraft.client.renderer.LightTexture.FULL_BRIGHT)
                                throw new AssertionError("Digit must retain full-bright lightmap");
                            vertexData[i][3] = bytes.getFloat(i * size + uv);
                            vertexData[i][4] = bytes.getFloat(i * size + uv + 4);
                        }
                    }
                }
            }
        }
        /** 从面对灯面的玩家视角校验左上角对应纹理左上角，抓住水平和垂直镜像。 */
        private void assertFrontUv(Direction facing) {
            assertFrontUv(facing, 2.4 / 16, 3.9 / 16);
        }
        /** 按各款源模型尺寸检查纹理方向，避免人行灯数字被拉伸或镜像。 */
        private void assertFrontUv(Direction facing, double width, double height) {
            double left = Double.POSITIVE_INFINITY, right = Double.NEGATIVE_INFINITY;
            double bottom = Double.POSITIVE_INFINITY, top = Double.NEGATIVE_INFINITY;
            for (float[] vertex : vertexData) {
                double screenX = vertex[0] * facing.getStepZ() - vertex[2] * facing.getStepX();
                left = Math.min(left, screenX); right = Math.max(right, screenX);
                bottom = Math.min(bottom, vertex[1]); top = Math.max(top, vertex[1]);
            }
            close(right - left, width);
            close(top - bottom, height);
            for (float[] vertex : vertexData) {
                double screenX = vertex[0] * facing.getStepZ() - vertex[2] * facing.getStepX();
                close(vertex[3], (screenX - left) / (right - left));
                close(vertex[4], (top - vertex[1]) / (top - bottom));
            }
        }
    }
    /** 验证小窗口边界和阶段操作按钮，避免只检查界面类能实例化。 */
    private static void screens() {
        FolderBrowserClientTests.verifyLocalization();
        var data = EditorSession.object("pos", 0L, "kind", "controller", "running", false, "yellowFlash", false, "revision", 0);
        var ids = new com.google.gson.JsonArray(); for (int i = 0; i < 4; i++) ids.add(TimingPlan.legacyId(i).toString());
        data.add("presetIds", ids);
        var screen = new ControllerScreen(new EditorSession(java.util.UUID.randomUUID(), data), TimingPlan.parse(TimingPlan.PRESET, 3, 2));
        screen.init(320, 240); bounds(screen);
        press(screen, UiText.toggle(UiText.text("yellow_flash"), false).getString());
        press(screen, UiText.text("add").getString());
        var input = screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).findFirst().orElseThrow();
        if (!input.getValue().equals("20")) throw new AssertionError("New stage duration");
        press(screen, UiText.text("move_before").getString());
        input = screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).findFirst().orElseThrow();
        if (!input.getValue().equals("20")) throw new AssertionError("Move must retain selected stage");
        if (screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .anyMatch(button -> button.getMessage().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents content
                        && content.getKey().contains("preset"))) throw new AssertionError("Preset entry must be removed");
        input.setValue("123"); screen.init(320, 240); bounds(screen);
        input = screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).findFirst().orElseThrow();
        if (!input.getValue().equals("123")) throw new AssertionError("Resize lost stage draft");
        for (int i = 0; i < 20; i++) press(screen, UiText.text("add").getString());
        if (screen.children().stream().noneMatch(top.nanhaiblog.slcatcityfacilities.client.ui.RowList.class::isInstance))
            throw new AssertionError("Long stage list must use scrolling widget");
        bounds(screen);
        try {
            var catalog = new GroupCatalogScreen(screen, null, false, null);
            var started = GroupCatalogScreen.class.getDeclaredField("started"); started.setAccessible(true); started.setBoolean(catalog, true);
            catalog.init(320, 240); bounds(catalog);
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
        for (int kind = 0; kind < 3; kind++) {
            var signal = new SignalScreen(new EditorSession(java.util.UUID.randomUUID(), EditorSession.object("pos", 0L, "kind", "signal",
                    "deviceKind", kind, "group", "", "revision", 0, "option", 0, "phase", 1, "flags", 7,
                    "yellowFlash", false, "linked", true, "connection", "0, 0, 0")));
            signal.init(320, 240); bounds(signal);
            // 通过真实按钮走完三态循环，重建界面后仍保留模式和独立提示开关。
            for (String mode : new String[]{"both", "green", "off"}) {
                press(signal, UiText.text("flash3_" + mode).getString());
                signal.init(320, 240); bounds(signal);
            }
            if (signal.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                    .noneMatch(b -> b.getMessage().getString().equals(UiText.toggle(UiText.text("flash9"), true).getString())))
                throw new AssertionError("Blink mode changed nine-second warning");
            long flashControls = signal.children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast)
                    .filter(widget -> widget.getMessage().getString().equals(UiText.toggle(UiText.text("yellow_flash"), false).getString())).count();
            if (flashControls != (kind == 0 ? 1 : 0)) throw new AssertionError("Flash control must be motor-only");
            if (kind == 0) {
                press(signal, UiText.toggle(UiText.text("yellow_flash"), false).getString()); signal.init(320, 240);
                if (signal.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                        .noneMatch(b -> b.getMessage().getString().equals(UiText.toggle(UiText.text("yellow_flash"), true).getString()))) throw new AssertionError("Resize lost flash draft");
            }
            long disabled = signal.children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast).filter(widget -> !widget.active).count();
            if (disabled < (kind == 2 ? 2 : 1)) throw new AssertionError("Controlled manual fields must be disabled");
        }
    }
    /** 点击真实原生按钮回调，不直接修改被测草稿字段。 */
    private static void press(net.minecraft.client.gui.screens.Screen screen, String text) {
        screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(button -> button.getMessage().getString().equals(text)).findFirst().orElseThrow().onPress(null);
    }
    /** 检查每个可见控件完整位于最小窗口内且互不重叠；滚出视口的表单行已隐藏且不可点击。 */
    private static void bounds(net.minecraft.client.gui.screens.Screen screen) {
        for (var child : screen.children()) if (child instanceof AbstractWidget widget && widget.visible) {
            if (widget.getX() < 0 || widget.getY() < 0 || widget.getX() + widget.getWidth() > 320
                    || widget.getY() + widget.getHeight() > 240) throw new AssertionError("Widget outside screen: " + widget.getMessage());
            for (var other : screen.children()) if (other instanceof AbstractWidget second && second.visible && widget != second) {
                if (widget.getX() < second.getX() + second.getWidth() && second.getX() < widget.getX() + widget.getWidth()
                        && widget.getY() < second.getY() + second.getHeight() && second.getY() < widget.getY() + widget.getHeight())
                    throw new AssertionError("Overlapping widgets");
            }
        }
    }
    /** 使用模型级容差比较顶点变换后的中心坐标。 */
    private static void close(double actual, double expected) {
        if (Math.abs(actual - expected) > 0.00001) throw new AssertionError("Digit center " + actual + " expected " + expected);
    }
}
