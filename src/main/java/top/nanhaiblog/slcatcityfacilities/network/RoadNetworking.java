package top.nanhaiblog.slcatcityfacilities.network;
//? if fabric {
/*import top.nanhaiblog.slcatcityfacilities.platform.fabric.network.ServerTransport;
*///?} else {
import top.nanhaiblog.slcatcityfacilities.platform.neoforge.network.ServerTransport;
//?}

import com.google.gson.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import top.nanhaiblog.slcatcityfacilities.control.ControlAccess;
import top.nanhaiblog.slcatcityfacilities.item.RoadToolItem;
import top.nanhaiblog.slcatcityfacilities.roadmarking.*;

/** 道路虚拟点编辑使用既有令牌、预算和去重协议，不伪造设备方块实体。 */
public final class RoadNetworking {
    private static final Gson JSON = new Gson();
    /** 业务入口不保存跨服务器静态玩家状态。 */
    private RoadNetworking() {}
    /** 工具身份取实际主手，扳手在命中道路点时进入对象编辑，不改变设施配置入口。 */
    public static String tool(net.minecraft.world.entity.player.Player player) {
        if(player.getMainHandItem().getItem() instanceof RoadToolItem held)return held.tool;
        return player.getMainHandItem().is(top.nanhaiblog.slcatcityfacilities.registry.TrafficItems.CONFIGURATION_WRENCH.get())?"editor":"";
    }
    /** 世界输入不自报点身份；先核验工具，再沿用现有会话预算、去重和服务端射线。 */
    public static ConfigSessions.Session pickSession(ServerPlayer player) {
        String tool=tool(player);
        if (tool.isEmpty() || player.isSpectator() || !player.mayBuild()) throw denied();
        var sessions = ConfigSessions.get(player); var session = sessions.road(player);
        if (session == null) {
            session = sessions.open(player, player.blockPosition(), tool);
            session.mode = "road"; session.road = new RoadDraft(tool);
        }
        return session;
    }
    /** 左键删除单点及直接引用对象；先检查全部受影响几何范围，任何拒绝均不修改图。 */
    private static void removePoint(ServerPlayer player, RoadGraph graph, RoadGraph.Point point) {
        var state = graph.snapshot();
        for (var segment : state.segments()) if (segment.from().equals(point.id()) || segment.to().equals(point.id()))
            checkSegment(player,segment);
        for (var symbol : state.symbols()) if (symbol.anchor().equals(point.id()) || symbol.direction().equals(point.id())) checkArea(player,symbol.outline(graph));
        for (var region : state.regions()) if (region.refs().contains(point.id())) checkArea(player,region.outline(graph));
        for(var text:state.texts())if(text.anchor().equals(point.id())||text.direction().equals(point.id()))checkArea(player,text.outline(graph));
        graph.removePoint(point.id(), graph.revisions(graph.neighbours(point.id())), p -> ControlAccess.allowed(player,BlockPos.of(p.support()),false));
    }
    /** 消费服务端候选：标记道具右键原子推拉，连接器即时点选；强拆限定拆除器，失败不提交几何。 */
    private static void picked(ServerPlayer player, ConfigSessions.Session session, RoadGraph graph, RoadGraph.Point point, boolean attack) {
        if (!ControlAccess.allowed(player, BlockPos.of(point.support()), false)) throw denied();
        if (attack) {
            if (!session.road.tool.equals("remover")) throw denied();
            removePoint(player,graph,point); session.road.path.clear(); session.road.expected.clear();
        } else if (session.road.tool.equals("marker")) {
            var delta = RoadPicking.nudge(player,point,session.road.pulling);
            var position = point.position().add(delta.x(),delta.y(),delta.z());
            var surface=RoadGround.surface(player.level(),position);
            var support = surface==null?BlockPos.containing(position.x(),BlockPos.of(point.support()).getY(),position.z()):surface.support();
            var previous=RoadGround.surface(player.level(),point.position());
            double oldHeight=point.surfaceHeight()==null?(previous==null?point.position().y():previous.height()):point.surfaceHeight();
            double height=surface==null?oldHeight:surface.height();
            double offset=point.display().y()+delta.y()-height;
            var prepared = new RoadGraph(graph.snapshot());
            var expected = graph.revisions(graph.neighbours(point.id()));
            java.util.function.Predicate<RoadGraph.Point> allowed = p -> ControlAccess.allowed(player,BlockPos.of(p.support()),false);
            prepared.movePoint(point.id(),position,support.asLong(),height,offset,expected,allowed);
            checkMovement(player,graph,prepared);
            graph.movePoint(point.id(),position,support.asLong(),height,offset,expected,allowed);
        } else {
            if(session.road.tool.equals("editor")&&session.road.contourPick>=0) {
                var draft=session.road;var refs=new ArrayList<>(draft.contour);refs.add(draft.contourPick+1,point.id());
                var region=graph.snapshot().regions().stream().filter(r->r.id().equals(draft.object)).findFirst().orElseThrow(RoadNetworking::geometry);
                new RoadRegion(region.id(),region.kind(),refs,draft.axis,draft.regionParameters,null,draft.smooth,region.revision()).outline(graph);
                draft.contour=List.copyOf(refs);draft.expected.putIfAbsent(point.id(),point.revision());draft.contourPick=-1;
                session.road.candidates=List.of();session.road.candidateRevisions=Map.of();return;
            }
            select(player,session,graph,point);
            if ((session.road.tool.equals("remover")||session.road.tool.equals("editor")) && session.road.path.size()==2)
                for (var candidate : removable(graph,session.road.path)) for (var id : candidate.points())
                    session.road.expected.putIfAbsent(id,graph.point(id).revision());
        }
        session.road.candidates = List.of();
        session.road.candidateRevisions = Map.of();
    }
    /** 核验主手、权限与射线；新点吸附方格中心并采样该处原生顶面，同中心不重复创建。线段第二点立即提交。 */
    public static void use(ServerPlayer player, UseOnContext context, String tool) {
        try {
            if (!(player.getMainHandItem().getItem() instanceof RoadToolItem held) || !held.tool.equals(tool)
                    || !ControlAccess.allowed(player, context.getClickedPos(), true)) throw denied();
            var hit = player.pick(6, 1, false);
            if (!(hit instanceof BlockHitResult block) || !block.getBlockPos().equals(context.getClickedPos())
                    || hit.getLocation().distanceTo(context.getClickLocation()) > .25) throw denied();
            var graph = RoadStorage.get((ServerLevel) player.level()).graph();
            if (tool.equals("marker")) {
                if (context.getClickedFace() != Direction.UP) throw geometry();
                if(player.isShiftKeyDown()) {
                    insert(player,graph,context); return;
                }
                var support = context.getClickedPos();
                var center = new RoadVector(support.getX()+.5,context.getClickLocation().y,support.getZ()+.5);
                double height=RoadGround.top(player.level().getBlockState(support),player.level(),support,center);if(!Double.isFinite(height))throw geometry();
                var position = new RoadVector(center.x(),height,center.z());
                if (graph.snapshot().points().stream().anyMatch(p -> p.position().equals(position))) return;
                graph.addPoint(position, support.asLong());
                message(player, "road_point_created"); return;
            }
            var sessions = ConfigSessions.get(player); var session = sessions.road(player);
            if (session == null) {
                session = sessions.open(player, context.getClickedPos(), tool); session.mode = "road"; session.road = new RoadDraft(tool);
            }
            if (player.isShiftKeyDown()) {
                ServerTransport.send(player, new ConfigResponse(session.token, new UUID(0, 0), "open", snapshot(session, graph))); return;
            }
            var candidates = RoadPicking.pick(player,graph.snapshot().points());
            if (candidates.size() != 1) { message(player, candidates.isEmpty() ? "road_no_point" : "road_ambiguous"); return; }
            var point = candidates.get(0);
            if (!ControlAccess.allowed(player, BlockPos.of(point.support()), true)) throw denied();
            select(player, session, graph, point);
            if (tool.equals("remover") && session.road.path.size() == 2) {
                for (var candidate : removable(graph, session.road.path)) for (var id : candidate.points())
                    session.road.expected.putIfAbsent(id, graph.point(id).revision());
            }
            ServerTransport.send(player, new ConfigResponse(session.token, new UUID(0, 0), "roadDraft", snapshot(session, graph)));
            player.displayClientMessage(Component.translatable("message.slcatcityfacilities.road_selected", session.road.path.size()), true);
        } catch (IllegalArgumentException invalid) {
            player.displayClientMessage(Component.translatable(invalid.getMessage()), true);
        }
    }
    /** 潜行标记道具点击路面时按服务端命中查找唯一曲线，在其精确参数处分割；交叉歧义不自动连接。
     * 仅允许距离点击 20 厘米内、同参考层且非端点的曲线，旧曲线与虚线位置保持不变。
     */
    private static void insert(ServerPlayer player,RoadGraph graph,UseOnContext context) {
        var hit=context.getClickLocation(); var click=new RoadVector(hit.x,hit.y,hit.z);
        var candidates=new LinkedHashMap<RoadGraph.Segment,Double>();
        for(var segment:graph.snapshot().segments()) {
            double t=segment.curve().nearest(click); var p=segment.curve().at(t);
            if(t>.001&&t<.999&&p.distance(click)<=.2&&Math.abs(p.y()-click.y())<=.51) candidates.put(segment,t);
        }
        if(candidates.size()!=1) throw geometry();
        var chosen=candidates.entrySet().iterator().next(); var segment=chosen.getKey();
        for(var p:segment.curve().samples()) if(!ControlAccess.allowed(player,BlockPos.containing(p.x(),p.y()-.001,p.z()),false)) throw denied();
        graph.insert(segment.id(),chosen.getValue(),context.getClickedPos().asLong(),click.y(),graph.revisions(List.of(segment.from(),segment.to())),
                p->ControlAccess.allowed(player,BlockPos.of(p.support()),false));
        message(player,"road_point_inserted");
    }
    /** 提交推拉前检查新旧受影响段、图形及区域的完整覆盖范围；任一权限拒绝不改原图。 */
    static void checkMovement(ServerPlayer player,RoadGraph before,RoadGraph after) {
        for(var graph:List.of(before,after)) {
            for(var segment:graph.snapshot().segments()) if(!Objects.equals(before.segment(segment.id()),after.segment(segment.id())))
                checkSegment(player,segment);
            for(var symbol:graph.snapshot().symbols())
                if(!before.point(symbol.anchor()).equals(after.point(symbol.anchor())) || !before.point(symbol.direction()).equals(after.point(symbol.direction())))
                    checkArea(player,symbol.outline(graph));
            for(var region:graph.snapshot().regions())
                if(region.refs().stream().anyMatch(id -> !before.point(id).equals(after.point(id)))) checkArea(player,region.outline(graph));
            for(var text:graph.snapshot().texts())if(!before.point(text.anchor()).equals(after.point(text.anchor()))||!before.point(text.direction()).equals(after.point(text.direction())))checkArea(player,text.outline(graph));
        }
    }
    /** 记录合法点选；线段仅暂存起点，第二点失败撤回本次选择，成功保留新起点及最新修订。 */
    private static void select(ServerPlayer player, ConfigSessions.Session session, RoadGraph graph, RoadGraph.Point point) {
        var draft = session.road;
        draft.select(point); session.touched = ConfigSessions.now(player);
        if (RoadStyles.ALL.containsKey(draft.tool) && draft.path.size() == 2) {
            var request = new JsonObject(); request.addProperty("op", "commit");
            try { execute(player, session, "road", request); }
            catch (IllegalArgumentException invalid) { draft.undo(); throw invalid; }
            draft.select(graph.point(point.id()));
        }
    }
    /** 虚拟点会话只检查维度、玩家与原工具；每次实际点选及提交另核验目标权限。 */
    public static boolean valid(ServerPlayer player, ConfigSessions.Session session) {
        return session.road != null && !player.isSpectator() && player.mayBuild()
                && player.level().dimension().identifier().toString().equals(session.dimension)
                && tool(player).equals(session.road.tool);
    }
    /** 处理设置页的撤回、取消及确认，提交只使用服务端已记录的点和修订。 */
    public static JsonObject execute(ServerPlayer player, ConfigSessions.Session session, String action, JsonObject data) {
        var graph = RoadStorage.get((ServerLevel) player.level()).graph();
        if (action.equals("roadPick")) {
            boolean attack = data.get("attack").getAsBoolean();
            if (attack && !session.road.tool.equals("remover")) throw denied();
            var hits = RoadPicking.pick(player,graph.snapshot().points());
            if (hits.isEmpty() || hits.size()>128) throw geometry();
            session.road.pulling = player.isShiftKeyDown();
            if (hits.size()==1) picked(player,session,graph,hits.get(0),attack);
            else {
                session.road.candidates = hits.stream().map(RoadGraph.Point::id).toList(); session.road.attack = attack;
                session.road.candidateRevisions = graph.revisions(session.road.candidates);
            }
            return JsonParser.parseString(snapshot(session,graph)).getAsJsonObject();
        }
        if (action.equals("refresh")) return JsonParser.parseString(snapshot(session, graph)).getAsJsonObject();
        if (action.equals("abort")) { session.road.path.clear(); session.road.expected.clear(); session.road.object=null;session.road.contourPick=-1; session.road.candidates=List.of(); session.road.candidateRevisions=Map.of(); return new JsonObject(); }
        if (!action.equals("road")) throw geometry();
        var draft = session.road;
        switch (data.get("op").getAsString()) {
            case "choose" -> {
                UUID id = UUID.fromString(data.get("point").getAsString());
                if (!draft.candidates.contains(id)) throw geometry();
                var point = RoadPicking.pick(player,graph.snapshot().points()).stream().filter(p -> p.id().equals(id)).findFirst().orElseThrow(RoadNetworking::geometry);
                if (!Objects.equals(draft.candidateRevisions.get(id),point.revision())) throw new IllegalArgumentException("error.slcatcityfacilities.config_changed");
                picked(player,session,graph,point,draft.attack);
            }
            case "undo" -> draft.undo();
            case "contour_pick" -> {
                var region=graph.snapshot().regions().stream().filter(r->r.id().equals(draft.object)).findFirst().orElseThrow(RoadNetworking::geometry);
                int index=data.get("index").getAsBigDecimal().intValueExact();
                if(!draft.tool.equals("editor")||!region.kind().contour()||index<0||index>=draft.contour.size())throw geometry();
                draft.contourPick=index;
            }
            case "contour" -> {
                var region=graph.snapshot().regions().stream().filter(r->r.id().equals(draft.object)).findFirst().orElseThrow(RoadNetworking::geometry);
                int index=data.get("index").getAsBigDecimal().intValueExact();
                if(!draft.tool.equals("editor")||!region.kind().contour()||index<0||index>=draft.contour.size())throw geometry();
                var refs=new ArrayList<>(draft.contour);var smooth=new HashSet<>(draft.smooth);var id=refs.get(index);
                switch(data.get("change").getAsString()) {
                    case "remove" -> {refs.remove(index);smooth.remove(id);}
                    case "smooth" -> {if(!smooth.add(id))smooth.remove(id);}
                    case "back" -> Collections.swap(refs,index,(index+refs.size()-1)%refs.size());
                    case "forward" -> Collections.swap(refs,index,(index+1)%refs.size());
                    default -> throw geometry();
                }
                new RoadRegion(region.id(),region.kind(),refs,draft.axis,draft.regionParameters,null,smooth,region.revision()).outline(graph);
                draft.contour=List.copyOf(refs);draft.smooth=Set.copyOf(smooth);
            }
            case "size" -> draft.arrowSize = RoadArrows.Size.valueOf(data.get("size").getAsString());
            case "graphic" -> {
                var settings=RoadOptions.graphic(data.getAsJsonObject("settings"));
                var kind=draft.object==null?RoadGraphics.Kind.valueOf(draft.tool.substring(8).toUpperCase(Locale.ROOT)):graph.snapshot().symbols().stream().filter(s->s.id().equals(draft.object)).findFirst().orElseThrow(RoadNetworking::geometry).graphic();
                settings.validate(kind);draft.graphicSettings=settings;
            }
            case "repeat" -> {var settings=RoadOptions.repeat(data.getAsJsonObject("settings"));settings.validate(RoadRepeat.Kind.valueOf(draft.tool.substring(7).toUpperCase(Locale.ROOT)));draft.repeatSettings=settings;}
            case "parameters" -> {
                var parameters=RoadOptions.region(data.getAsJsonObject("parameters"));
                RoadRegion.Kind kind=draft.object==null?RoadRegion.Kind.valueOf(draft.tool.substring(7).toUpperCase(Locale.ROOT))
                        :graph.snapshot().regions().stream().filter(r->r.id().equals(draft.object)).findFirst().orElseThrow(RoadNetworking::geometry).kind();
                parameters.validate(kind);
                var parking=kind.parking()?new RoadParking.Settings(draft.parking.width(),draft.parking.length(),draft.parking.angle(),draft.parking.count(),parameters.custom()):draft.parking;
                draft.regionParameters=parameters;draft.parking=parking;
            }
            case "parking" -> {
                var parking=RoadOptions.parking(data.getAsJsonObject("parking"));draft.parking=parking;
                if(parking.custom()&&draft.regionParameters!=null)draft.regionParameters=new RoadRegion.Parameters(draft.regionParameters.width(),draft.regionParameters.gap(),draft.regionParameters.border(),true);
            }
            case "text" -> {
                String content=data.get("text").getAsString();var settings=RoadOptions.textSettings(data.getAsJsonObject("settings"));
                if(draft.tool.startsWith("text_speed")&&!content.matches("[1-9][0-9]{0,2}"))throw geometry();
                new RoadText(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),content,settings,draft.textKind,0);draft.text=content;draft.textSettings=settings;
            }
            case "object" -> {
                if(!draft.tool.equals("editor"))throw denied();
                var candidate=removable(graph,draft.path).stream().filter(c->c.id().toString().equals(data.get("object").getAsString())).findFirst().orElseThrow(RoadNetworking::geometry);
                draft.object=candidate.id();
                draft.style=null;draft.regionParameters=null;
                graph.snapshot().regions().stream().filter(r->r.id().equals(draft.object)).findFirst().ifPresent(r->{
                    draft.regionParameters=r.parameters();draft.contour=r.points();draft.axis=r.axis();draft.smooth=r.smooth();draft.contourPick=-1;if(r.kind().parking())draft.parking=RoadParking.measure(r,graph);
                });
                graph.snapshot().symbols().stream().filter(s->s.id().equals(draft.object)).findFirst().ifPresent(s->{draft.arrowSize=s.size();draft.graphicSettings=s.settings();});
                graph.snapshot().texts().stream().filter(t->t.id().equals(draft.object)).findFirst().ifPresent(t->{draft.text=t.content();draft.textSettings=t.settings();draft.textKind=t.kind();});
                if(graph.segment(draft.object)!=null)draft.style=graph.segment(draft.object).style();
            }
            case "style" -> {
                if(draft.style==null)throw geometry();
                int width=data.get("width").getAsBigDecimal().intValueExact(),dash=data.get("dash").getAsBigDecimal().intValueExact();double gap=data.get("gap").getAsDouble();
                var bands=draft.style.bands().stream().map(b->new RoadStyle.Band(width,b.offset()==0?0:(int)Math.round(Math.signum(b.offset())*(Math.abs(b.offset())+(width-b.width())/2.0)),b.dash()==0?0:dash,b.dash()==0?0:gap,b.rgb())).toList();
                if(!bands.equals(draft.style.bands()))draft.style=new RoadStyle(draft.style.id().startsWith("custom_")?draft.style.id():"custom_"+draft.style.id(),bands,draft.style.lane(),"自定义规格 / Custom specification");
            }
            case "commit" -> {
                if(draft.tool.equals("editor")) {
                    RoadObjectEditing.commit(player,graph,draft);
                } else if (draft.tool.equals("remover")) {
                    if (draft.path.size() != 2) throw geometry();
                    var candidates = removable(graph, draft.path);
                    var chosen = data.has("object") ? candidates.stream().filter(c -> c.id().toString().equals(data.get("object").getAsString())).findFirst().orElseThrow(RoadNetworking::geometry)
                            : candidates.size() == 1 ? candidates.get(0) : null;
                    if (chosen == null) throw geometry();
                    java.util.function.Predicate<RoadGraph.Point> allowed = p -> ControlAccess.allowed(player, BlockPos.of(p.support()), false);
                    if (chosen.kind().equals("segment")) {
                        var segment = graph.segment(chosen.id());
                        checkSegment(player,segment);
                        graph.removeSegment(draft.path.get(0), draft.path.get(1), draft.expected, allowed);
                    } else if (chosen.kind().startsWith("arrow_")||chosen.kind().startsWith("graphic_")) {
                        var symbol = graph.snapshot().symbols().stream().filter(s -> s.id().equals(chosen.id())).findFirst().orElseThrow(RoadNetworking::geometry);
                        checkArea(player, symbol.outline(graph)); graph.removeSymbol(chosen.id(), draft.expected, allowed);
                    } else if(chosen.kind().equals("text")) {
                        var text=graph.snapshot().texts().stream().filter(t->t.id().equals(chosen.id())).findFirst().orElseThrow(RoadNetworking::geometry);
                        checkArea(player,text.outline(graph));graph.removeText(chosen.id(),draft.expected,allowed);
                    } else {
                        var region = graph.snapshot().regions().stream().filter(r -> r.id().equals(chosen.id())).findFirst().orElseThrow(RoadNetworking::geometry);
                        checkArea(player, region.outline(graph)); graph.removeRegion(chosen.id(), draft.expected, allowed);
                    }
                } else if(draft.tool.startsWith("repeat_")) {
                    var prepared=new RoadGraph(graph.snapshot());var kind=RoadRepeat.Kind.valueOf(draft.tool.substring(7).toUpperCase(Locale.ROOT));
                    var height=RoadGround.follow(player.level(),draft.path.stream().map(id->graph.point(id).terrain()).toList(),p->{});
                    java.util.function.ToLongFunction<RoadVector> support=p->{var surface=RoadGround.surface(player.level(),p);return(surface==null?BlockPos.containing(p.x(),p.y()-.5,p.z()):surface.support()).asLong();};
                    java.util.function.Predicate<RoadGraph.Point> allowed=p->ControlAccess.allowed(player,BlockPos.of(p.support()),false);
                    prepared.repeat(kind,draft.repeatSettings,draft.path,draft.expected,allowed,support,height);
                    for(var symbol:prepared.snapshot().symbols())if(graph.snapshot().symbols().stream().noneMatch(s->s.id().equals(symbol.id())))checkArea(player,symbol.outline(prepared));
                    for(var segment:prepared.snapshot().segments())if(graph.segment(segment.id())==null)checkSegment(player,segment);
                    graph.repeat(kind,draft.repeatSettings,draft.path,draft.expected,allowed,support,height);
                } else if(draft.tool.startsWith("text")) {
                    if(draft.path.size()!=2)throw geometry();var prepared=new RoadGraph(graph.snapshot());
                    java.util.function.Predicate<RoadGraph.Point> allowed=p->ControlAccess.allowed(player,BlockPos.of(p.support()),false);
                    var text=prepared.addText(draft.path.get(0),draft.path.get(1),draft.text,draft.textSettings,draft.textKind,draft.expected,allowed);
                    checkArea(player,text.outline(prepared));graph.addText(draft.path.get(0),draft.path.get(1),draft.text,draft.textSettings,draft.textKind,draft.expected,allowed);
                } else if(draft.tool.startsWith("region_")) {
                    var kind=RoadRegion.Kind.valueOf(draft.tool.substring(7).toUpperCase(Locale.ROOT));
                    var prepared=new RoadGraph(graph.snapshot());
                    java.util.function.Predicate<RoadGraph.Point> allowed=p->ControlAccess.allowed(player,BlockPos.of(p.support()),false);
                    if(kind.parking()) {
                        var height=RoadGround.follow(player.level(),draft.path.stream().map(id->graph.point(id).terrain()).toList(),p->{});
                        java.util.function.ToLongFunction<RoadVector> support=p->{var surface=RoadGround.surface(player.level(),p);if(surface==null)throw geometry();return surface.support().asLong();};
                        prepared.addParking(kind,draft.path,draft.parking,draft.regionParameters,draft.expected,allowed,support,height);
                        var original=graph.snapshot().regions().stream().map(RoadRegion::id).collect(java.util.stream.Collectors.toSet());
                        for(var region:prepared.snapshot().regions())if(!original.contains(region.id()))checkArea(player,region.outline(prepared));
                        graph.addParking(kind,draft.path,draft.parking,draft.regionParameters,draft.expected,allowed,support,height);
                    } else {
                        var region=prepared.addRegion(kind,draft.path,draft.regionParameters,draft.expected,allowed);
                        checkArea(player,region.outline(prepared));graph.addRegion(kind,draft.path,draft.regionParameters,draft.expected,allowed);
                    }
                } else if (draft.tool.startsWith("arrow_")||draft.tool.startsWith("graphic_")) {
                    if (draft.path.size() != 2) throw geometry();
                    var definition=draft.tool.startsWith("arrow_")?new RoadSymbol(UUID.randomUUID(),draft.path.get(0),draft.path.get(1),RoadArrows.Kind.valueOf(draft.tool.substring(6).toUpperCase(Locale.ROOT)),draft.arrowSize,0)
                            :new RoadSymbol(UUID.randomUUID(),draft.path.get(0),draft.path.get(1),null,draft.arrowSize,RoadGraphics.Kind.valueOf(draft.tool.substring(8).toUpperCase(Locale.ROOT)),draft.graphicSettings,0);
                    var prepared = new RoadGraph(graph.snapshot());
                    var symbol = prepared.addSymbol(definition,draft.expected,
                            p -> ControlAccess.allowed(player,BlockPos.of(p.support()),false));
                    var outline = symbol.outline(prepared);
                    checkArea(player,outline);
                    graph.addSymbol(definition,draft.expected,
                            p -> ControlAccess.allowed(player,BlockPos.of(p.support()),false));
                } else {
                    var style = draft.style; if (style == null) throw geometry();
                    // 每个覆盖区块都必须已加载且允许建造；不只检查两个端点。
                    var prepared = new RoadGraph(graph.snapshot());
                    prepared.connect(draft.path, style, draft.expected, p -> ControlAccess.allowed(player, BlockPos.of(p.support()), false));
                    checkMovement(player,graph,prepared);
                    for (int i = 1; i < draft.path.size(); i++) {
                        var curve = prepared.between(draft.path.get(i-1), draft.path.get(i)).curve();
                        for (var p : curve.samples()) if (!ControlAccess.allowed(player, BlockPos.containing(p.x(), p.y()-.001, p.z()), false)) throw denied();
                    }
                    graph.connect(draft.path, style, draft.expected, p -> ControlAccess.allowed(player, BlockPos.of(p.support()), false));
                }
                draft.path.clear(); draft.expected.clear();
                draft.object=null;
            }
            default -> throw geometry();
        }
        return JsonParser.parseString(snapshot(session, graph)).getAsJsonObject();
    }
    /** 只传有界选择；被其他玩家删除的点使该选择失效，不能发送 null 点导致客户端预览崩溃。 */
    private static String snapshot(ConfigSessions.Session session, RoadGraph graph) {
        if(session.road.path.stream().anyMatch(id->graph.point(id)==null)) {
            session.road.path.clear(); session.road.expected.clear();
        }
        var data = new JsonObject(); data.addProperty("kind", "road"); data.addProperty("pos", session.pos.asLong());
        data.addProperty("tool", session.road.tool); data.addProperty("dimension", session.dimension);
        data.addProperty("size",session.road.arrowSize.name());
        if(session.road.graphicSettings!=null)data.add("graphicSettings",JSON.toJsonTree(session.road.graphicSettings));
        if(session.road.repeatSettings!=null)data.add("repeatSettings",JSON.toJsonTree(session.road.repeatSettings));
        if(session.road.regionParameters!=null)data.add("parameters",JSON.toJsonTree(session.road.regionParameters));
        if(session.road.style!=null)data.add("style",JSON.toJsonTree(session.road.style));
        data.add("parking",JSON.toJsonTree(session.road.parking));
        data.addProperty("text",session.road.text);data.add("textSettings",JSON.toJsonTree(session.road.textSettings));data.addProperty("textKind",session.road.textKind.name());
        if(session.road.object!=null) {
            data.addProperty("object",session.road.object.toString());
            var region=graph.snapshot().regions().stream().filter(r->r.id().equals(session.road.object))
                    .map(r->r.kind().contour()?new RoadRegion(r.id(),r.kind(),session.road.contour,session.road.axis,session.road.regionParameters,null,session.road.smooth,r.revision()):r).findFirst();
            var symbol=graph.snapshot().symbols().stream().filter(s->s.id().equals(session.road.object)).findFirst();
            var text=graph.snapshot().texts().stream().filter(t->t.id().equals(session.road.object)).findFirst();
            data.addProperty("objectKind",region.isPresent()?"region_"+region.get().kind().name().toLowerCase(Locale.ROOT)
                    :symbol.isPresent()?symbol.get().tool():text.isPresent()?"text":"segment");
            var refs=region.isPresent()?region.get().refs():symbol.isPresent()?List.of(symbol.get().anchor(),symbol.get().direction()):text.isPresent()?List.of(text.get().anchor(),text.get().direction()):session.road.path;
            data.addProperty("objectPointsPacked",RoadWireCodec.points(refs.stream().map(graph::point).toList()));
            data.add("objectValue",JSON.toJsonTree(region.isPresent()?region.get():symbol.isPresent()?symbol.get():text.isPresent()?text.get():graph.segment(session.road.object)));
        }
        data.addProperty("pointsPacked",RoadWireCodec.points(session.road.path.stream().map(graph::point).toList()));data.add("points",new JsonArray());
        data.addProperty("candidatesPacked",RoadWireCodec.points(session.road.candidates.stream().map(graph::point).filter(Objects::nonNull).map(p->new RoadGraph.Point(p.id(),p.display(),0,null,0,0)).toList()));data.add("candidates",new JsonArray());
        if (session.road.tool.equals("remover")||session.road.tool.equals("editor")) {
            var objects=new JsonArray();
            for(var item:session.road.object==null?removable(graph,session.road.path):List.<Removal>of()) {
                var object=new JsonObject();object.addProperty("id",item.id().toString());object.addProperty("kind",item.kind());objects.add(object);
            }
            data.add("objects",objects);
        }
        String encoded=data.toString();
        if(encoded.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>24*1024)
            throw new IllegalArgumentException("error.slcatcityfacilities.editor_budget");
        return encoded;
    }
    /** 两点只能选择实际引用它们的独立对象；区域按相邻轮廓边命中，三点区域用定义边 A、B。 */
    private static List<Removal> removable(RoadGraph graph, List<UUID> path) {
        if (path.size() != 2) return List.of();
        UUID a = path.get(0), b = path.get(1); var result = new ArrayList<Removal>();
        var segment = graph.between(a, b);
        if (segment != null) result.add(new Removal(segment.id(), "segment", List.of(a,b)));
        for (var symbol : graph.snapshot().symbols()) if (Set.of(symbol.anchor(),symbol.direction()).equals(Set.of(a,b)))
            result.add(new Removal(symbol.id(),symbol.tool(),List.of(a,b)));
        for(var text:graph.snapshot().texts())if(Set.of(text.anchor(),text.direction()).equals(Set.of(a,b)))result.add(new Removal(text.id(),"text",List.of(a,b)));
        for (var region : graph.snapshot().regions()) {
            var refs = region.points(); int count = region.kind().contour() ? refs.size() : 1;
            for (int i=0;i<count;i++) if (Set.of(refs.get(i),refs.get((i+1)%refs.size())).equals(Set.of(a,b))) {
                result.add(new Removal(region.id(),"region_"+region.kind().name().toLowerCase(Locale.ROOT),region.refs())); break;
            }
        }
        if(result.size()>128)throw geometry();
        return List.copyOf(result);
    }
    /** 拆除候选只传类型和内部身份；界面展示本地化名称及顺序号，不要求玩家读取 UUID。 */
    private record Removal(UUID id, String kind, List<UUID> points) {}
    /** 对图形与区域实际包围范围执行有界服务端权限检查，不接受客户端地形结论。 */
    static void checkArea(ServerPlayer player,List<RoadVector> outline) {
        int minX=(int)Math.floor(outline.stream().mapToDouble(RoadVector::x).min().orElseThrow()),maxX=(int)Math.floor(outline.stream().mapToDouble(RoadVector::x).max().orElseThrow());
        int minZ=(int)Math.floor(outline.stream().mapToDouble(RoadVector::z).min().orElseThrow()),maxZ=(int)Math.floor(outline.stream().mapToDouble(RoadVector::z).max().orElseThrow());
        if((long)(maxX-minX+1)*(maxZ-minZ+1)>65536)throw geometry();
        var triangles=RoadPolygon.triangles(outline);
        var seeds=java.util.stream.IntStream.range(0,Math.min(130,outline.size())).mapToObj(i->outline.get(i*outline.size()/Math.min(130,outline.size()))).toList();
        var terrain=RoadGround.follow(player.level(),seeds,p->{});
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++) {
            // 涂料跨边界的格同样属于修改范围；格中心插值只确定原道路层，不代报权限。
            double y=RoadPlane.height(triangles,x+.5,z+.5);double actual=terrain.applyAsDouble(new RoadVector(x+.5,y,z+.5));
            var support=BlockPos.containing(x,Double.isFinite(actual)?actual-1e-5:y-.5,z);
            if(!ControlAccess.allowed(player,support,false))throw denied();
        }
    }
    /** 校验所有线带真实宽度和偏移范围，不能只保护中心线而允许自定义宽线越过保护边界。 */
    static void checkSegment(ServerPlayer player,RoadGraph.Segment segment){for(var paint:RoadPaint.segment(segment))checkArea(player,paint.vertices());}
    /** 将固定提示交给客户端本地化，不发送内部身份或解析器异常。 */
    private static void message(ServerPlayer player, String key) { player.displayClientMessage(Component.translatable("message.slcatcityfacilities." + key), true); }
    /** 统一权限失败键，供协议和直接物品操作共用。 */
    private static IllegalArgumentException denied() { return new IllegalArgumentException("error.slcatcityfacilities.road_denied"); }
    /** 统一几何失败键，保留玩家草稿便于修改。 */
    private static IllegalArgumentException geometry() { return new IllegalArgumentException("error.slcatcityfacilities.road_geometry"); }
}
