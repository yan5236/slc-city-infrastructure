package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.util.*;

/** 标准重复放置仅生成独立段或图形，保存后仍按普通对象编辑和拆除，不引入模板实体。 */
public final class RoadRepeat {
    /** 已核对重复间距的放置操作，与生成后对象类型分开。 */
    public enum Kind {DISTANCE_CHEVRON,DISTANCE_SEMICIRCLE,SHARED_BICYCLE,SMALL_BUMP,TRANSVERSE_GENERAL,TRANSVERSE_DESCENT,TOLL}
    /** 数量表示组数；明确自定义模式才能偏离规定的组数或间距。 */
    public record Settings(int count,int gap,boolean custom) {
        /** 重复生成有界，间距按毫米保存，不接受零或负数。 */
        public Settings{if(count<1||count>64||gap<100||gap>75000)throw invalid();}
        /** 给定场地默认组数，标准表格型间距仍取固定表值，gap 仅用于可选场地间距。 */
        public static Settings defaults(Kind kind){return switch(kind){case DISTANCE_CHEVRON->new Settings(2,50000,false);case DISTANCE_SEMICIRCLE->new Settings(3,50000,false);case SHARED_BICYCLE->new Settings(3,30000,false);case SMALL_BUMP->new Settings(5,600,false);case TRANSVERSE_GENERAL->new Settings(3,32000,false);case TRANSVERSE_DESCENT->new Settings(10,17000,false);case TOLL->new Settings(5,5000,false);};}
        /** 各类型按对应条款检查实际可编辑项，不把所有重复场景误当作等距阵列。 */
        public void validate(Kind kind){if(custom)return;boolean valid=switch(kind){case DISTANCE_CHEVRON->count==2&&gap==50000;case DISTANCE_SEMICIRCLE->gap==50000;case SHARED_BICYCLE->gap>=15000&&gap<=75000;case SMALL_BUMP->gap==600;case TRANSVERSE_GENERAL->count<=3&&gap==32000;case TRANSVERSE_DESCENT->count<=10;case TOLL->count>=5&&count<=12;};if(!valid)throw invalid();}
    }
    /** 两点坐标与实际对象类型，不保存重复模板或额外绑定。 */
    public record Placement(RoadVector a,RoadVector b,RoadStyle style,RoadGraphics.Kind graphic) {}
    /** 纯布局目录无需实例。 */
    private RoadRepeat() {}
    /** 图形沿点选行驶方向排列，横向线组沿首边法线前进；坡度参考随整体方向线性延伸。 */
    public static List<Placement> layout(Kind kind,Settings settings,RoadVector a,RoadVector b) {
        settings.validate(kind);double distance=a.distance(b);if(distance<.001)throw invalid();double dx=(b.x()-a.x())/distance,dz=(b.z()-a.z())/distance;
        var out=new ArrayList<Placement>();double offset=0;
        int[] descent={17000,20000,23000,26000,28000,30000,32000,32000,32000},toll={5000,9000,13000,17000,20000,23000,26000,28000,30000,32000,32000};
        for(int group=0;group<settings.count;group++) {
            if(kind==Kind.TRANSVERSE_GENERAL||kind==Kind.TRANSVERSE_DESCENT||kind==Kind.TOLL) {
                int rows=kind==Kind.TOLL?group<2?1:group<6?2:3:kind==Kind.TRANSVERSE_DESCENT&&group>=6?3:2;
                for(int row=0;row<rows;row++){double d=offset+row*.9;out.add(new Placement(a.add(-dz*d,0,dx*d),b.add(-dz*d,0,dx*d),RoadStyles.ALL.get(kind==Kind.TOLL?"toll_slow":"transverse_slow"),null));}
                if(group+1<settings.count)offset+=(settings.custom?settings.gap:kind==Kind.TRANSVERSE_GENERAL?32000:kind==Kind.TOLL?toll[Math.min(group,toll.length-1)]:descent[Math.min(group,descent.length-1)])/1000.0+(rows-1)*.9+.45;
            } else {
                RoadGraphics.Kind graphic=switch(kind){case DISTANCE_CHEVRON->RoadGraphics.Kind.DISTANCE_CHEVRON;case DISTANCE_SEMICIRCLE->RoadGraphics.Kind.DISTANCE_SEMICIRCLE;case SHARED_BICYCLE->RoadGraphics.Kind.SHARED_BICYCLE;case SMALL_BUMP->RoadGraphics.Kind.BUMP_SMALL;default->throw invalid();};
                for(int pair=0;pair<(kind==Kind.DISTANCE_CHEVRON?2:1);pair++) {
                    double d=offset+pair*5;var p=kind==Kind.SMALL_BUMP?a.add(-dz*d,0,dx*d):a.add(dx*d,(b.y()-a.y())/distance*d,dz*d);
                    out.add(new Placement(p,p.add(dx,(b.y()-a.y())/distance,dz),null,graphic));
                }
                offset+=settings.gap/1000.0;
            }
        }
        return List.copyOf(out);
    }
    /** 无效布局不产生任何对象或共享点。 */
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("error.slcatcityfacilities.road_geometry");}
}
