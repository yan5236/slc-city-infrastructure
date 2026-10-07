package top.nanhaiblog.slcatcityfacilities.client;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import top.nanhaiblog.slcatcityfacilities.item.RoadToolItem;
import top.nanhaiblog.slcatcityfacilities.network.ConfigResponse;
import top.nanhaiblog.slcatcityfacilities.roadmarking.*;

/** 客户端按维度缓存只读道路快照；物品预览不会修改服务端业务对象。 */
public final class RoadClient {
    private static final Gson JSON = new Gson();
    private static final Map<UUID, RoadGraph.Point> POINTS = new LinkedHashMap<>();
    private static final Map<UUID, RoadGraph.Segment> SEGMENTS = new LinkedHashMap<>();
    private static final Map<UUID, List<RoadRegionGeometry.Paint>> SYMBOLS = new LinkedHashMap<>();
    private static final Map<UUID,Region> REGIONS=new LinkedHashMap<>();
    private static final Map<UUID,List<RoadVector>> TERRAIN_SEEDS=new HashMap<>();
    private static java.util.function.ToDoubleFunction<RoadVector> following;
    private static List<RoadVector> previewSeeds=List.of();
    /** 文字同步携带定位坐标，端点区块未加载时仍能绘制中间字符。 */
    private record Text(RoadText text,RoadVector anchor,RoadVector direction) {}
    private static final Map<UUID,Text> TEXTS=new LinkedHashMap<>();
    private static final Map<UUID,List<RoadTextMesh.Quad>> FONT_MESHES=new HashMap<>();
    private static final Map<Object,List<RoadTextMesh.Quad>> FONT_FRAMES=new WeakHashMap<>();
    private static Text textPreview;
    private static List<RoadTextMesh.Quad> textPreviewMesh;
    /** 区域快照只保留已验证类型、外框和遮盖用途，不保存任何服务器可写引用。 */
    private record Region(RoadRegion.Kind kind,List<RoadVector> outline,boolean mask,RoadRegion.Parameters parameters,List<RoadVector> axis,List<RoadVector> seeds,List<List<RoadVector>> triangles) {
        /** 收到新区域时一次三角化，后续虚线遮盖复用，不在每个涂料片上重复处理完整轮廓。 */
        Region(RoadRegion.Kind kind,List<RoadVector> outline,boolean mask,RoadRegion.Parameters parameters,List<RoadVector> axis,List<RoadVector> seeds){this(kind,outline,mask,parameters,axis,seeds,RoadPolygon.triangles(outline));}
    }
    private static final Set<UUID> CONNECTED = new HashSet<>();
    private static final Map<UUID, Long> REVISIONS = new HashMap<>();
    private static final Map<UUID, List<PaintQuad>> MESHES = new HashMap<>();
    private static Object world;
    private static List<RoadGraph.Point> draft = List.of();
    private static String draftTool = "";
    private static UUID highlighted;
    private static final Map<UUID,Set<Long>> MESH_CHUNKS=new HashMap<>();
    private static Set<Long> sampled;
    private static final Map<Object,List<PaintQuad>> FRAMES = new WeakHashMap<>();
    private static List<RoadRegionGeometry.Paint> preview=List.of();
    private static List<PaintQuad> previewMesh;
    private static long latestRevision=-1;
    /** 不允许外部实例持有旧世界，所有静态缓存随客户端世界切换清空。 */
    private RoadClient() {}
    /** 世界变化时清理业务快照、墓碑和网格，避免跨服务器同身份数据泄漏。 */
    private static void world() {
        Object current = Minecraft.getInstance().level;
        if (world == current) return;
        world = current; POINTS.clear(); SEGMENTS.clear(); SYMBOLS.clear();REGIONS.clear(); CONNECTED.clear(); REVISIONS.clear(); MESHES.clear(); MESH_CHUNKS.clear(); FRAMES.clear();clearDraft();RoadInput.reset();
        latestRevision=-1;
        TEXTS.clear();FONT_MESHES.clear();FONT_FRAMES.clear();
        TERRAIN_SEEDS.clear();following=null;
    }
    /** 接收只读世界增量与草稿；过期维度和旧对象修订直接丢弃。 */
    public static boolean receive(ConfigResponse response) {
        if (!response.action().equals("roadWorld") && !response.action().equals("roadDraft")) return false;
        world(); var mc = Minecraft.getInstance(); if (mc.level == null) return true;
        var data = JsonParser.parseString(response.data()).getAsJsonObject();
        if (!data.get("dimension").getAsString().equals(mc.level.dimension().identifier().toString())) return true;
        if (response.action().equals("roadDraft")) { draft(response.session(), data); return true; }
        var id = UUID.fromString(data.get("id").getAsString()); long revision = data.get("graphRevision").getAsLong();
        if(revision<latestRevision)return true;
        if(revision>latestRevision) {
            latestRevision=revision;
            REVISIONS.keySet().removeIf(key->!POINTS.containsKey(key)&&!SEGMENTS.containsKey(key)&&!SYMBOLS.containsKey(key)&&!REGIONS.containsKey(key)&&!TEXTS.containsKey(key));
        }
        if(!data.get("kind").getAsString().equals("remove")&&revision==REVISIONS.getOrDefault(id,-1L)
                &&!POINTS.containsKey(id)&&!SEGMENTS.containsKey(id)&&!SYMBOLS.containsKey(id)&&!REGIONS.containsKey(id)&&!TEXTS.containsKey(id))return true;
        if (revision < REVISIONS.getOrDefault(id, -1L)) return true;
        REVISIONS.put(id, revision); MESHES.remove(id);MESH_CHUNKS.remove(id);
        FONT_MESHES.remove(id);
        if(data.has("value")&&data.get("value").isJsonObject()&&data.getAsJsonObject("value").has("terrainSeeds"))TERRAIN_SEEDS.put(id,RoadWireCodec.vertices(data.getAsJsonObject("value").get("terrainSeeds").getAsString()));
        switch (data.get("kind").getAsString()) {
            case "point" -> {
                var value = data.getAsJsonObject("value"); POINTS.put(id, JSON.fromJson(value, RoadGraph.Point.class));
                if (value.get("connected").getAsBoolean()) CONNECTED.add(id); else CONNECTED.remove(id);
            }
            case "segment" -> SEGMENTS.put(id, JSON.fromJson(data.get("value"), RoadGraph.Segment.class));
            case "symbol" -> {
                var value=data.getAsJsonObject("value");var symbol=JSON.fromJson(value.get("symbol"),RoadSymbol.class);
                var a=new RoadGraph.Point(symbol.anchor(),JSON.fromJson(value.get("anchor"),RoadVector.class),0,0);var b=new RoadGraph.Point(symbol.direction(),JSON.fromJson(value.get("direction"),RoadVector.class),0,0);
                SYMBOLS.put(id,symbol.paints(new RoadGraph(new RoadGraph.Snapshot(0,List.of(a,b),List.of()))));
            }
            case "region" -> {var old=REGIONS.get(id);if(old!=null)invalidateMask(old);var value=data.getAsJsonObject("value");REGIONS.put(id,new Region(RoadRegion.Kind.valueOf(value.get("kind").getAsString()),
                    RoadWireCodec.vertices(value.get("outlinePacked").getAsString()),value.get("mask").getAsBoolean(),
                    JSON.fromJson(value.get("parameters"),RoadRegion.Parameters.class),value.getAsJsonArray("axis").asList().stream().map(p->JSON.fromJson(p,RoadVector.class)).toList(),TERRAIN_SEEDS.get(id)));invalidateMask(REGIONS.get(id));}
            case "text" -> {var value=data.getAsJsonObject("value");TEXTS.put(id,new Text(JSON.fromJson(value.get("text"),RoadText.class),
                    JSON.fromJson(value.get("anchor"),RoadVector.class),JSON.fromJson(value.get("direction"),RoadVector.class)));}
            case "remove" -> { POINTS.remove(id); SEGMENTS.remove(id); SYMBOLS.remove(id);TEXTS.remove(id);TERRAIN_SEEDS.remove(id);var region=REGIONS.remove(id);if(region!=null)invalidateMask(region); CONNECTED.remove(id);
                if(!data.get("deleted").getAsBoolean())REVISIONS.remove(id); }
            default -> throw new IllegalArgumentException("Unknown road snapshot kind");
        }
        return true;
    }
    /** 替换当前服务端确认的点序；曲线仅用于临时显示，不自动提交。 */
    public static void draft(UUID token, JsonObject data) {
        RoadWireCodec.inflate(data);
        draft = data.getAsJsonArray("points").asList().stream().map(p -> JSON.fromJson(p, RoadGraph.Point.class)).toList();
        draftTool = data.get("tool").getAsString();
        draftSize = RoadArrows.Size.valueOf(data.get("size").getAsString());
        RoadInput.session(draft.isEmpty() ? null : token);
        draftParameters=data.has("parameters")?JSON.fromJson(data.get("parameters"),RoadRegion.Parameters.class):null;
        previewMesh=null;preview=List.of();
        textPreview=null;textPreviewMesh=null;
        try {
            var points=data.has("objectPoints")?data.getAsJsonArray("objectPoints").asList().stream().map(p->JSON.fromJson(p,RoadGraph.Point.class)).toList():draft;
            var graph=new RoadGraph(new RoadGraph.Snapshot(0,points,List.of()));
            String kind=data.has("objectKind")?data.get("objectKind").getAsString():draftTool;
            previewSeeds=points.stream().map(RoadGraph.Point::terrain).toList();
            if((kind.startsWith("text")||kind.startsWith("arrow_")||kind.startsWith("graphic_"))&&!points.isEmpty())previewSeeds=List.of(points.get(0).terrain());
            if(kind.startsWith("region_")&&RoadRegion.Kind.valueOf(kind.substring(7).toUpperCase(Locale.ROOT)).chevron()) {
                var contour=data.has("objectValue")?JSON.fromJson(data.get("objectValue"),RoadRegion.class).points():points.subList(0,Math.max(0,points.size()-2)).stream().map(RoadGraph.Point::id).toList();
                previewSeeds=points.stream().filter(p->contour.contains(p.id())).map(RoadGraph.Point::terrain).toList();
            }
            if(kind.startsWith("text")&&points.size()>=2) {
                var settings=JSON.fromJson(data.get("textSettings"),RoadText.Settings.class);
                var text=new RoadText(UUID.randomUUID(),points.get(0).id(),points.get(1).id(),data.get("text").getAsString(),settings,RoadText.Kind.valueOf(data.get("textKind").getAsString()),0);
                textPreview=new Text(text,points.get(0).position(),points.get(1).position());
                preview=text.decoration(points.get(0).position(),points.get(1).position());
            } else if((kind.startsWith("arrow_")||kind.startsWith("graphic_"))&&points.size()>=2) {
                var value=data.has("objectValue")?JSON.fromJson(data.get("objectValue"),RoadSymbol.class):null;
                var symbol=new RoadSymbol(UUID.randomUUID(),value==null?points.get(0).id():value.anchor(),value==null?points.get(1).id():value.direction(),
                        kind.startsWith("arrow_")?RoadArrows.Kind.valueOf(kind.substring(6).toUpperCase(Locale.ROOT)):null,draftSize,
                        kind.startsWith("graphic_")?RoadGraphics.Kind.valueOf(kind.substring(8).toUpperCase(Locale.ROOT)):null,data.has("graphicSettings")?JSON.fromJson(data.get("graphicSettings"),RoadGraphics.Settings.class):null,0);
                preview=symbol.paints(graph);
            } else if(kind.startsWith("repeat_")&&points.size()>=2) {
                var repeat=RoadRepeat.Kind.valueOf(kind.substring(7).toUpperCase(Locale.ROOT));var settings=JSON.fromJson(data.get("repeatSettings"),RoadRepeat.Settings.class);var painted=new ArrayList<RoadRegionGeometry.Paint>();
                for(var placement:RoadRepeat.layout(repeat,settings,points.get(0).position(),points.get(1).position())) {
                    var a=new RoadGraph.Point(UUID.randomUUID(),placement.a(),0,0);var b=new RoadGraph.Point(UUID.randomUUID(),placement.b(),0,0);
                    if(placement.style()!=null)painted.addAll(RoadPaint.segment(new RoadGraph.Segment(UUID.randomUUID(),a.id(),b.id(),RoadCurve.line(a.position(),b.position()),placement.style(),0,0)));
                    else {var symbol=new RoadSymbol(UUID.randomUUID(),a.id(),b.id(),null,RoadArrows.Size.THREE,placement.graphic(),RoadGraphics.Settings.defaults(placement.graphic()),0);painted.addAll(symbol.paints(new RoadGraph(new RoadGraph.Snapshot(0,List.of(a,b),List.of()))));}
                }
                preview=List.copyOf(painted);
            } else if(kind.startsWith("region_")&&points.size()>=3) {
                var regionKind=RoadRegion.Kind.valueOf(kind.substring(7).toUpperCase(Locale.ROOT));
                if(regionKind.parking()) {
                    var selected=data.has("objectValue")?JSON.fromJson(data.get("objectValue"),RoadRegion.class).outline(graph):points.stream().map(RoadGraph.Point::position).toList();
                    var settings=JSON.fromJson(data.get("parking"),RoadParking.Settings.class);var painted=new ArrayList<RoadRegionGeometry.Paint>();
                    for(var outline:RoadParking.layout(selected.get(0),selected.get(1),selected.get(data.has("objectValue")?3:2),settings))
                        painted.addAll(RoadRegionGeometry.build(regionKind,outline,draftParameters,List.of()));
                    preview=List.copyOf(painted);
                } else {
                var value=data.has("objectValue")?JSON.fromJson(data.get("objectValue"),RoadRegion.class)
                        :new RoadRegion(UUID.randomUUID(),regionKind,points.stream().map(RoadGraph.Point::id).toList(),0);
                var region=new RoadRegion(value.id(),value.kind(),value.points(),value.axis(),draftParameters,null,value.smooth(),0);
                preview=RoadRegionGeometry.build(region,graph);
                }
            } else if(kind.equals("segment")) {
                var value=JSON.fromJson(data.get("objectValue"),RoadGraph.Segment.class);
                var style=JSON.fromJson(data.get("style"),RoadStyle.class);
                preview=RoadPaint.segment(new RoadGraph.Segment(value.id(),value.from(),value.to(),value.curve(),style,value.phase(),value.revision()));
            }
        }catch(IllegalArgumentException invalid){preview=List.of();}
    }
    /** 显式取消或切换工具只清理临时预览，不删除已建点。 */
    public static void clearDraft() { draft = List.of(); draftTool = ""; highlighted=null;preview=List.of();previewMesh=null;textPreview=null;textPreviewMesh=null;previewSeeds=List.of(); RoadInput.session(null); }
    /** 候选列表悬停或键盘焦点仅改变本地高亮，不选择或修改服务器点。 */
    public static void highlight(UUID id) { highlighted=id; }
    /** 鼠标与显示共用完整立方体选取范围；只读客户端快照不能替代服务端验证。 */
    public static List<RoadGraph.Point> hits() {
        world(); var player = Minecraft.getInstance().player;
        return player == null ? List.of() : RoadPicking.pick(player, POINTS.values());
    }
    /** 遮盖区域变化只释放覆盖区块内的纵向线缓存；无关区域和道路继续复用，不全量重建。 */
    private static void invalidateMask(Region region) {
        if(!region.mask)return;double minX=region.outline.stream().mapToDouble(RoadVector::x).min().orElseThrow(),maxX=region.outline.stream().mapToDouble(RoadVector::x).max().orElseThrow();
        double minZ=region.outline.stream().mapToDouble(RoadVector::z).min().orElseThrow(),maxZ=region.outline.stream().mapToDouble(RoadVector::z).max().orElseThrow();
        for(var entry:MESH_CHUNKS.entrySet())if(SEGMENTS.containsKey(entry.getKey())&&entry.getValue().stream().anyMatch(key->{int x=(int)(key>>32),z=(int)(long)key;return x>=((int)Math.floor(minX)>>4)-1&&x<=((int)Math.floor(maxX)>>4)+1&&z>=((int)Math.floor(minZ)>>4)-1&&z<=((int)Math.floor(maxZ)>>4)+1;}))MESHES.remove(entry.getKey());
    }
    /** 提交实际世界坐标网格；端点是否加载不影响已同步的中间曲线绘制。 */
    public static void extract(Object frame, Vec3 camera) {
        world(); var mc = Minecraft.getInstance(); if (mc.level == null || mc.player == null) return;
        if (!draftTool.isEmpty() && !top.nanhaiblog.slcatcityfacilities.network.RoadNetworking.tool(mc.player).equals(draftTool)) {
            RoadInput.cancel(); clearDraft();
        }
        var output = new ArrayList<PaintQuad>();
        for (var entry : SEGMENTS.entrySet()) {
            var mesh = cached(entry.getKey(), () -> mesh(entry.getValue()));
            for (var quad : mesh) output.add(quad);
        }
        for(var entry:SYMBOLS.entrySet())output.addAll(cached(entry.getKey(),()->symbolMesh(entry.getValue())));
        for(var entry:REGIONS.entrySet())output.addAll(cached(entry.getKey(),()->regionMesh(entry.getValue())));
        for(var entry:TEXTS.entrySet())if(entry.getValue().text.kind()==RoadText.Kind.SPEED_SIGN)output.addAll(cached(entry.getKey(),()->symbolMesh(entry.getValue().text.decoration(entry.getValue().anchor,entry.getValue().direction))));
        boolean show = mc.player.getMainHandItem().getItem() instanceof RoadToolItem || mc.player.getOffhandItem().getItem() instanceof RoadToolItem
                || mc.player.getMainHandItem().is(top.nanhaiblog.slcatcityfacilities.registry.TrafficItems.CONFIGURATION_WRENCH.get())
                || mc.player.getOffhandItem().is(top.nanhaiblog.slcatcityfacilities.registry.TrafficItems.CONFIGURATION_WRENCH.get());
        var hovered = show ? hits().stream().map(RoadGraph.Point::id).toList() : List.<UUID>of();
        for (var point : POINTS.values()) if (show || !CONNECTED.contains(point.id())) {
            var p = point.position(); if (p.distance(new RoadVector(camera.x, camera.y, camera.z)) > 64) continue;
            boolean selected = draft.stream().anyMatch(d -> d.id().equals(point.id()));
            marker(output, point, highlighted!=null ? highlighted.equals(point.id()) ? 0x49e5a0 : 0xff982e
                    : selected || hovered.contains(point.id()) ? 0x49e5a0 : 0xff982e);
        }
        if(previewMesh==null) {
            var mesh=new ArrayList<PaintQuad>();
            following=follower(previewSeeds);try{for(var paint:preview)surfaceMesh(mesh,paint.vertices(),0x69daca);}finally{following=null;}
            previewMesh=List.copyOf(mesh);
        }
        output.addAll(previewMesh);
        FRAMES.put(frame,List.copyOf(output));
        var fonts=new ArrayList<RoadTextMesh.Quad>();
        for(var entry:TEXTS.entrySet())fonts.addAll(textMesh(entry.getKey(),entry.getValue()));
        if(textPreview!=null) {
            if(textPreviewMesh==null){following=follower(previewSeeds);try{textPreviewMesh=RoadTextMesh.build(textPreview.text,textPreview.anchor,textPreview.direction,p->surface(p.x(),p.y(),p.z()));}finally{following=null;}}
            fonts.addAll(textPreviewMesh);
        }
        FONT_FRAMES.put(frame,List.copyOf(fonts));
    }
    /** 用十二条细边绘制完整一米立方体，保留内部路面可见性；与选取盒完全相同且不添加碰撞。 */
    private static void marker(List<PaintQuad> output, RoadGraph.Point point, int color) {
        var box = RoadPicking.box(point); double w=.025;
        double[] xs={box.minX+w,box.maxX-w}, ys={box.minY+.002,box.maxY}, zs={box.minZ+w,box.maxZ-w};
        for(double y:ys) {
            for(double z:zs) output.add(new PaintQuad(new RoadVector(xs[0],y,z-w),new RoadVector(xs[1],y,z-w),new RoadVector(xs[1],y,z+w),new RoadVector(xs[0],y,z+w),color));
            for(double x:xs) output.add(new PaintQuad(new RoadVector(x-w,y,zs[0]),new RoadVector(x+w,y,zs[0]),new RoadVector(x+w,y,zs[1]),new RoadVector(x-w,y,zs[1]),color));
        }
        for(double x:xs) for(double z:zs) {
            output.add(new PaintQuad(new RoadVector(x-w,ys[0],z),new RoadVector(x+w,ys[0],z),new RoadVector(x+w,ys[1],z),new RoadVector(x-w,ys[1],z),color));
            output.add(new PaintQuad(new RoadVector(x,ys[0],z-w),new RoadVector(x,ys[0],z+w),new RoadVector(x,ys[1],z+w),new RoadVector(x,ys[1],z-w),color));
        }
    }
    /** 只消费对应提取帧的不可变顶点，不在现代绘制阶段查询玩家、路面或业务快照。 */
    public static void render(Object frame, PoseStack poses, MultiBufferSource.BufferSource buffers, Vec3 camera) {
        var quads=FRAMES.getOrDefault(frame,List.of());var fonts=FONT_FRAMES.getOrDefault(frame,List.of());if(quads.isEmpty()&&fonts.isEmpty())return;
        poses.pushPose();
        var type=SignalDigitRenderType.forTexture(top.nanhaiblog.slcatcityfacilities.compat.Ids.of("slcatcityfacilities","textures/item/road_paint.png"));
        var vertices=buffers.getBuffer(type);
        for(var quad:quads)draw(vertices,poses,quad,camera);
        buffers.endBatch(type);poses.popPose();
        RoadTextMesh.render(fonts,poses,buffers,camera);
    }
    /** 旧目标没有独立提取事件，使用当前姿态作为本次同步绘制的帧身份。 */
    public static void renderLegacy(PoseStack poses, MultiBufferSource.BufferSource buffers, Vec3 camera) {
        extract(poses,camera);render(poses,poses,buffers,camera);FRAMES.remove(poses);FONT_FRAMES.remove(poses);
    }
    /** 记录实际查询过的区块，连缺失区块也纳入依赖，补路或重新加载能够恢复显示。 */
    private static List<PaintQuad> cached(UUID id, java.util.function.Supplier<List<PaintQuad>> build) {
        var result=MESHES.get(id);if(result!=null)return result;
        sampled=new HashSet<>();following=follower(TERRAIN_SEEDS.getOrDefault(id,List.of()));
        try {result=build.get();MESHES.put(id,result);dependencies(id);return result;}
        finally {sampled=null;following=null;}
    }
    /** 文字按对象和原生地形依赖缓存，逐帧只复用实际图集顶点；资源更新时统一释放。 */
    private static List<RoadTextMesh.Quad> textMesh(UUID id,Text text) {
        var result=FONT_MESHES.get(id);if(result!=null)return result;sampled=new HashSet<>();following=follower(TERRAIN_SEEDS.getOrDefault(id,List.of()));
        try {result=RoadTextMesh.build(text.text,text.anchor,text.direction,p->surface(p.x(),p.y(),p.z()));FONT_MESHES.put(id,result);dependencies(id);return result;}
        finally{sampled=null;following=null;}
    }
    /** 同一文字的底图与字形依赖取并集，边框跨区块时不能被较小数字网格覆盖失效范围。 */
    private static void dependencies(UUID id){var chunks=new HashSet<>(MESH_CHUNKS.getOrDefault(id,Set.of()));chunks.addAll(sampled);MESH_CHUNKS.put(id,Set.copyOf(chunks));}
    /** 原生资源重载后释放图集引用与全部提取帧，只保留服务器只读对象和草稿定义。 */
    public static void reloadResources() {MESHES.clear();FONT_MESHES.clear();MESH_CHUNKS.clear();FRAMES.clear();FONT_FRAMES.clear();previewMesh=null;textPreviewMesh=null;}
    /** 原生地表或区块事件只删除相关缓存，未受影响道路的网格继续复用。 */
    public static void invalidate(int chunkX,int chunkZ) {
        previewMesh=null;
        textPreviewMesh=null;
        long key=((long)chunkX<<32)^(chunkZ&0xffffffffL);
        for(var entry:MESH_CHUNKS.entrySet())if(entry.getValue().contains(key)){MESHES.remove(entry.getKey());FONT_MESHES.remove(entry.getKey());}
    }
    /** 以稳定弧长采样展开线带并贴合原道路层；无支撑位置不绘制，不向桥下无限投射。 */
    private static List<PaintQuad> mesh(RoadGraph.Segment segment) {
        var result=new ArrayList<PaintQuad>();
        Map<Region,java.util.function.ToDoubleFunction<RoadVector>> masks=new IdentityHashMap<>();
        for(var paint:RoadPaint.segment(segment)) {
            List<List<RoadVector>> pieces=List.of(paint.vertices());
            if(segment.style().lane()) for(var region:REGIONS.values()) if(region.mask&&sameLayer(paint.vertices(),region,masks)) {
                var next=new ArrayList<List<RoadVector>>();
                for(var piece:pieces) next.addAll(RoadPaint.subtractTriangles(piece,region.triangles));pieces=next;
            }
            for(var piece:pieces) surfaceMesh(result,piece,paint.color());
        }
        return List.copyOf(result);
    }
    /** 遮盖先比较平面包围范围和实际支撑层，半砖替换仍同层，桥下的独立支撑不受影响。 */
    private static boolean sameLayer(List<RoadVector> paint,Region definition,Map<Region,java.util.function.ToDoubleFunction<RoadVector>> masks) {
        var region=definition.outline;
        double x=paint.stream().mapToDouble(RoadVector::x).average().orElseThrow(),z=paint.stream().mapToDouble(RoadVector::z).average().orElseThrow();
        double minX=region.stream().mapToDouble(RoadVector::x).min().orElseThrow(),maxX=region.stream().mapToDouble(RoadVector::x).max().orElseThrow();
        double minZ=region.stream().mapToDouble(RoadVector::z).min().orElseThrow(),maxZ=region.stream().mapToDouble(RoadVector::z).max().orElseThrow();
        double radius=paint.stream().mapToDouble(p->Math.hypot(p.x()-x,p.z()-z)).max().orElseThrow();
        if(x+radius<minX||x-radius>maxX||z+radius<minZ||z-radius>maxZ) return false;
        double a=surface(x,RoadPlane.height(RoadPolygon.triangles(paint),x,z),z),b=masks.computeIfAbsent(definition,r->follower(r.seeds)).applyAsDouble(new RoadVector(x,RoadPlane.height(definition.triangles,x,z),z));
        return Double.isFinite(a)&&Double.isFinite(b)&&Math.abs(a-b)<1e-7;
    }
    private static RoadArrows.Size draftSize=RoadArrows.Size.THREE;
    private static RoadRegion.Parameters draftParameters;
    /** 将区域中各个已裁切图案映射到表面，网格颜色来自领域目录。 */
    private static List<PaintQuad> regionMesh(Region region) {
        var result=new ArrayList<PaintQuad>();
        for(var paint:RoadRegionGeometry.build(region.kind,region.outline,region.parameters,region.axis))surfaceMesh(result,paint.vertices(),paint.color());
        return List.copyOf(result);
    }
    /** 标准轮廓先凹形三角化，再按原生半格碰撞边界裁切，不以跨台阶的斜平面替代贴合。 */
    private static List<PaintQuad> symbolMesh(List<RoadRegionGeometry.Paint> paints) {
        var result=new ArrayList<PaintQuad>();
        for(var paint:paints) surfaceMesh(result,paint.vertices(),paint.color());
        return List.copyOf(result);
    }
    /** 将凸片精确切到半格表面边界，包含台阶立面；凸多边形扇形提交不再次进行全轮廓三角化。 */
    private static void surfaceMesh(List<PaintQuad> out,List<RoadVector> polygon,int color) {
        for(var face:RoadSurface.map(polygon,p->surface(p.x(),p.y(),p.z()),(upper,lower)->RoadGround.canWrap(Minecraft.getInstance().level,upper,lower))) {
            var v=face.vertices();
            for(int i=1;i+1<v.size();i++)out.add(new PaintQuad(v.get(0),v.get(i),v.get(i+1),v.get(i+1),color));
        }
        if(out.size()>262144)throw new IllegalArgumentException("Road mesh budget exceeded");
    }
    /** 查询参考层附近的原生碰撞顶面；半格替换及相邻阶梯可跟随，不查询基准以下的道路。 */
    private static double surface(double x, double reference, double z) {
        var level = Minecraft.getInstance().level; if (level == null) return Double.NaN;
        var pos = BlockPos.containing(x,reference-.5,z);
        if(sampled!=null)sampled.add(((long)(pos.getX()>>4)<<32)^((pos.getZ()>>4)&0xffffffffL));
        var point=new RoadVector(x,reference,z);return following==null?RoadGround.height(level,point):following.applyAsDouble(point);
    }
    /** 新建单对象连续表面跟踪并记录依赖；对象缓存完成后释放，采样高度不跨帧保存。 */
    private static java.util.function.ToDoubleFunction<RoadVector> follower(List<RoadVector> seeds){return RoadGround.follow(Minecraft.getInstance().level,seeds,p->{if(sampled!=null)sampled.add(((long)((int)Math.floor(p.x())>>4)<<32)^(((int)Math.floor(p.z())>>4)&0xffffffffL));});}
    /** 固定四边形缓存，颜色不依赖工具名称或路面材质。 */
    private record PaintQuad(RoadVector a, RoadVector b, RoadVector c, RoadVector d, int color) {}
    /** 使用现有跨版本实体顶点格式绘制双面薄层，无实体碰撞或方块厚度。 */
    private static void draw(VertexConsumer out, PoseStack poses, PaintQuad quad, Vec3 camera) {
        vertex(out,poses,quad.a,quad.color,0,0,camera); vertex(out,poses,quad.b,quad.color,1,0,camera);
        vertex(out,poses,quad.c,quad.color,1,1,camera); vertex(out,poses,quad.d,quad.color,0,1,camera);
    }
    /** 双精度减去相机位置后才转为 GPU 浮点，避免远离原点时丢失毫米防闪烁偏移。 */
    private static void vertex(VertexConsumer out, PoseStack poses, RoadVector p, int color, float u, float v, Vec3 camera) {
        //? if >=1.21.1 {
        out.addVertex(poses.last().pose(), (float)(p.x()-camera.x), (float)(p.y()-camera.y), (float)(p.z()-camera.z)).setColor(0xff000000|color)
                .setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x00f000f0).setNormal(poses.last(),0,1,0);
        //?} else {
        /*out.vertex(poses.last().pose(), (float)(p.x()-camera.x), (float)(p.y()-camera.y), (float)(p.z()-camera.z)).color(0xff000000|color)
                .uv(u,v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0x00f000f0).normal(poses.last().normal(),0,1,0).endVertex();
        *///?}
    }
}
