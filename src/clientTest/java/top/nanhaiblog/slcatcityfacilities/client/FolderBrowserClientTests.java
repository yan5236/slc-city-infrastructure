package top.nanhaiblog.slcatcityfacilities.client;

import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import top.nanhaiblog.slcatcityfacilities.client.ui.RowList;

/** 使用真实屏幕鼠标分派回归滑块交互，避免仅调用内部拖动函数产生假通过。 */
final class FolderBrowserClientTests {
    /** 测试集合无需实例化。 */
    private FolderBrowserClientTests() {}
    /** 检查拖出边界、松手、轨道跳转、滚轮和部分可见行的绘制区域和点击位置一致。 */
    static void verify() {
        AtomicInteger scroll = new AtomicInteger(), selected = new AtomicInteger(-1), count = new AtomicInteger(100);
        var screen = new ListScreen(); screen.init(320, 240);
        var list = new RowList(10, 10, 100, 50, count::get, i -> "灯组 " + i, i -> i == selected.get(),
                selected::set, 0, scroll::set);
        screen.attach(list);
        screen.mouseClicked(mouse(105, 12), false);
        screen.mouseDragged(mouse(105, 200), 0, 188);
        if (scroll.get() != 2350 || selected.get() != -1) throw new AssertionError("Scrollbar must reach bottom without selecting a row");
        screen.mouseDragged(mouse(105, -30), 0, -230);
        if (scroll.get() != 0) throw new AssertionError("Scrollbar must clamp to top outside bounds");
        screen.mouseReleased(mouse(105, -30));
        screen.mouseDragged(mouse(105, 200), 0, 230);
        if (scroll.get() != 0) throw new AssertionError("Released thumb must stop dragging");
        screen.mouseClicked(mouse(105, 35), false);
        screen.mouseReleased(mouse(105, 35));
        if (scroll.get() != 1175 || selected.get() != -1) throw new AssertionError("Track click must center thumb without selecting");
        screen.mouseScrolled(50, 30, 0, -1);
        if (scroll.get() != 1247) throw new AssertionError("Wheel must continue from dragged position");
        screen.mouseClicked(mouse(20, 59), false);
        screen.mouseReleased(mouse(20, 59));
        if (selected.get() != 54) throw new AssertionError("Visible partial row must be selectable");
        screen.mouseClicked(mouse(20, 20), false);
        screen.mouseReleased(mouse(20, 20));
        if (selected.get() != 52) throw new AssertionError("Row hit must match scrolled viewport");
        count.set(1);
        screen.mouseClicked(mouse(20, 20), false);
        screen.mouseReleased(mouse(20, 20));
        if (scroll.get() != 0 || selected.get() != 0) throw new AssertionError("Shrinking data must clamp stale scroll before hit testing");
    }
    /** 使用实际加载语言检查系统分类、用户原名、参数顺序和服务端校验错误。 */
    static void verifyLocalization() {
        boolean chinese = UiText.text("save").getString().equals("保存");
        String folder = chinese ? "未分类" : "Uncategorized";
        String name = "screen.slcatcityfacilities.save %s 人民路";
        var system = top.nanhaiblog.slcatcityfacilities.group.GroupCatalog.UNCATEGORIZED;
        var row = EditorSession.object("id", system, "name", "历史名称");
        if (!UiText.folder(row).getString().equals(folder)) throw new AssertionError("System folder must translate by identity");
        row.addProperty("id", java.util.UUID.randomUUID().toString());
        row.addProperty("name", name);
        if (!UiText.folder(row).getString().equals(name)) throw new AssertionError("User folder must remain literal");
        var group = EditorSession.object("name", name, "categoryId", system, "categoryName", "历史名称");
        if (!UiText.group(group).getString().equals(folder + " / " + name)) throw new AssertionError("Group path must preserve user text");
        if (!UiText.group(new com.google.gson.JsonObject()).getString().equals(chinese ? "未分配" : "Unassigned"))
            throw new AssertionError("Deleted group must translate");
        if (!UiText.text("stage", 2, 20).getString().equals(chinese ? "2 · 20 秒" : "2 · 20 s"))
            throw new AssertionError("Stage placeholders must resolve");
        if (!UiText.connection(EditorSession.object("linked", true, "connection", "1, 2, 3")).getString()
                .equals(chinese ? "控制柜 1, 2, 3" : "Controller 1, 2, 3")) throw new AssertionError("Connection must translate");
        try {
            new top.nanhaiblog.slcatcityfacilities.group.GroupCatalog().requireGroup(java.util.UUID.randomUUID(), 0);
            throw new AssertionError("Missing group must be rejected");
        } catch (IllegalArgumentException expected) {
            if (!expected.getMessage().equals("error.slcatcityfacilities.group_deleted")) throw new AssertionError("Server must return an error key");
            if (!UiText.error(expected.getMessage()).getString().equals(chinese ? "灯组已删除，请刷新" : "Group deleted. Please refresh."))
                throw new AssertionError("Server error must translate on client");
        }
        System.out.println("Localization checks passed: " + (chinese ? "zh_cn" : "en_us"));
    }
    /** 构造本版本原生左键事件，不使用空事件跳过真实输入分支。 */
    private static MouseButtonEvent mouse(double x, double y) { return new MouseButtonEvent(x, y, new MouseButtonInfo(0, 0)); }
    /** 轻量测试屏幕仅挂载真实列表，鼠标捕获和释放沿用原生屏幕实现。 */
    private static final class ListScreen extends Screen {
        /** 测试页面不依赖世界或服务端，仅复用已加载客户端。 */
        private ListScreen() { super(Component.literal("列表拖动回归")); }
        /** 将列表注册为真实事件子控件，保证经过屏幕的焦点与拖动分派。 */
        private void attach(RowList list) { addRenderableWidget(list); }
    }
}
