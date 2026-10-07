package top.nanhaiblog.slcatcityfacilities.client;

import java.util.*;
import net.minecraft.client.Minecraft;

/** 原生渲染压力采样与空闲缓存身份检查；帧耗时是 CPU 渲染时间，不宣称 GPU 计时。 */
final class RoadPressureClient {
    private static int stage,ticks,warm;
    private static Map<?,?> stable;
    private static String frameSource="native_cpu_render";
    private static final List<Double> frames=new ArrayList<>();
    /** 单次联机进程只运行一次压力检查。 */
    private RoadPressureClient() {}
    /** 等真实订阅与网格完成后采样六秒，断言空闲无网格替换；恢复原图后才允许结束客户端。 */
    static boolean tick() throws Exception {
        var client=Minecraft.getInstance();if(++ticks>1800)throw new AssertionError("Native pressure timed out: "+stage);
        if(stage==0){client.player.connection.sendCommand("road_scale_ready");stage=1;return false;}
        if(stage==1) {
            if(cache("SEGMENTS").size()!=1002||cache("MESHES").size()<1066)return false;
            if(++warm<60)return false;stable=new HashMap<>(cache("MESHES"));stage=2;warm=0;
        }
        if(stage==2) {
            var meshes=cache("MESHES");if(stable.entrySet().stream().anyMatch(e->meshes.get(e.getKey())!=e.getValue()))throw new AssertionError("Idle road meshes rebuilt");
            double frame=Double.NaN;
            try {frame=((Number)Minecraft.class.getMethod("getFrameTimeNs").invoke(client)).doubleValue()/1_000_000;}catch(NoSuchMethodException old){frame=1000.0/client.getFps();frameSource="fps_reciprocal";}
            if(Double.isFinite(frame)&&frame>0)frames.add(frame);if(++warm<120)return false;
            if(frames.isEmpty())throw new AssertionError("Native frame samples unavailable");Collections.sort(frames);
            System.out.printf(Locale.ROOT,"road-native-scale client objects=10000 visible_segments=1000 view_distance=8 window=%dx%d fps=%d frame_source=%s sampled_frame_mean_ms=%.3f sampled_frame_p95_ms=%.3f heap_mb=%.1f idle_mesh_replacements=0 samples=%d%n",client.getWindow().getWidth(),client.getWindow().getHeight(),client.getFps(),frameSource,frames.stream().mapToDouble(Double::doubleValue).average().orElseThrow(),frames.get((int)((frames.size()-1)*.95)),(Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory())/1048576.0,frames.size());
            client.player.connection.sendCommand("road_scale_done");stage=3;return false;
        }
        if(stage==3&&cache("SEGMENTS").size()==2&&cache("MESHES").size()==stable.size()-1000){client.player.connection.sendCommand("road_scale_leave");stage=4;return false;}
        if(stage==4&&cache("SEGMENTS").isEmpty()&&cache("MESHES").isEmpty()){client.player.connection.sendCommand("road_scale_back");stage=5;return false;}
        return stage==5&&cache("SEGMENTS").size()==2&&cache("MESHES").size()==stable.size()-1000&&cache("FONT_MESHES").size()==3;
    }
    /** 只读生产缓存的真实对象身份，避免给生产代码添加测试写入口。 */
    private static Map<?,?> cache(String name) throws Exception {var field=RoadClient.class.getDeclaredField(name);field.setAccessible(true);return(Map<?,?>)field.get(null);}
}
