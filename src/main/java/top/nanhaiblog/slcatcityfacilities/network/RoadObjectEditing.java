package top.nanhaiblog.slcatcityfacilities.network;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import top.nanhaiblog.slcatcityfacilities.control.ControlAccess;
import top.nanhaiblog.slcatcityfacilities.roadmarking.*;

/** 扳手对象参数提交；预览副本与实际修改使用同一领域事务，权限覆盖旧、新图案。 */
final class RoadObjectEditing {
    /** 静态提交入口不保存会话或世界。 */
    private RoadObjectEditing() {}
    /** 修改明确选中的独立对象，不按列表顺序猜测；任一旧修订、权限或几何错误整体保留原图。 */
    static void commit(ServerPlayer player,RoadGraph graph,RoadDraft draft) {
        if(draft.object==null)throw new IllegalArgumentException("error.slcatcityfacilities.road_geometry");
        var prepared=new RoadGraph(graph.snapshot());
        java.util.function.Predicate<RoadGraph.Point> allowed=p->ControlAccess.allowed(player,BlockPos.of(p.support()),false);
        var segment=graph.segment(draft.object);
        if(segment!=null) {
            prepared.connect(java.util.List.of(segment.from(),segment.to()),draft.style,draft.expected,allowed);
            RoadNetworking.checkMovement(player,graph,prepared);
            graph.connect(java.util.List.of(segment.from(),segment.to()),draft.style,draft.expected,allowed);return;
        }
        var symbol=graph.snapshot().symbols().stream().filter(s->s.id().equals(draft.object)).findFirst().orElse(null);
        if(symbol!=null) {
            prepared.editSymbol(symbol.id(),draft.arrowSize,draft.graphicSettings,draft.expected,allowed);
            RoadNetworking.checkArea(player,symbol.outline(graph));
            RoadNetworking.checkArea(player,prepared.snapshot().symbols().stream().filter(s->s.id().equals(symbol.id())).findFirst().orElseThrow().outline(prepared));
            graph.editSymbol(symbol.id(),draft.arrowSize,draft.graphicSettings,draft.expected,allowed);return;
        }
        var text=graph.snapshot().texts().stream().filter(t->t.id().equals(draft.object)).findFirst().orElse(null);
        if(text!=null) {
            prepared.editText(text.id(),draft.text,draft.textSettings,draft.expected,allowed);RoadNetworking.checkArea(player,text.outline(graph));
            RoadNetworking.checkArea(player,prepared.snapshot().texts().stream().filter(t->t.id().equals(text.id())).findFirst().orElseThrow().outline(prepared));
            graph.editText(text.id(),draft.text,draft.textSettings,draft.expected,allowed);return;
        }
        var region=graph.snapshot().regions().stream().filter(r->r.id().equals(draft.object)).findFirst().orElseThrow(
                ()->new IllegalArgumentException("error.slcatcityfacilities.road_geometry"));
        var height=RoadGround.follow(player.level(),region.points().stream().map(id->graph.point(id).terrain()).toList(),p->{});
        java.util.function.ToLongFunction<RoadVector> support=p->{var surface=RoadGround.surface(player.level(),p);if(surface==null)throw new IllegalArgumentException("error.slcatcityfacilities.road_surface_conflict");return surface.support().asLong();};
        if(region.kind().parking())prepared.resizeParking(region.id(),draft.parking,draft.regionParameters,draft.expected,allowed,support,height);
        else prepared.editRegion(region.id(),draft.contour,draft.axis,draft.regionParameters,draft.smooth,draft.expected,allowed);
        RoadNetworking.checkArea(player,region.outline(graph));
        RoadNetworking.checkArea(player,prepared.snapshot().regions().stream().filter(r->r.id().equals(region.id())).findFirst().orElseThrow().outline(prepared));
        if(region.kind().parking())graph.resizeParking(region.id(),draft.parking,draft.regionParameters,draft.expected,allowed,support,height);
        else graph.editRegion(region.id(),draft.contour,draft.axis,draft.regionParameters,draft.smooth,draft.expected,allowed);
    }
}
