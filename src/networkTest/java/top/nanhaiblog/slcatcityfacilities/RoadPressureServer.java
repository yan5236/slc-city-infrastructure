package top.nanhaiblog.slcatcityfacilities;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import top.nanhaiblog.slcatcityfacilities.roadmarking.*;

/** 隔离联机世界的万对象压力场景；通过真实订阅渲染千段，结束恢复原图再验证磁盘。 */
public final class RoadPressureServer {
    private static RoadGraph.Snapshot original;
    /** 固定夹具不进入生产构建。 */
    private RoadPressureServer() {}
    /** 注册真实客户端触发的准备与清理命令；异常交给联机结果文件，不隐藏失败。 */
    public static void register(MinecraftServer server) {
        for(boolean back:new boolean[]{false,true})server.getCommands().getDispatcher().register(net.minecraft.commands.Commands.literal(back?"road_scale_back":"road_scale_leave").executes(c->{server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),back?"tp @a 0 170 64 180 90":"tp @a 256 170 256 180 90");return 1;}));
        for(boolean restore:new boolean[]{false,true})server.getCommands().getDispatcher().register(net.minecraft.commands.Commands.literal(restore?"road_scale_done":"road_scale_ready").executes(c->{
            try {change(server,restore);return 1;}catch(Exception error){error.printStackTrace();NetworkFixture.result("server","FAIL road scale: "+error);return 0;}
        }));
    }
    /** 一次构造并验证完整定义，避免测试布景反复复制全图；恢复时保留修订单调性和保存标记。 */
    private static void change(MinecraftServer server,boolean restore) throws Exception {
        var storage=RoadStorage.get(server.overworld());var graph=storage.graph();long start=System.nanoTime();
        RoadGraph next;
        if(restore){if(original==null)throw new AssertionError("Pressure scene not created");next=new RoadGraph(original);}
        else {
            if(original!=null)throw new AssertionError("Pressure scene already created");original=graph.snapshot();
            var points=new ArrayList<>(original.points());var segments=new ArrayList<>(original.segments());
            for(int row=0;row<8;row++) {
                int count=row==7?111:127;RoadGraph.Point previous=null;
                for(int i=0;i<=count;i++) {
                    var position=new RoadVector(-40+i*.6,81,24+row*10);
                    var point=new RoadGraph.Point(UUID.randomUUID(),position,BlockPos.containing(position.x(),80,position.z()).asLong(),1);points.add(point);
                    if(previous!=null)segments.add(new RoadGraph.Segment(UUID.randomUUID(),previous.id(),point.id(),RoadCurve.line(previous.position(),position),RoadStyles.ALL.get("white_solid"),0,1));previous=point;
                }
            }
            int fixed=segments.size()+original.symbols().size()+original.regions().size()+original.texts().size();
            while(points.size()+fixed<10000){int i=points.size();points.add(new RoadGraph.Point(UUID.randomUUID(),new RoadVector(50000+i,81,50000),0,1));}
            next=new RoadGraph(new RoadGraph.Snapshot(graph.revision()+1,points,segments,original.symbols(),original.regions(),original.texts()));
        }
        var apply=RoadGraph.class.getDeclaredMethod("apply",RoadGraph.class);apply.setAccessible(true);apply.invoke(graph,next);storage.setDirty();
        if(!restore)server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"tp @a 0 170 64 180 90");
        else {
            Object nanos=null;
            for(var method:server.getClass().getMethods())if(method.getParameterCount()==0&&(method.getName().equals("getAverageTickTimeNanos")||method.getName().equals("getAverageTickTime"))) {nanos=method.invoke(server);if(method.getName().equals("getAverageTickTime"))nanos=((Number)nanos).doubleValue()*1_000_000;break;}
            System.out.printf(Locale.ROOT,"road-native-scale server target=%s objects=10000 visible_segments=1000 steady_tick_ms=%s heap_mb=%.1f restore_ms=%.3f%n",System.getProperty("signalNetworkTarget","unknown"),nanos==null?"unavailable":((Number)nanos).doubleValue()/1_000_000,(Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory())/1048576.0,(System.nanoTime()-start)/1_000_000.0);
        }
    }
}
