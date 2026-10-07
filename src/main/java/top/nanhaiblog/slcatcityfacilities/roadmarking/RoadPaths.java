package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.util.*;

/** 仅沿同规格的非分支链统一起笔；段身份和控制点方向保持原样，反向段换算相位。 */
public final class RoadPaths {
    /** 纯拓扑算法不保存世界或玩家状态。 */
    private RoadPaths() {}
    /** 本次遍历方向独立于段的保存方向，避免反转虚实线的左右侧。 */
    private record Step(RoadGraph.Segment segment, UUID from, UUID to) {}
    /** 合并新段两侧同规格路径，返回实际改变的端点；闭环不能适配固定节距时整体拒绝。
     * segments 必须是事务副本；调用方仍须检查返回点的权限并增加修订。
     */
    public static Set<UUID> join(Map<UUID,RoadGraph.Segment> segments, UUID newId) {
        return arrange(segments,null,newId,false);
    }
    /** 移动点后保留链首原起笔，按新弧长重新排正反向段；闭环同样重新校验或调整间隔。 */
    public static Set<UUID> rephase(Map<UUID,RoadGraph.Segment> segments,Map<UUID,RoadGraph.Segment> previous,UUID changed) {
        return arrange(segments,previous,changed,true);
    }
    /** 换规格后仍沿原起笔链整理相位，独立分支不合并；已修改段的新起笔保留，未改的链首继续沿用。 */
    public static Set<UUID> restyle(Map<UUID,RoadGraph.Segment> segments,Map<UUID,RoadGraph.Segment> previous,UUID changed) {
        return arrange(segments,previous,changed,false);
    }
    /** 共用链遍历完成连接与移动排列，previous 仅用于保留移动前的链首图案，不重拟合旧曲线。 */
    private static Set<UUID> arrange(Map<UUID,RoadGraph.Segment> segments,Map<UUID,RoadGraph.Segment> previous,UUID newId,boolean originalPhase) {
        var seed=segments.get(newId);
        var adjacency=new HashMap<UUID,List<RoadGraph.Segment>>();
        for(var s:segments.values()) {
            adjacency.computeIfAbsent(s.from(),ignored->new ArrayList<>()).add(s);
            adjacency.computeIfAbsent(s.to(),ignored->new ArrayList<>()).add(s);
        }
        var chain=new LinkedList<Step>(); chain.add(new Step(seed,seed.from(),seed.to()));
        var seen=new HashSet<UUID>(); seen.add(seed.id());
        extend(chain,seen,adjacency,true,previous); extend(chain,seen,adjacency,false,previous);
        boolean closed=chain.getFirst().from.equals(chain.getLast().to);
        UUID stroke=closed?seed.stroke():chain.getFirst().segment.stroke();
        if(stroke==null)stroke=seed.id();
        if(closed) for(int i=0;i<chain.size()&&!chain.getFirst().segment.id().equals(stroke);i++)chain.addLast(chain.removeFirst());
        double total=chain.stream().mapToDouble(s->s.segment.curve().length()).sum();
        var changed=new LinkedHashSet<UUID>();
        if(closed) for(var band:seed.style().bands()) if(band.dash()>0) {
            double period=(band.dash()+band.gap())/1000.0;
            if(Math.abs(total/period-Math.rint(total/period))>1e-5&&!seed.style().id().startsWith("custom_"))
                throw new IllegalArgumentException("error.slcatcityfacilities.road_closed_rhythm");
        }
        if(closed&&seed.style().id().startsWith("custom_")) {
            var bands=seed.style().bands().stream().map(b->{
                if(b.dash()==0)return b;
                long count=Math.max(1,Math.round(total*1000/(b.dash()+b.gap())));double gap=total*1000/count-b.dash();
                if(gap<100)throw new IllegalArgumentException("error.slcatcityfacilities.road_closed_rhythm");
                return new RoadStyle.Band(b.width(),b.offset(),b.dash(),gap,b.rgb());
            }).toList();
            var style=new RoadStyle(seed.style().id(),bands,seed.style().lane(),seed.style().source());
            for(var step:chain)if(!step.segment.style().equals(style)) {
                var s=step.segment;segments.put(s.id(),new RoadGraph.Segment(s.id(),s.from(),s.to(),s.curve(),style,s.phase(),s.stroke(),s.revision()+1));
                changed.add(s.from());changed.add(s.to());
            }
        }
        var first=chain.getFirst();var original=previous==null||!originalPhase?null:previous.get(first.segment.id());
        double phase=closed?0:directed(original==null?first:new Step(original,first.from,first.to));
        for(var step:chain) {
            var s=segments.get(step.segment.id()); double length=s.curve().length();
            double next=step.from.equals(s.from())?phase:reversePhase(s.style(),phase,length);
            UUID identity=previous==null?stroke:s.stroke();
            if(Math.abs(next-s.phase())>1e-8||!Objects.equals(identity,s.stroke())) {
                segments.put(s.id(),new RoadGraph.Segment(s.id(),s.from(),s.to(),s.curve(),s.style(),next,identity,s.revision()+1));
                changed.add(s.from()); changed.add(s.to());
            }
            phase+=length;
        }
        return changed;
    }
    /** 每次仅在度数为二且规格相同的节点延长；分支和样式边界均独立起笔。 */
    private static void extend(LinkedList<Step> chain,Set<UUID> seen,Map<UUID,List<RoadGraph.Segment>> adjacency,boolean before,Map<UUID,RoadGraph.Segment> previous) {
        while(true) {
            var edge=before?chain.getFirst():chain.getLast(); UUID joint=before?edge.from:edge.to;
            var incident=adjacency.get(joint);
            if(previous!=null)incident=incident.stream().filter(s->s.id().equals(edge.segment.id())||continuous(previous.get(edge.segment.id()),previous.get(s.id()),joint)).toList();
            if(incident.size()!=2) return;
            var next=incident.get(0).id().equals(edge.segment.id())?incident.get(1):incident.get(0);
            if(!next.style().equals(edge.segment.style())||!seen.add(next.id())) return;
            UUID other=next.from().equals(joint)?next.to():next.from();
            if(before) chain.addFirst(new Step(next,other,joint)); else chain.addLast(new Step(next,joint,other));
        }
    }
    /** 新档案以起笔链身份区分分支；旧档案只沿已有相位连续的点对传播，不自动重置独立起笔。 */
    private static boolean continuous(RoadGraph.Segment a,RoadGraph.Segment b,UUID joint) {
        if(a==null||b==null)return false;
        if(a.stroke()!=null||b.stroke()!=null)return Objects.equals(a.stroke(),b.stroke());
        if(a.to().equals(joint)&&b.from().equals(joint))return Math.abs(b.phase()-a.phase()-a.curve().length())<1e-7;
        if(b.to().equals(joint)&&a.from().equals(joint))return Math.abs(a.phase()-b.phase()-b.curve().length())<1e-7;
        return false;
    }
    /** 取得链首已有图案的行进相位，反向公式保留两端截断节的位置。 */
    private static double directed(Step step) {
        var s=step.segment;
        return step.from.equals(s.from())?s.phase():reversePhase(s.style(),s.phase(),s.curve().length());
    }
    /** 沿相反方向观察虚线时起笔为 dash-phase-length；各带共享相同节距，实线不受相位影响。 */
    public static double reversePhase(RoadStyle style,double phase,double length) {
        var band=style.bands().stream().filter(b->b.dash()>0).findFirst().orElse(null);
        if(band==null) return 0;
        double period=(band.dash()+band.gap())/1000.0;
        double value=(band.dash()/1000.0-phase-length)%period;
        return value<0?value+period:value;
    }
}
