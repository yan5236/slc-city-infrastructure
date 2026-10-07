package top.nanhaiblog.slcatcityfacilities.network;

import com.google.gson.JsonObject;
import top.nanhaiblog.slcatcityfacilities.roadmarking.*;

/** 道路设置请求的严格整数与布尔边界；禁止 Gson 对小数毫米或伪布尔静默截断。 */
final class RoadOptions {
    /** 只解析小参数对象，不保存会话或世界。 */
    private RoadOptions() {}
    /** 整数毫米和数量必须为 JSON 数字且精确可表示为 int，异常交给既有请求错误边界。 */
    private static int integer(JsonObject data,String key){var value=data.getAsJsonPrimitive(key);if(value==null||!value.isNumber())throw invalid();return value.getAsBigDecimal().intValueExact();}
    /** 自定义缺省保持旧请求的 false；已提供的任何布尔值必须是真正 JSON 布尔。 */
    private static boolean bool(JsonObject data,String key){var value=data.getAsJsonPrimitive(key);if(value==null&&key.equals("custom"))return false;if(value==null||!value.isBoolean())throw invalid();return value.getAsBoolean();}
    /** 区域参数保留精确毫米值和明确自定义位，类型范围仍由领域值对象检查。 */
    static RoadRegion.Parameters region(JsonObject data){return new RoadRegion.Parameters(integer(data,"width"),integer(data,"gap"),integer(data,"border"),bool(data,"custom"));}
    /** 车位宽长、角度、数量全部要求整数，不把 45.5 度悄悄改成 45 度。 */
    static RoadParking.Settings parking(JsonObject data){return new RoadParking.Settings(integer(data,"width"),integer(data,"length"),integer(data,"angle"),integer(data,"count"),bool(data,"custom"));}
    /** 图形宽长仍按独立米制外框保存，两点距离不参与此处规格解析。 */
    static RoadGraphics.Settings graphic(JsonObject data){return new RoadGraphics.Settings(integer(data,"width"),integer(data,"length"),bool(data,"custom"));}
    /** 重复操作要求明确的组数与间隔，标准表格规则由操作种类进一步校验。 */
    static RoadRepeat.Settings repeat(JsonObject data){return new RoadRepeat.Settings(integer(data,"count"),integer(data,"gap"),bool(data,"custom"));}
    /** 文字布局只接受已知字体、整数米制参数和真正布尔，字串及用途在 RoadText 统一检查。 */
    static RoadText.Settings textSettings(JsonObject data){return new RoadText.Settings(RoadText.Font.valueOf(data.get("font").getAsString()),integer(data,"height"),integer(data,"width"),integer(data,"gap"),bool(data,"vertical"),integer(data,"color"),bool(data,"custom"));}
    /** 参数类型错误不生成半份草稿。 */
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("error.slcatcityfacilities.road_geometry");}
}
