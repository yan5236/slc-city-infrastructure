package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.util.*;

/** 单次工具草稿，仅由已经验证实际命中的服务端点选建立，不从客户端接收任意点列表。 */
public final class RoadDraft {
    public final String tool;
    public final List<UUID> path = new ArrayList<>();
    public final Map<UUID, Long> expected = new LinkedHashMap<>();
    public RoadArrows.Size arrowSize = RoadArrows.Size.THREE;
    public List<UUID> candidates = List.of();
    public Map<UUID, Long> candidateRevisions = Map.of();
    public boolean attack;
    /** 保留服务端初次点选时的潜行方向，候选界面松开 Shift 不得把拉变为推。 */
    public boolean pulling;
    public UUID object;
    public List<UUID> contour=List.of(),axis=List.of();
    public Set<UUID> smooth=Set.of();
    public int contourPick=-1;
    public RoadRegion.Parameters regionParameters;
    public RoadStyle style;
    public RoadGraphics.Settings graphicSettings;
    public RoadRepeat.Settings repeatSettings;
    public RoadParking.Settings parking=RoadParking.Settings.defaults();
    public String text="公交专用";
    public RoadText.Kind textKind=RoadText.Kind.GENERAL;
    public RoadText.Settings textSettings=RoadText.Settings.defaults();
    /** 保存实际手持工具身份；换工具后会话失效，不把换工具当成确认。 */
    public RoadDraft(String tool) {
        this.tool = tool;style=RoadStyles.ALL.get(tool);
        if(tool.startsWith("graphic_"))graphicSettings=RoadGraphics.Settings.defaults(RoadGraphics.Kind.valueOf(tool.substring(8).toUpperCase(Locale.ROOT)));
        if(tool.startsWith("repeat_"))repeatSettings=RoadRepeat.Settings.defaults(RoadRepeat.Kind.valueOf(tool.substring(7).toUpperCase(Locale.ROOT)));
        if(tool.startsWith("region_"))regionParameters=RoadRegion.Parameters.defaults(RoadRegion.Kind.valueOf(tool.substring(7).toUpperCase(Locale.ROOT)));
        if(tool.equals("text_stop")){text="停";textSettings=new RoadText.Settings(RoadText.Font.MINECRAFT,2500,1000,0,true,0xffffff,false);}
        if(tool.equals("text_speed_max")){text="60";textSettings=new RoadText.Settings(RoadText.Font.MINECRAFT,3000,1000,0,false,0xffd52a,false);}
        if(tool.equals("text_speed_min")){text="40";textSettings=new RoadText.Settings(RoadText.Font.MINECRAFT,3000,1000,0,false,0xffffff,false);}
        if(tool.equals("text_stop"))textKind=RoadText.Kind.STOP;
        if(tool.equals("text_speed_max"))textKind=RoadText.Kind.SPEED_MAX;
        if(tool.equals("text_speed_min"))textKind=RoadText.Kind.SPEED_MIN;
        if(tool.equals("text_parking_time")){textKind=RoadText.Kind.PARKING_TIME;text="19:00-6:00";textSettings=new RoadText.Settings(RoadText.Font.MINECRAFT,600,200,0,false,0xffffff,false);}
        if(tool.equals("text_time")){textKind=RoadText.Kind.TIME;text="7:00-9:00";textSettings=new RoadText.Settings(RoadText.Font.MINECRAFT,1500,500,0,false,0xffffff,false);}
        if(tool.equals("text_speed_sign")){textKind=RoadText.Kind.SPEED_SIGN;text="60";textSettings=new RoadText.Settings(RoadText.Font.MINECRAFT,5000,2000,0,false,0,false);}
    }
    /** 记录经距离与射线验证的点以及当时修订，重复选起点允许构成闭环。 */
    public void select(RoadGraph.Point point) {
        if (path.size() >= 128 || !path.isEmpty() && path.get(path.size()-1).equals(point.id()))
            throw new IllegalArgumentException("error.slcatcityfacilities.road_geometry");
        path.add(point.id()); expected.putIfAbsent(point.id(), point.revision());
    }
    /** 撤销最后一次选择，同时清理不再引用的预览修订。 */
    public void undo() {
        if (!path.isEmpty()) path.remove(path.size()-1);
        object=null;
        contourPick=-1;contour=List.of();axis=List.of();smooth=Set.of();
        expected.keySet().retainAll(path);
    }
}
