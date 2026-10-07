package top.nanhaiblog.slcatcityfacilities.roadmarking;

import com.google.gson.*;
import java.util.List;

/** 结构化道路存档编码；模式版本严格检查，损坏对象不得当空世界加载。 */
public final class RoadGraphCodec {
    private static final Gson JSON = new Gson();
    private static final java.util.Set<String> INTEGER_FIELDS=java.util.Set.of("schema","revision","support","width","height","length","angle","count","dash","color","rgb","offset");
    /** 编码器不保存世界或玩家引用。 */
    private RoadGraphCodec() {}
    /** 输出独立的点和段数组，避免将整个档案放入 NBT 单字符串。 */
    public static JsonObject encode(RoadGraph graph) {
        JsonObject data = JSON.toJsonTree(graph.snapshot()).getAsJsonObject(); data.addProperty("schema", 1); return data;
    }
    /** 逐个调用值对象构造器并校验完整图，拒绝未知模式、缺失字段和悬空引用。 */
    public static RoadGraph decode(JsonObject data) {
        try {integral(data);}catch(ArithmeticException invalid){throw new IllegalArgumentException("Damaged road marking integer",invalid);}
        if (!data.has("schema") || data.get("schema").getAsBigDecimal().intValueExact() != 1
                || !data.has("revision") || !data.has("points") || !data.has("segments"))
            throw new IllegalArgumentException("Unsupported or damaged road marking archive");
        for(var point:data.getAsJsonArray("points")) {
            required(point,"id","position","support","revision");required(point.getAsJsonObject().get("position"),"x","y","z");
        }
        for(var segment:data.getAsJsonArray("segments"))required(segment,"id","from","to","curve","style","phase","revision");
        var points = data.getAsJsonArray("points").asList().stream().map(p -> JSON.fromJson(p, RoadGraph.Point.class)).toList();
        var segments = data.getAsJsonArray("segments").asList().stream().map(RoadGraphCodec::segment).toList();
        var symbols = data.has("symbols") ? data.getAsJsonArray("symbols").asList().stream().map(RoadGraphCodec::symbol).toList() : List.<RoadSymbol>of();
        var regions=data.has("regions")?data.getAsJsonArray("regions").asList().stream().map(RoadGraphCodec::region).toList():List.<RoadRegion>of();
        var texts=data.has("texts")?data.getAsJsonArray("texts").asList().stream().map(RoadGraphCodec::text).toList():List.<RoadText>of();
        return new RoadGraph(new RoadGraph.Snapshot(data.get("revision").getAsBigDecimal().longValueExact(), points, segments, symbols,regions,texts));
    }
    /** 必须字段缺失或显式 null 均视为坏档，兼容字段 surfaceHeight、offsetY、stroke 不在必需集合内。 */
    private static void required(JsonElement value,String... fields) {
        if(!value.isJsonObject())throw new IllegalArgumentException("Damaged road marking object");
        for(String field:fields)if(!value.getAsJsonObject().has(field)||value.getAsJsonObject().get(field).isJsonNull())throw new IllegalArgumentException("Damaged road marking field");
    }
    /** 整数存档字段必须精确，禁止小数修订号或超范围毫米被 Gson 截断；闭环 gap 的小数值明确保留。 */
    private static void integral(JsonElement element) {
        if(element.isJsonArray()){for(var child:element.getAsJsonArray())integral(child);return;}
        if(!element.isJsonObject())return;
        var data=element.getAsJsonObject();
        for(var entry:data.entrySet()) {
            String key=entry.getKey();var value=entry.getValue();
            if(INTEGER_FIELDS.contains(key)) {
                if(!value.isJsonPrimitive()||!value.getAsJsonPrimitive().isNumber())throw new IllegalArgumentException("Damaged road marking integer");
                if(key.equals("revision")||key.equals("support"))value.getAsBigDecimal().longValueExact();else value.getAsBigDecimal().intValueExact();
            }
            if((key.equals("settings")||key.equals("parameters"))&&value.isJsonObject()&&value.getAsJsonObject().has("gap"))value.getAsJsonObject().get("gap").getAsBigDecimal().intValueExact();
            integral(value);
        }
    }
    /** 图形规格恢复 NBT 字节布尔；旧箭头无 settings 仍兼容，显式未知类型不能被 Gson 的 null 降级。 */
    private static RoadSymbol symbol(JsonElement encoded){var copy=encoded.deepCopy().getAsJsonObject();if(copy.has("kind")&&!copy.get("kind").isJsonNull())RoadArrows.Kind.valueOf(copy.get("kind").getAsString());if(copy.has("graphic")&&!copy.get("graphic").isJsonNull())RoadGraphics.Kind.valueOf(copy.get("graphic").getAsString());if(copy.has("settings"))booleanValue(copy.getAsJsonObject("settings"),"custom");return JSON.fromJson(copy,RoadSymbol.class);}
    /** 文字布局恢复字节布尔；旧档用途缺失按一般文字兼容，显式未知用途拒绝而非降级后重存。 */
    private static RoadText text(JsonElement encoded) {
        var copy=encoded.deepCopy().getAsJsonObject();var settings=copy.getAsJsonObject("settings");
        if(copy.has("kind")&&!copy.get("kind").isJsonNull())RoadText.Kind.valueOf(copy.get("kind").getAsString());
        booleanValue(settings,"vertical");booleanValue(settings,"custom");return JSON.fromJson(copy,RoadText.class);
    }
    /** 旧区域缺少参数时沿用基础规格；新 NBT 的自定义标识恢复字节布尔且拒绝其余值。 */
    private static RoadRegion region(JsonElement encoded) {
        var copy=encoded.deepCopy().getAsJsonObject();
        if(copy.has("parameters"))booleanValue(copy.getAsJsonObject("parameters"),"custom");
        if(copy.has("parking")&&copy.getAsJsonObject("parking").has("custom"))booleanValue(copy.getAsJsonObject("parking"),"custom");
        return JSON.fromJson(copy,RoadRegion.class);
    }
    /** JSON 与 NBT 共用严格布尔边界；只允许 true/false 或原生 0/1 字节，不接受文本。 */
    private static void booleanValue(JsonObject object,String key) {
        var value=object.getAsJsonPrimitive(key);
        if(!value.isBoolean()&&!value.isNumber())throw new IllegalArgumentException("Damaged road marking boolean");
        if(value.isNumber()) {
            int number=value.getAsBigDecimal().intValueExact();if(number!=0&&number!=1)throw new IllegalArgumentException("Damaged road marking boolean");
            object.addProperty(key,number==1);
        }
    }
    /** NBT 没有布尔类型；仅将合法的 0/1 字节恢复成布尔值，其他数字视为损坏，且不改调用方 JSON。 */
    private static RoadGraph.Segment segment(JsonElement encoded) {
        var copy = encoded.deepCopy().getAsJsonObject();
        var style = copy.getAsJsonObject("style");
        booleanValue(style,"lane");
        return JSON.fromJson(copy, RoadGraph.Segment.class);
    }
}
