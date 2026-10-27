package top.nanhaiblog.slcatcityfacilities.roadsign;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** 版本一的分层版面协议；统一有限数、文本、图形白名单及有界路径校验。 */
public final class SignScene {
    public static final int MAX_LAYERS = 64, MAX_BYTES = 22000;
    public static final List<String> SHAPES=List.of("line_horizontal","line_vertical","dash_horizontal","dash_vertical","rectangle","rectangle_outline","ellipse","ellipse_outline");
    /** 只提供协议与纯数据操作，不引用客户端。 */
    private SignScene() {}
    /** 创建空白版面，像素单位固定每米 512；底板与对象分开保存。 */
    public static JsonObject blank(double width, double height) {
        var scene = new JsonObject(); scene.addProperty("schema", 1);
        scene.addProperty("width", width); scene.addProperty("height", height);
        scene.add("layers", new JsonArray()); return scene;
    }
    /** 新元素以中心定位，旋转围绕中心；矩形和椭圆默认填充且可切换描边，大小只作用于自身，名字为字面文本。 */
    public static JsonObject layer(String type, String value, double x, double y, double width, double height) {
        var layer = new JsonObject(); layer.addProperty("type", type); layer.addProperty("name", value);
        layer.addProperty("x", x); layer.addProperty("y", y); layer.addProperty("width", width); layer.addProperty("height", height);
        layer.addProperty("rotation", 0); layer.addProperty("scale", 1); layer.addProperty("color", "#ffffff");
        layer.addProperty("visible", true); layer.addProperty("locked", false); layer.addProperty("group", "");
        if (type.equals("text")) { layer.addProperty("text", value); layer.addProperty("stroke", .02); }
        else if (type.equals("symbol") || type.equals("board")) layer.addProperty("asset", value);
        else if(type.equals("rect")||type.equals("ellipse")){layer.addProperty("stroke",.03);layer.addProperty("filled",true);}
        else { layer.addProperty("stroke", .05); layer.addProperty("arrow", false);layer.addProperty("dashed",false); var points = new JsonArray();
            for (double[] p : new double[][]{{0,1},{.5,.5},{1,0}}) {var a = new JsonArray();for (double n : p)a.add(n);points.add(a);} layer.add("points",points); }
        return layer;
    }
    /** 按给定中心与可用宽高返回独立基础形状；椭圆保留宽高，设为等宽高即为圆；未知身份抛出无效配置异常，几何预算由 checked 统一验证。 */
    public static JsonObject shape(String id,double x,double y,double width,double height){
        if(!SHAPES.contains(id))throw invalid();boolean rectangle=id.startsWith("rectangle"),ellipse=id.startsWith("ellipse"),vertical=id.endsWith("vertical");
        var result=layer(ellipse?"ellipse":rectangle?"rect":"path",id,x,y,vertical?Math.min(width,height/3):width,vertical||ellipse?height:Math.min(height,width/(rectangle?1.6:3)));
        if(rectangle||ellipse)result.addProperty("filled",!id.endsWith("_outline"));
        else{
            var points=new JsonArray();for(int i=0;i<2;i++){var point=new JsonArray();point.add(vertical?.5:i);point.add(vertical?i:.5);points.add(point);}
            result.add("points",points);result.addProperty("dashed",id.startsWith("dash_"));
        }
        return result;
    }
    /** 验证并返回深副本；矩形与椭圆共用填充及描边校验，异常在写入前抛出，禁止截断、未知资源或非有限坐标。 */
    public static JsonObject checked(JsonObject scene) {
        if (scene.toString().getBytes(StandardCharsets.UTF_8).length > MAX_BYTES || integer(scene,"schema") != 1) throw invalid();
        number(scene,"width",16,8192); number(scene,"height",16,8192);
        var layers = scene.getAsJsonArray("layers"); if (layers == null || layers.size() > MAX_LAYERS) throw invalid();
        for (var element : layers) {
            var layer = element.getAsJsonObject(); String type = string(layer,"type",12);
            if (!Set.of("text","symbol","board","path","curve","rect","ellipse").contains(type)) throw invalid();
            string(layer,"name",80); string(layer,"group",40);
            number(layer,"x",-16384,16384); number(layer,"y",-16384,16384);
            number(layer,"width",1,16384); number(layer,"height",1,16384); number(layer,"rotation",-36000,36000);
            if(layer.has("scale"))number(layer,"scale",.000001,16384);
            if (!string(layer,"color",7).matches("#[0-9a-fA-F]{6}")) throw invalid();
            for (String key : List.of("visible","locked")) if (!layer.get(key).isJsonPrimitive() || !layer.getAsJsonPrimitive(key).isBoolean()) throw invalid();
            if (type.equals("text")) { string(layer,"text",256); number(layer,"stroke",0,.15); }
            if (type.equals("symbol") && !SignCatalog.SYMBOLS.containsKey(string(layer,"asset",80))) throw invalid();
            if (type.equals("board") && !SignCatalog.BOARDS.containsKey(string(layer,"asset",80))) throw invalid();
            if(type.equals("rect")||type.equals("ellipse")){number(layer,"stroke",.001,1);if(!layer.getAsJsonPrimitive("filled").isBoolean())throw invalid();}
            if (type.equals("path") || type.equals("curve")) {
                number(layer,"stroke",.001,1);
                if(layer.has("dashed")&&!layer.getAsJsonPrimitive("dashed").isBoolean())throw invalid();
                if (!layer.getAsJsonPrimitive("arrow").isBoolean()) throw invalid();
                var points=layer.getAsJsonArray("points"); if(points.size()<2||points.size()>32)throw invalid();
                for(var item:points) {var p=item.getAsJsonArray();if(p.size()!=2)throw invalid();for(var coordinate:p){double n=coordinate.getAsDouble();if(!Double.isFinite(n)||n< -4||n>4)throw invalid();}}
            }
        }
        SignHierarchy.validate(layers);
        return scene.deepCopy();
    }
    /** 数值范围校验共用入口；缺字段或类型错误由协议层统一映射为无效配置。 */
    public static double number(JsonObject object,String key,double min,double max) {
        if (!object.getAsJsonPrimitive(key).isNumber()) throw invalid();
        double value=object.get(key).getAsDouble(); if(!Double.isFinite(value)||value<min||value>max)throw invalid(); return value;
    }
    /** 整数必须精确，拒绝 Gson 隐式截断小数和溢出。 */
    public static long integer(JsonObject object,String key) {try{return object.get(key).getAsBigDecimal().longValueExact();}catch(RuntimeException e){throw invalid();}}
    /** 字面字符串限制字符数、UTF-8 与控制字符，不允许注入资源路径或格式字符。 */
    public static String string(JsonObject object,String key,int limit) {
        if(!object.getAsJsonPrimitive(key).isString())throw invalid();String value=object.get(key).getAsString();
        if(value.codePointCount(0,value.length())>limit||value.getBytes(StandardCharsets.UTF_8).length>limit*4
                ||value.codePoints().anyMatch(c->Character.isISOControl(c)||Character.getType(c)==Character.FORMAT))throw invalid();return value;
    }
    /** 使用既有本地化错误键，避免向客户端泄漏解析器异常详情。 */
    public static IllegalArgumentException invalid(){return new IllegalArgumentException("error.slcatcityfacilities.invalid_config");}
    /** 将交换模板转为中心定位对象；保留基础形状参数及路径节点、箭头，文字优先使用测得字宽，旧模板缺字段保留原估算。 */
    public static JsonObject template(JsonObject source) {
        double w=source.getAsJsonArray("canvas").get(0).getAsDouble(),h=source.getAsJsonArray("canvas").get(1).getAsDouble();
        var result=blank(w,h);
        for(var item:source.getAsJsonArray("layers")) {
            var s=item.getAsJsonObject();String type=s.get("type").getAsString();
            double lw=s.has("width")?s.get("width").getAsDouble():type.equals("text")?s.get("size").getAsDouble()*Math.max(1,s.get("text").getAsString().codePointCount(0,s.get("text").getAsString().length()))*.85:w;
            double lh=type.equals("text")?s.get("size").getAsDouble():s.has("height")?s.get("height").getAsDouble():h;
            double x=s.has("x")?s.get("x").getAsDouble():0,y=s.has("y")?s.get("y").getAsDouble():0;
            if(!type.equals("text")){x+=lw/2;y+=lh/2;}
            var layer=layer(type,type.equals("text")?s.get("text").getAsString():s.has("asset")?s.get("asset").getAsString():type,x,y,lw,lh);
            if(s.has("color"))layer.add("color",s.get("color"));
            if(type.equals("rect")||type.equals("ellipse"))for(String key:List.of("filled","stroke"))if(s.has(key))layer.add(key,s.get(key));
            if(type.equals("path")||type.equals("curve"))for(String key:List.of("points","stroke","arrow","dashed"))if(s.has(key))layer.add(key,s.get(key).deepCopy());
            if(type.equals("board"))layer.addProperty("locked",true);
            result.getAsJsonArray("layers").add(layer);
        }
        return checked(result);
    }
    /** 用户主动适配模板时统一缩放位置与尺寸，普通拼装不调用此操作。 */
    public static JsonObject fit(JsonObject source,double width,double height) {
        var result=source.deepCopy(); double sx=width/result.get("width").getAsDouble(),sy=height/result.get("height").getAsDouble();
        for(var item:result.getAsJsonArray("layers")){var l=item.getAsJsonObject();for(String key:List.of("x","width"))l.addProperty(key,l.get(key).getAsDouble()*sx);for(String key:List.of("y","height"))l.addProperty(key,l.get(key).getAsDouble()*sy);}
        result.addProperty("width",width);result.addProperty("height",height);return checked(result);
    }
}
