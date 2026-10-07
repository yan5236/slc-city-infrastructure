package top.nanhaiblog.slcatcityfacilities;

import java.nio.file.*;
import java.util.*;
import top.nanhaiblog.slcatcityfacilities.roadmarking.*;

/** 将生产几何导出为离线图标和逐档视觉验收依据；仅测试源，不随发布包交付。 */
final class RoadGeometryExport {
    /** 制作源入口不保存世界。 */
    private RoadGeometryExport() {}
    /** 显式请求导出时写生产轮廓及图形凸片，图标生成器不手写第二套图形形状。 */
    static void write(Path target) {
        var arrows=new LinkedHashMap<String,Object>();var graphics=new LinkedHashMap<String,Object>();var styles=new LinkedHashMap<String,Object>();
        for(var kind:RoadArrows.Kind.values())for(var size:RoadArrows.Size.values())arrows.put(kind+"/"+size,RoadArrows.outline(kind,size));
        for(var kind:RoadGraphics.Kind.values())graphics.put("graphic_"+kind.name().toLowerCase(Locale.ROOT),RoadGraphics.paints(kind,RoadGraphics.Settings.defaults(kind),RoadArrows.Size.THREE));
        for(var style:RoadStyles.ALL.values())styles.put(style.id(),RoadPaint.segment(new RoadGraph.Segment(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),RoadCurve.line(new RoadVector(0,0,0),new RoadVector(0,0,-12)),style,0,0)));
        try {Files.createDirectories(target.getParent());Files.writeString(target,new com.google.gson.Gson().toJson(Map.of("arrows",arrows,"graphics",graphics,"styles",styles)));}
        catch(java.io.IOException error){throw new IllegalStateException("Road geometry export failed",error);}
    }
}
