package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 基础连接器的可追溯国标预设；每个尺寸对应明确用途，不把颜色当成唯一规格。 */
public final class RoadStyles {
    public static final Map<String, RoadStyle> ALL = build();
    /** 固定目录不需要实例，用户自定义样式由独立值对象承载。 */
    private RoadStyles() {}
    /** 反向点选已有段时将左右带映射到其保存方向；对称样式原样返回，已知预设使用对应反向预设。 */
    public static RoadStyle reverse(RoadStyle style) {
        var bands=style.bands().stream().map(b->new RoadStyle.Band(b.width(),-b.offset(),b.dash(),b.gap(),b.rgb()))
                .sorted(java.util.Comparator.comparingInt(RoadStyle.Band::offset)).toList();
        if(style.id().contains("variable_direction")||style.id().contains("longitudinal_slow")) {
            String id=style.id().endsWith("left")?style.id().substring(0,style.id().length()-4)+"right":style.id().substring(0,style.id().length()-5)+"left";
            if(!style.id().startsWith("custom_"))return ALL.get(id);
            return new RoadStyle(id,bands,style.lane(),style.source());
        }
        if(bands.equals(style.bands()))return style;
        if(!style.id().startsWith("custom_"))for(var preset:ALL.values())if(preset.lane()==style.lane()&&preset.bands().equals(bands))return preset;
        return new RoadStyle(style.id(),bands,style.lane(),style.source());
    }
    /** 录入已核对条文的离散规格，顺序用于道路创造物品栏。 */
    private static Map<String, RoadStyle> build() {
        var result = new LinkedHashMap<String, RoadStyle>();
        single(result,"left_wait",150,500,500,0xffffff,true,"5.5.2 图10 PDF15；左弯待转区边界，文字箭头独立组合");
        for(int color:new int[]{0xffffff,0xffd52a})for(int width:new int[]{80,150})single(result,"intersection_"+(color==0xffffff?"white":"yellow")+"_"+width,width,2000,2000,color,true,"5.6.2 图11 PDF16；路口导向线");
        single(result,"lane_change",150,1000,1000,0xffffff,true,"5.7.2 图12 PDF17；换道线");
        single(result,"bus_bay_dashed",450,1000,1000,0xffffff,false,"5.11.3 图32 PDF25—28；港湾引道");
        single(result,"bus_bay_solid",450,0,0,0xffffff,false,"5.11.3 图32 PDF25—28；港湾外边缘");
        for(int width:new int[]{200,250})single(result,"dedicated_"+width,width,5000,1000,0xffffff,true,"6.9 图87—88 PDF63—64；公交、多乘员专用，文字独立");
        single(result,"exit_dashed",450,3000,3000,0xffffff,true,"6.12 图94 PDF69；出入口粗虚线");
        single(result,"exit_solid",450,0,0,0xffffff,true,"6.12 图94 PDF69；出入口粗实线");
        single(result,"no_parking_curb",150,0,0,0xffd52a,false,"6.3.1 图71 PDF54；缘石禁止停放");
        single(result,"no_long_parking_curb",150,1000,1000,0xffd52a,false,"6.3.2 图73 PDF55；缘石禁止长时停放");
        pair(result,"no_parking_road",50,50,0,0,0,0,0xffffff,false,"6.3.1 图72 PDF54；路面禁止停放，含端部短线");
        single(result,"no_long_parking_road",50,0,0,0xffffff,false,"6.3.2 图74 PDF55；路面禁止长时停放，含端部短线");
        single(result,"variable_direction_left",150,0,0,0xffffff,true,"6.10 图90 PDF65；内侧齿线30cm、45°、间距100cm");
        single(result,"variable_direction_right",150,0,0,0xffffff,true,"6.10 图90 PDF65；内侧齿线30cm、45°、间距100cm");
        single(result,"road_warning_zigzag",200,0,0,0xffffff,false,"5.15.7 图60 PDF48；白色实折线，60°，高度按现场");
        for(String side:new String[]{"left","right"}) {
            single(result,"longitudinal_slow_"+side,300,side.equals("left")?-200:200,1000,1000,0xffffff,false,"7.3.3 图104 PDF79；菱形块1m、间距1m、45°，距边线5cm");
            single(result,"longitudinal_slow_taper_"+side,300,side.equals("left")?-200:200,1000,1000,0xffffff,false,"7.3.3 图105 PDF80；30m渐变，10cm到30cm");
        }
        single(result,"toll_slow",450,500,400,0xffffff,false,"7.4 图107 PDF81；每组条数与组间距按表6");
        single(result,"transverse_slow",450,0,0,0xffffff,false,"7.3.2 图101 PDF77；组内净间距45cm，组间距按表5");
        single(result, "white_dashed", 150, 2000, 4000, 0xffffff, true, "5.2.2 图3；设计速度<60km/h");
        single(result, "white_dashed_fast", 150, 6000, 9000, 0xffffff, true, "5.2.2 图2；设计速度≥60km/h");
        single(result, "white_dashed_fast_short", 150, 3000, 9000, 0xffffff, true, "5.2.2 图2；设计速度≥60km/h");
        single(result, "white_solid", 150, 0, 0, 0xffffff, true, "5.4.2 图6；车行道边缘线");
        single(result, "white_thick_solid", 200, 0, 0, 0xffffff, true, "5.4.2 图6；车行道边缘线");
        single(result, "yellow_dashed", 150, 4000, 6000, 0xffd52a, true, "5.1.2 图1；可跨越对向分界线");
        single(result, "yellow_solid", 150, 0, 0, 0xffd52a, true, "5.4.2—5.4.3 图6；左侧边缘线");
        single(result, "white_edge_dashed", 150, 600, 300, 0xffffff, true, "5.4.2 图7；密虚线");
        single(result, "yellow_edge_dashed", 150, 600, 300, 0xffd52a, true, "5.4.2—5.4.3 图7；左侧密虚线");
        pair(result, "double_yellow", 150, 100, 0, 0, 0, 0, 0xffd52a, true, "6.1.2 图64；双黄实线");
        pair(result, "yellow_mixed", 150, 100, 0, 0, 4000, 6000, 0xffd52a, true, "6.1.3 图65；黄色虚实线，点选方向左实右虚");
        pair(result, "yellow_mixed_reverse", 150, 100, 4000, 6000, 0, 0, 0xffd52a, true, "6.1.3 图65；黄色虚实线，点选方向左虚右实");
        for (int dash : new int[]{2000, 3000, 6000}) {
            int gap = dash == 2000 ? 4000 : 9000;
            pair(result, "white_mixed_"+dash, 150, 100, 0, 0, dash, gap, 0xffffff, true, "6.2.3 图70；白色虚实线，点选方向左实右虚");
            pair(result, "white_mixed_reverse_"+dash, 150, 100, dash, gap, 0, 0, 0xffffff, true, "6.2.3 图70；白色虚实线，点选方向左虚右实");
        }
        pair(result, "stop_yield", 200, 200, 0, 0, 0, 0, 0xffffff, false, "6.5.1.2 图76；双线部分，停字独立放置");
        pair(result, "slow_yield", 200, 200, 600, 200, 600, 200, 0xffffff, false, "6.5.2.2 图77；双线部分，倒三角独立放置");
        for (int width : new int[]{200, 300, 400})
            single(result, "stop_" + width, width, 0, 0, 0xffffff, false, "6.4 图75；停止线");
        for (int dash : new int[]{2000, 3000, 6000}) {
            String id = "tidal_" + dash;
            result.put(id, new RoadStyle(id, List.of(new RoadStyle.Band(150, -125, dash, dash == 2000 ? 4000 : 9000, 0xffd52a),
                    new RoadStyle.Band(150, 125, dash, dash == 2000 ? 4000 : 9000, 0xffd52a)), true, "GB 5768.3—2025 5.3.2 图4；净距100mm"));
        }
        return java.util.Collections.unmodifiableMap(result);
    }
    /** 添加单线预设，毫米参数未经比例推算；来源在 UI 和验收记录中可追溯。 */
    private static void single(Map<String, RoadStyle> out, String id, int width, int dash, int gap, int color, boolean lane, String source) {
        out.put(id, new RoadStyle(id, List.of(new RoadStyle.Band(width, 0, dash, gap, color)), lane, "GB 5768.3—2025 " + source));
    }
    /** 偏移的专用线带与普通参考线分开；偏移仍按点选方向记录左右。 */
    private static void single(Map<String,RoadStyle> out,String id,int width,int offset,int dash,int gap,int color,boolean lane,String source){out.put(id,new RoadStyle(id,List.of(new RoadStyle.Band(width,offset,dash,gap,color)),lane,"GB 5768.3—2025 "+source));}
    /** 两带共用参考曲线，净距与线宽分开录入；虚实两侧由点选方向明确区分。 */
    private static void pair(Map<String, RoadStyle> out, String id, int width, int space, int leftDash, int leftGap,
            int rightDash, int rightGap, int color, boolean lane, String source) {
        int offset = (width + space) / 2;
        out.put(id, new RoadStyle(id, List.of(new RoadStyle.Band(width, -offset, leftDash, leftGap, color),
                new RoadStyle.Band(width, offset, rightDash, rightGap, color)), lane, "GB 5768.3—2025 " + source));
    }
}
