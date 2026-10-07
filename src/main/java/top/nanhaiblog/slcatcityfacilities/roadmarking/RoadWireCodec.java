package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.nio.ByteBuffer;
import java.util.*;
import com.google.gson.*;

/** 有界道路快照的双精度二进制字段；避免大轮廓 JSON 键名重复超过既有 24 KiB 信封。 */
public final class RoadWireCodec {
    private static final Gson JSON=new Gson();
    /** 固定编码无需保存会话或世界。 */
    private RoadWireCodec() {}
    /** 最多 512 个坐标保留完整 double 精度，含平滑轮廓也不截断或改为低精度浮点。 */
    public static String vertices(List<RoadVector> vertices){if(vertices.size()>512)throw RoadBudget.exceeded();var buffer=ByteBuffer.allocate(vertices.size()*24);for(var p:vertices)buffer.putDouble(p.x()).putDouble(p.y()).putDouble(p.z());return Base64.getEncoder().encodeToString(buffer.array());}
    /** 解码前限制 Base64 长度，拒绝截断、不成组和非有限坐标，空列表只用于尚无选择的草稿。 */
    public static List<RoadVector> vertices(String packed){if(packed.length()>16384)throw RoadBudget.exceeded();var bytes=Base64.getDecoder().decode(packed);if(bytes.length%24!=0||bytes.length>512*24)throw RoadBudget.exceeded();var buffer=ByteBuffer.wrap(bytes);var result=new ArrayList<RoadVector>();while(buffer.hasRemaining())result.add(new RoadVector(buffer.getDouble(),buffer.getDouble(),buffer.getDouble()));return List.copyOf(result);}
    /** 点序最多 130 个，保存 UUID、参考坐标、真实表面及微调偏移；预览不需要服务器支撑或修订元数据。 */
    public static String points(List<RoadGraph.Point> points){if(points.size()>130)throw RoadBudget.exceeded();var buffer=ByteBuffer.allocate(points.size()*56);for(var p:points)buffer.putLong(p.id().getMostSignificantBits()).putLong(p.id().getLeastSignificantBits()).putDouble(p.position().x()).putDouble(p.position().y()).putDouble(p.position().z()).putDouble(p.surfaceHeight()==null?Double.NaN:p.surfaceHeight()).putDouble(p.offsetY());return Base64.getEncoder().encodeToString(buffer.array());}
    /** 空高度的 NaN 仅代表旧点没有表面元数据，位置仍严格有限；业务修改始终使用服务端原对象。 */
    public static List<RoadGraph.Point> points(String packed){if(packed.length()>9708)throw RoadBudget.exceeded();var bytes=Base64.getDecoder().decode(packed);if(bytes.length%56!=0||bytes.length>130*56)throw RoadBudget.exceeded();var buffer=ByteBuffer.wrap(bytes);var result=new ArrayList<RoadGraph.Point>();while(buffer.hasRemaining()){var id=new UUID(buffer.getLong(),buffer.getLong());var position=new RoadVector(buffer.getDouble(),buffer.getDouble(),buffer.getDouble());double height=buffer.getDouble(),offset=buffer.getDouble();result.add(new RoadGraph.Point(id,position,0,Double.isNaN(height)?null:height,offset,0));}return List.copyOf(result);}
    /** 本地还原 UI 需要的数组，网络仍传紧凑字段；仅修改当前只读快照，不触及领域图。 */
    public static void inflate(JsonObject data){for(var key:new String[]{"points","objectPoints","candidates"})if(data.has(key+"Packed"))data.add(key,JSON.toJsonTree(points(data.get(key+"Packed").getAsString())));}
}
