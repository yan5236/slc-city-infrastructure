package top.nanhaiblog.slcatcityfacilities.client;

import java.util.*;
import net.minecraft.client.Minecraft;
import top.nanhaiblog.slcatcityfacilities.roadmarking.*;

/** 实际生产客户端网格与帧缓冲的楼梯检查；不把纯采样器结果冒充实际绘制。 */
final class RoadTerrainClient {
    private static int stage,ticks,warm,baseline;
    /** 单进程运行一次楼梯近景。 */
    private RoadTerrainClient() {}
    /** 等真实订阅与原生区块到齐，检查 7.5 m 高差和至少十五个立面，保存后恢复原场景。 */
    static boolean tick() throws Exception {
        var client=Minecraft.getInstance();if(++ticks>1200)throw new AssertionError("Native stairs timed out: "+stage);
        if(stage==0){baseline=cache("MESHES").size();client.player.connection.sendCommand("road_stairs_ready");stage=1;return false;}
        if(stage==1){
            UUID id=null;for(var entry:cache("SEGMENTS").entrySet())if(((RoadGraph.Segment)entry.getValue()).curve().end().y()==88)id=(UUID)entry.getKey();
            if(id==null||cache("MESHES").get(id)==null)return false;
            var mesh=(List<?>)cache("MESHES").get(id);double low=Double.POSITIVE_INFINITY,high=Double.NEGATIVE_INFINITY;int walls=0;
            for(var quad:mesh){double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;for(String key:new String[]{"a","b","c","d"}){var accessor=quad.getClass().getDeclaredMethod(key);accessor.setAccessible(true);double y=((RoadVector)accessor.invoke(quad)).y();min=Math.min(min,y);max=Math.max(max,y);}low=Math.min(low,min);high=Math.max(high,max);if(max-min>.49)walls++;}
            if(++warm<60)return false;
            if(high-low<7.49||walls<15)throw new AssertionError("Actual stair mesh lost treads or risers: range="+(high-low)+", walls="+walls);
            stage=2;RoadFontNetworkCheck.shot("road-stairs.png",()->stage=3);return false;
        }
        if(stage==3){client.player.connection.sendCommand("road_stairs_done");stage=4;return false;}
        return stage==4&&cache("SEGMENTS").size()==2&&cache("MESHES").size()==baseline&&cache("FONT_MESHES").size()==3;
    }
    /** 只读生产网格和实际订阅缓存，没有测试专用绘制路径。 */
    private static Map<?,?> cache(String name) throws Exception {var field=RoadClient.class.getDeclaredField(name);field.setAccessible(true);return(Map<?,?>)field.get(null);}
}
