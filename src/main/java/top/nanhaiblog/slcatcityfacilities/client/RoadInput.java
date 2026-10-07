package top.nanhaiblog.slcatcityfacilities.client;
//? if fabric {
/*import top.nanhaiblog.slcatcityfacilities.platform.fabric.client.ClientTransport;
*///?} else {
import top.nanhaiblog.slcatcityfacilities.platform.neoforge.client.ClientTransport;
//?}

import java.util.UUID;
import net.minecraft.client.Minecraft;
import top.nanhaiblog.slcatcityfacilities.item.RoadToolItem;
import top.nanhaiblog.slcatcityfacilities.network.ConfigRequest;

/** 世界鼠标交互只发送动作意图，实际目标与权限由服务端重新命中。 */
public final class RoadInput {
    private static boolean attacking;
    private static UUID token;
    private static UUID pending;
    private static boolean using;
    /** 输入桥接不持有世界引用。 */
    private RoadInput() {}
    /** 记住当前选择会话用于取消；世界切换时传 null 释放旧令牌。 */
    public static void session(UUID value) { token = value; }
    /** 世界切换释放输入等待；不会把旧服务器请求或按住状态带到新世界。 */
    public static void reset() { token=null; pending=null; attacking=false; using=false; }
    /** 有标记候选才消费输入；标记道具含潜行右键用于推拉，其余工具保留原设置入口。 */
    public static boolean click(boolean attack) {
        var mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null) return false;
        String tool=top.nanhaiblog.slcatcityfacilities.network.RoadNetworking.tool(mc.player);
        if(tool.isEmpty()||attack&&!tool.equals("remover")||!attack&&!tool.equals("marker")&&!tool.equals("editor")&&mc.player.isShiftKeyDown())return false;
        if (RoadClient.hits().isEmpty()) return false;
        if (attack) attacking = true;
        else if (using) return true;
        else using = true;
        if (pending != null) return true;
        pending = UUID.randomUUID();
        ClientTransport.send(new ConfigRequest(new UUID(0,0), pending, "roadPick", attack ? "{\"attack\":true}" : "{\"attack\":false}"));
        return true;
    }
    /** 世界内请求没有设置页回调，错误以动作栏显示；成功快照继续交给原接收入口。 */
    public static void receive(top.nanhaiblog.slcatcityfacilities.network.ConfigResponse response) {
        if (!response.request().equals(pending)) return;
        pending = null;
        var player = Minecraft.getInstance().player;
        if (response.action().equals("error") && player != null) Minecraft.getInstance().gui.setOverlayMessage(net.minecraft.network.chat.Component.translatable(
                com.google.gson.JsonParser.parseString(response.data()).getAsJsonObject().get("error").getAsString()),false);
    }
    /** 一次按住只拆一个点，即使快照已删除标记也不允许继续挖路面。 */
    public static boolean blockAttack(boolean held) {
        var mc=Minecraft.getInstance();
        if (!mc.options.keyUse.isDown()) using=false;
        if (!held) attacking = false;
        return attacking;
    }
    /** 清除服务端尚未配对的选择；已提交对象不参与取消，普通菜单保持 Esc 原行为。 */
    public static boolean cancel() {
        var mc = Minecraft.getInstance();
        if (mc.screen != null || token == null) return false;
        ClientTransport.send(new ConfigRequest(token, UUID.randomUUID(), "abort", "{}"));
        RoadClient.clearDraft(); return true;
    }
}
