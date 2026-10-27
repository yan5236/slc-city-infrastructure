package top.nanhaiblog.slcatcityfacilities.roadsign;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** 随包道路标牌目录；服务端只读标识和尺寸，不加载图片或字体。 */
public final class SignCatalog {
    public static final JsonObject DATA = read("catalog.json");
    public static final Map<String, JsonObject> MODELS = index("models");
    public static final Map<String, JsonObject> SYMBOLS = index("symbols");
    public static final Map<String, JsonObject> BOARDS = index("boards");
    /** 目录是静态只读资源，不创建业务管理器。 */
    private SignCatalog() {}
    /** 从受信包内路径读取 JSON；资源缺失明确失败，不把空目录交给玩家。 */
    public static JsonObject read(String path) {
        try (var stream = SignCatalog.class.getResourceAsStream("/assets/slcatcityfacilities/road_signs/" + path)) {
            if (stream == null) throw new IllegalStateException("Missing road sign asset: " + path);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException error) { throw new IllegalStateException("Unable to read road sign asset", error); }
    }
    /** 以制作目录顺序索引条目，拒绝重复身份，调用方不能改写索引。 */
    private static Map<String, JsonObject> index(String key) {
        var result = new LinkedHashMap<String, JsonObject>();
        for (var item : DATA.getAsJsonArray(key)) {
            var object = item.getAsJsonObject();
            if (result.put(object.get("id").getAsString(), object) != null) throw new IllegalStateException("Duplicate sign asset");
        }
        return Collections.unmodifiableMap(result);
    }
    /** 返回底板的素材身份；支撑结构不具有可编辑牌面。 */
    public static String board(String model) { return model.startsWith("board_") ? model.substring(6) : ""; }
    /** 仅九宫格型号按颜色区分拼装族；独立蓝黄小矩形牌不拼装，旧九宫格身份继续兼容存档。 */
    public static String family(String model) {
        for (String color : List.of("blue", "green", "white"))
            if (model.matches("board_" + color + "_(top|middle|bottom)_(left|center|right)")) return color;
        return "";
    }
    /** 创造栏每种大牌仅展示中间板块；旧边角仍注册，以便现有方块、物品和指令继续工作。 */
    public static boolean listed(String model){return family(model).isEmpty()||model.endsWith("_middle_center");}
}
