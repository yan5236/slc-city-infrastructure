package top.nanhaiblog.slcatcityfacilities.client;

import com.google.gson.JsonObject;
import net.minecraft.network.chat.Component;
import top.nanhaiblog.slcatcityfacilities.group.GroupCatalog;

/** 客户端展示文本边界：翻译系统文案，保留玩家名称的字面值。 */
public final class UiText {
    /** 文本转换无会话状态，不需要实例。 */
    private UiText() {}
    /** 保留翻译组件及参数，让当前客户端语言决定词序和最终显示。 */
    public static Component text(String key, Object... args) {
        return Component.translatable("screen.slcatcityfacilities." + key, args);
    }
    /** 开关标签整体使用占位符，避免把中文后缀拼到其他语言上。 */
    public static Component toggle(Component label, boolean enabled) {
        return text("toggle", label, text(enabled ? "on" : "off"));
    }
    /** 错误字段仅接受协议错误键；异常实现细节统一显示可翻译的通用提示。 */
    public static Component error(String key) {
        return Component.translatable(key != null && key.matches("error\\.slcatcityfacilities\\.[a-z_]+")
                ? key : "error.slcatcityfacilities.invalid_config");
    }
    /** 依据固定分类身份翻译系统文件夹，不把用户创建的同名文件夹当系统项。 */
    public static Component folder(JsonObject folder) {
        return category(folder.get("id").getAsString(), folder.get("name").getAsString());
    }
    /** 旧存档保留原分类名称；系统身份的展示不依赖该历史字段。 */
    private static Component category(String id, String name) {
        return GroupCatalog.UNCATEGORIZED.toString().equals(id) ? text("uncategorized") : Component.literal(name);
    }
    /** 结构化组名分别处理系统分类和用户名称，空对象表示组已删除或未分配。 */
    public static Component group(JsonObject group) {
        if (!group.has("name")) return text("unassigned");
        return text("group_path", category(group.get("categoryId").getAsString(), group.get("categoryName").getAsString()),
                Component.literal(group.get("name").getAsString()));
    }
    /** 服务端只传坐标，未连接提示和控制柜前缀由客户端语言决定。 */
    public static Component connection(JsonObject device) {
        return device.get("linked").getAsBoolean() ? text("connection", device.get("connection").getAsString())
                : text("connection_none");
    }
}
