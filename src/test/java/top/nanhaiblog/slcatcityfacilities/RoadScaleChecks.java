package top.nanhaiblog.slcatcityfacilities;

import java.util.*;
import top.nanhaiblog.slcatcityfacilities.roadmarking.*;

/** 固定万对象场景的领域、索引和网格规模检查；纯 JVM 数值不冒充原生客户端帧率。 */
public final class RoadScaleChecks {
    /** 单次压力检查不保存运行时状态。 */
    private RoadScaleChecks() {}
    /** 记录稀疏长路和密集千段场景的成本；验证单点修改只替换三个信封及空闲不重建。 */
    public static void main(String[] args) throws Exception {
        for(boolean sparse:new boolean[]{true,false}) {
            var graph=scene(sparse);var watch=new RoadWatch();var method=RoadWatch.class.getDeclaredMethod("rebuild",RoadGraph.class);method.setAccessible(true);
            var field=RoadWatch.class.getDeclaredField("objects");field.setAccessible(true);
            long start=System.nanoTime();method.invoke(watch,graph);double coldIndex=ms(start);
            var original=new HashMap<>((Map<?,?>)field.get(watch));var point=graph.snapshot().points().get(0);
            start=System.nanoTime();graph.movePoint(point.id(),point.position().add(0,0,1.0/16),point.support(),graph.revisions(graph.neighbours(point.id())),p->true);double move=ms(start);
            start=System.nanoTime();method.invoke(watch,graph);double updateIndex=ms(start);var current=(Map<?,?>)field.get(watch);
            long replaced=current.entrySet().stream().filter(e->original.get(e.getKey())!=e.getValue()).count();if(replaced!=3)throw new AssertionError("Single-point update must replace only 3 envelopes: "+replaced);
            var savedIndex=new HashMap<>(current);start=System.nanoTime();method.invoke(watch,graph);double idleIndex=ms(start);if(current.entrySet().stream().anyMatch(e->savedIndex.get(e.getKey())!=e.getValue()))throw new AssertionError("Idle index identity changed");
            long faces=0;start=System.nanoTime();for(var segment:graph.snapshot().segments())for(var paint:RoadPaint.segment(segment))faces+=RoadSurface.map(paint.vertices(),p->1).size();double coldMesh=ms(start);
            var copy=RoadGraphCodec.decode(RoadGraphCodec.encode(graph));if(!copy.snapshot().equals(graph.snapshot()))throw new AssertionError("Large archive lost definitions");
            System.out.printf(Locale.ROOT,"road-scale scene=%s objects=10000 segments=%d cold_index_ms=%.3f move_ms=%.3f update_index_ms=%.3f idle_scan_ms=%.3f cold_surface_ms=%.3f faces=%d replaced=%d heap_mb=%.1f%n",sparse?"sparse_long":"dense_1000",graph.snapshot().segments().size(),coldIndex,move,updateIndex,idleIndex,coldMesh,faces,replaced,(Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory())/1048576.0);
        }
    }
    /** 一万业务对象包括点与段，密集可视场景恰有千段；额外点置于远方以代表大存档。 */
    private static RoadGraph scene(boolean sparse) {
        int count=sparse?100:1000;var points=new ArrayList<RoadGraph.Point>();var segments=new ArrayList<RoadGraph.Segment>();
        for(int i=0;i<count;i++) {
            double x=sparse?i*240:(i%32)*3,z=sparse?0:(i/32)*3,length=sparse?200:10;
            var a=new RoadGraph.Point(UUID.randomUUID(),new RoadVector(x,1,z),i*2,0);var b=new RoadGraph.Point(UUID.randomUUID(),new RoadVector(x+length,1,z),i*2+1,0);
            points.add(a);points.add(b);segments.add(new RoadGraph.Segment(UUID.randomUUID(),a.id(),b.id(),RoadCurve.line(a.position(),b.position()),RoadStyles.ALL.get("white_solid"),0,0));
        }
        for(int i=points.size();i<10000-count;i++)points.add(new RoadGraph.Point(UUID.randomUUID(),new RoadVector(50000+i,1,50000),i,0));
        return new RoadGraph(new RoadGraph.Snapshot(0,points,segments));
    }
    /** 将单次单调时钟区间转换为毫秒，测试不修改原生时钟或宣称固定性能承诺。 */
    private static double ms(long start){return(System.nanoTime()-start)/1_000_000.0;}
}
