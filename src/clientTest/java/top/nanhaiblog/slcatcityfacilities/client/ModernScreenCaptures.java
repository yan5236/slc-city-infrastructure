package top.nanhaiblog.slcatcityfacilities.client;

import java.util.*;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import top.nanhaiblog.slcatcityfacilities.SLCatCityFacilities;
import top.nanhaiblog.slcatcityfacilities.control.TimingPlan;

/** 测试客户端用实际渲染管线截图三种页面；数据为固定夹具，不作为联机操作证据。 */
@EventBusSubscriber(modid = SLCatCityFacilities.MODID, value = Dist.CLIENT)
public final class ModernScreenCaptures {
    private static final List<net.minecraft.client.gui.screens.Screen> screens = new ArrayList<>();
    private static int index, frames, resizeAttempts;
    private static boolean saving;
    private static volatile boolean saved;
    private static int signReviewCount;
    /** 测试事件入口无需实例。 */
    private ModernScreenCaptures() {}
    /** 构建可审阅的中文页面夹具，目录只填测试行，不伪造服务端连接。 */
    public static void start() throws Exception {
        if("1".equals(System.getenv("SLCAT_SIGN_UI_REVIEW"))){
            var pages=SignClientChecks.screens();signReviewCount=pages.size();screens.addAll(pages);screens.addAll(SignClientChecks.screens());
            Minecraft.getInstance().options.guiScale().set(4);signReviewWindow(320);return;
        }
        var data = EditorSession.object("pos", 0L, "kind", "controller", "running", true, "yellowFlash", false, "revision", 0);
        var ids = new com.google.gson.JsonArray(); for (int i = 0; i < 4; i++) ids.add(TimingPlan.legacyId(i).toString()); data.add("presetIds", ids);
        var controller = new ControllerScreen(new EditorSession(UUID.randomUUID(), data), TimingPlan.parse(TimingPlan.PRESET, 3, 2));
        screens.add(controller);
        var signalData = EditorSession.object("pos", 0L, "kind", "signal", "deviceKind", 0, "group", TimingPlan.legacyId(0),
                "revision", 0, "option", 0, "phase", 1, "flags", 7, "yellowFlash", false, "linked", true, "connection", "128, 64, -32");
        signalData.add("groupName", EditorSession.object("name", "南北直行", "categoryId", UUID.randomUUID(), "categoryName", "人民路"));
        screens.add(new SignalScreen(new EditorSession(UUID.randomUUID(), signalData)));
        var catalog = new GroupCatalogScreen(controller, new HashSet<>(), false, ignored -> {});
        var started = GroupCatalogScreen.class.getDeclaredField("started"); started.setAccessible(true); started.setBoolean(catalog, true);
        var groupsField = GroupCatalogScreen.class.getDeclaredField("groups"); groupsField.setAccessible(true);
        var rows = ((CatalogPage) groupsField.get(catalog)).rows;
        var foldersField = GroupCatalogScreen.class.getDeclaredField("folders"); foldersField.setAccessible(true);
        var folders = ((CatalogPage) foldersField.get(catalog)).rows;
        for (String folderName : List.of("未分类", "人民路", "建设路", "测试路口")) folders.add(EditorSession.object("id",
                folderName.equals("未分类") ? new UUID(0, 0) : UUID.randomUUID(), "name", folderName, "revision", 0));
        for (String name : List.of("A", "B", "C", "D", "E")) rows.add(EditorSession.object("id", UUID.randomUUID(),
                "name", name, "displayName", "未分类 / " + name, "revision", 0, "categoryId", new UUID(0, 0)));
        for (int i = 1; i <= 12; i++) rows.add(EditorSession.object("id", UUID.randomUUID(), "name", "测试灯组 " + i,
                "displayName", "未分类 / 测试灯组 " + i, "revision", 0, "categoryId", new UUID(0, 0)));
        screens.add(catalog);
        var models = EditorSession.object("pos",0L,"kind","model","model",0,"revision",0);
        var modelNames = new com.google.gson.JsonArray();
        for (String name : List.of("integrated","post","gold")) modelNames.add("model.slcatcityfacilities.recognizer." + name);
        models.add("models",modelNames);
        var previews = new com.google.gson.JsonArray();
        for (String suffix : List.of("","_post","_gold")) previews.add("slcatcityfacilities:textures/gui/models/license_plate_recognizer" + suffix + ".png");
        models.add("previews",previews);
        screens.add(new ModelVariantScreen(new EditorSession(UUID.randomUUID(), models)));
        screens.addAll(ParkingClientChecks.screens());
        screens.addAll(SignClientChecks.screens());
        var minecraft = Minecraft.getInstance();
        minecraft.options.guiScale().set(4);
        org.lwjgl.glfw.GLFW.glfwSetWindowSize(minecraft.getWindow().handle(), 1920, 1017);
    }
    /** 无世界的测试客户端每刻重新展示同一草稿，避免生产页距离检查关闭夹具。 */
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (screens.isEmpty()) return;
        var minecraft = Minecraft.getInstance();
        if (minecraft.getWindow().getGuiScale() != 4) {
            if (++resizeAttempts > 100) throw new AssertionError("GUI scale 4 was not applied");
            minecraft.options.guiScale().set(4); minecraft.resizeDisplay(); frames = 0; return;
        }
        if (saved) { saved = false; saving = false; frames = 0; index++; }
        if (index >= screens.size()) { screens.clear(); minecraft.stop(); return; }
        if(signReviewCount>0){int desired=index<signReviewCount?320:480;if(minecraft.getWindow().getGuiScaledWidth()!=desired){signReviewWindow(desired);minecraft.resizeDisplay();frames=0;return;}}
        if (minecraft.screen != screens.get(index)) minecraft.setScreen(screens.get(index));
    }
    /** 只调整独立测试窗口，分别截图最小布局和用户指出拥挤的实际 GUI 尺寸。 */
    private static void signReviewWindow(int width){org.lwjgl.glfw.GLFW.glfwSetWindowSize(Minecraft.getInstance().getWindow().handle(),width*4,width==320?960:1017);}
    /** 等实际绘制稳定后保存帧缓冲，写入完成后才切到下个页面。 */
    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (screens.isEmpty() || index >= screens.size() || saving) return;
        var client = Minecraft.getInstance();
        // 首次资源加载与引导页可能覆盖待截图页面，必须等实际页面稳定显示。
        if (client.getOverlay() != null || client.screen != screens.get(index)) { frames = 0; return; }
        if (++frames < 20) return;
        saving = true; var minecraft = Minecraft.getInstance();
        if (minecraft.getWindow().getGuiScale() != 4) { saving = false; frames = 0; return; }
        System.out.println("GUI capture scale=" + minecraft.getWindow().getGuiScale() + " size=" + minecraft.getWindow().getGuiScaledWidth() + "x" + minecraft.getWindow().getGuiScaledHeight());
        Screenshot.grab(Path.of(".").toFile(), (signReviewCount>0?"sign-ui-":"modern-") + index + ".png", minecraft.getMainRenderTarget(), 1, message -> saved = true);
    }
}
