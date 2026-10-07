package top.nanhaiblog.slcatcityfacilities.roadmarking;
//? if fabric {
/*import top.nanhaiblog.slcatcityfacilities.platform.fabric.network.ServerTransport;
*///?} else {
import top.nanhaiblog.slcatcityfacilities.platform.neoforge.network.ServerTransport;
//?}

import com.google.gson.*;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import top.nanhaiblog.slcatcityfacilities.network.ConfigResponse;

/** 覆盖区块订阅；曲线端点未加载时，中间区块仍可独立收到完整绘制数据。 */
public final class RoadWatch {
    private static final Gson JSON = new Gson();
    private final Map<Long, Set<UUID>> chunks = new HashMap<>();
    private final Map<UUID, JsonObject> objects = new LinkedHashMap<>();
    private final Map<UUID,Set<Long>> coverage=new HashMap<>();
    private final Map<UUID, Map<UUID, Long>> sent = new HashMap<>();
    private long indexed = -1;
    /** 索引归属于单个维度的存档实例，重启后按业务对象重建。 */
    public RoadWatch() {}
    /** 每刻发送有界增量，离开范围发送移除；读同步不能修改业务或取得编辑令牌。 */
    public void tick(ServerLevel level, RoadGraph graph) {
        if (indexed != graph.revision()) rebuild(graph);
        sent.keySet().removeIf(id -> level.players().stream().noneMatch(p -> p.getUUID().equals(id)));
        for (var player : level.players()) if (ServerTransport.canSend(player)) sync(player);
    }
    /** 业务修订改变时只重建变化对象的信封与覆盖；保留未变对象，不在单点移动后重复序列化全图。 */
    private void rebuild(RoadGraph graph) {
        var snapshot = graph.snapshot(); var connected = new HashSet<UUID>();var seen=new HashSet<UUID>();
        for (var s : snapshot.segments()) {
            connected.add(s.from()); connected.add(s.to());if(!changed(s.id(),s.revision(),seen))continue; var covered = new HashSet<Long>();
            for (var p : s.curve().samples()) {
                int cx = chunk(p.x()), cz = chunk(p.z());
                for (int x = cx-1; x <= cx+1; x++) for (int z = cz-1; z <= cz+1; z++) covered.add(key(x,z));
            }
            var value=JSON.toJsonTree(s).getAsJsonObject();value.addProperty("terrainSeeds",RoadWireCodec.vertices(List.of(graph.point(s.from()).terrain(),graph.point(s.to()).terrain())));
            add(s.id(), "segment",value, s.revision(), covered);
        }
        for (var s : snapshot.symbols()) {
            connected.add(s.anchor()); connected.add(s.direction());if(!changed(s.id(),s.revision(),seen))continue; var outline = s.outline(graph);
            var covered = new HashSet<Long>();
            int minX=chunk(outline.stream().mapToDouble(RoadVector::x).min().orElseThrow()),maxX=chunk(outline.stream().mapToDouble(RoadVector::x).max().orElseThrow());
            int minZ=chunk(outline.stream().mapToDouble(RoadVector::z).min().orElseThrow()),maxZ=chunk(outline.stream().mapToDouble(RoadVector::z).max().orElseThrow());
            for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)covered.add(key(x,z));
            var value=new JsonObject();value.add("symbol",JSON.toJsonTree(s));value.add("anchor",JSON.toJsonTree(graph.point(s.anchor()).position()));value.add("direction",JSON.toJsonTree(graph.point(s.direction()).position()));
            value.addProperty("terrainSeeds",RoadWireCodec.vertices(List.of(graph.point(s.anchor()).terrain())));
            add(s.id(),"symbol",value,s.revision(),covered);
        }
        for(var r:snapshot.regions()) {
            connected.addAll(r.refs());if(!changed(r.id(),r.revision(),seen))continue;var outline=r.outline(graph);var covered=new HashSet<Long>();
            int minX=chunk(outline.stream().mapToDouble(RoadVector::x).min().orElseThrow()),maxX=chunk(outline.stream().mapToDouble(RoadVector::x).max().orElseThrow());
            int minZ=chunk(outline.stream().mapToDouble(RoadVector::z).min().orElseThrow()),maxZ=chunk(outline.stream().mapToDouble(RoadVector::z).max().orElseThrow());
            for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)covered.add(key(x,z));
            var value=new JsonObject();value.addProperty("kind",r.kind().name());value.addProperty("outlinePacked",RoadWireCodec.vertices(outline));value.addProperty("mask",r.masksLanes());
            value.add("parameters",JSON.toJsonTree(r.parameters()));value.add("axis",JSON.toJsonTree(r.axis().stream().map(id->graph.point(id).position()).toList()));
            value.addProperty("terrainSeeds",RoadWireCodec.vertices(r.points().stream().map(id->graph.point(id).terrain()).toList()));
            add(r.id(),"region",value,r.revision(),covered);
        }
        for(var text:snapshot.texts()) {
            connected.add(text.anchor());connected.add(text.direction());if(!changed(text.id(),text.revision(),seen))continue;var outline=text.outline(graph);var covered=new HashSet<Long>();
            int minX=chunk(outline.stream().mapToDouble(RoadVector::x).min().orElseThrow()),maxX=chunk(outline.stream().mapToDouble(RoadVector::x).max().orElseThrow());
            int minZ=chunk(outline.stream().mapToDouble(RoadVector::z).min().orElseThrow()),maxZ=chunk(outline.stream().mapToDouble(RoadVector::z).max().orElseThrow());
            for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)covered.add(key(x,z));
            var value=new JsonObject();value.add("text",JSON.toJsonTree(text));value.add("anchor",JSON.toJsonTree(graph.point(text.anchor()).position()));
            value.add("direction",JSON.toJsonTree(graph.point(text.direction()).position()));value.addProperty("terrainSeeds",RoadWireCodec.vertices(List.of(graph.point(text.anchor()).terrain())));add(text.id(),"text",value,text.revision(),covered);
        }
        for (var p : snapshot.points()) {
            if(!changed(p.id(),p.revision(),seen))continue;
            var value = JSON.toJsonTree(p).getAsJsonObject(); value.addProperty("connected", connected.contains(p.id()));
            add(p.id(), "point", value, p.revision(), Set.of(key(chunk(p.position().x()),chunk(p.position().z()))));
        }
        for(var id:new ArrayList<>(objects.keySet()))if(!seen.contains(id)){unlink(id);objects.remove(id);}
        indexed = graph.revision();
    }
    /** 记录当前仍存在的身份，比较对象修订；引用变更通过点修订反映 connected 状态。 */
    private boolean changed(UUID id,long revision,Set<UUID> seen){seen.add(id);var old=objects.get(id);return old==null||old.get("revision").getAsLong()!=revision;}
    /** 仅解除某个旧对象的覆盖，空区块集合一并回收，不影响该区块内其他对象。 */
    private void unlink(UUID id){var old=coverage.remove(id);if(old==null)return;for(var chunk:old){var ids=chunks.get(chunk);if(ids!=null){ids.remove(id);if(ids.isEmpty())chunks.remove(chunk);}}}
    /** 缓存每个对象的小信封与覆盖关系，不把三角网格写进协议。 */
    private void add(UUID id, String kind, JsonElement value, long revision, Set<Long> coverage) {
        unlink(id);this.coverage.put(id,Set.copyOf(coverage));
        var object = new JsonObject(); object.addProperty("id", id.toString()); object.addProperty("kind", kind);
        object.addProperty("revision", revision); object.add("value", value); objects.put(id, object);
        for (long chunk : coverage) chunks.computeIfAbsent(chunk, ignored -> new LinkedHashSet<>()).add(id);
    }
    /** 按玩家实际位置订阅九乘九区块，每刻最多 24 个对象；未发完的差异下一刻继续。 */
    private void sync(ServerPlayer player) {
        var visible = new LinkedHashSet<UUID>(); int cx = chunk(player.getX()), cz = chunk(player.getZ());
        for (int x = cx-4; x <= cx+4; x++) for (int z = cz-4; z <= cz+4; z++) visible.addAll(chunks.getOrDefault(key(x,z), Set.of()));
        var previous = sent.computeIfAbsent(player.getUUID(), ignored -> new HashMap<>()); int remaining = 24;
        for (var id : new ArrayList<>(previous.keySet())) if (!visible.contains(id)) {
            if (remaining-- <= 0) return;
            var deleted = new JsonObject(); deleted.addProperty("id", id.toString()); deleted.addProperty("kind", "remove");
            deleted.addProperty("deleted",!objects.containsKey(id));
            send(player, deleted); previous.remove(id);
        }
        for (var id : visible) {
            var object = objects.get(id); long revision = object.get("revision").getAsLong();
            if (Objects.equals(previous.get(id), revision)) continue;
            if (remaining-- <= 0) return;
            send(player, object); previous.put(id, revision);
        }
    }
    /** 为维度及图修订加外壳，旧维度或迟到旧修订不能复活客户端对象。 */
    private void send(ServerPlayer player, JsonObject object) {
        var envelope = object.deepCopy(); envelope.addProperty("dimension", player.level().dimension().identifier().toString());
        envelope.addProperty("graphRevision", indexed);
        ServerTransport.send(player, new ConfigResponse(new UUID(0,0), new UUID(0,0), "roadWorld", envelope.toString()));
    }
    /** 负坐标必须向下取整后转换区块，不能使用截断整数除法。 */
    private static int chunk(double coordinate) { return ((int)Math.floor(coordinate)) >> 4; }
    /** 将有符号区块坐标无损组合为索引键。 */
    private static long key(int x, int z) { return ((long)x << 32) ^ (z & 0xffffffffL); }
}
