package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.util.*;

/** 横道、导流区和网状线的独立定义；点引用与生成条纹分开，拆除不删除公共点。 */
public record RoadRegion(UUID id, Kind kind, List<UUID> points, List<UUID> axis, Parameters parameters, RoadParking.Settings parking, Set<UUID> smooth,long revision) {
    /** 三点区域与任意轮廓区域分开选择，禁止以黄色旧习惯代替本版白色网状线。 */
    public enum Kind {
        CROSSWALK, BICYCLE_CROSSWALK,HATCH_WHITE, HATCH_YELLOW, GRID, GRID_CROSS, V_HATCH_WHITE, V_HATCH_YELLOW, PARKING, PARKING_OPEN,PARKING_DASHED,PARKING_TIMED,PARKING_GAP;
        /** V 型以最后两个独立参考点确定轴线，其他区域使用首边方向。 */
        public boolean chevron() {return this==V_HATCH_WHITE||this==V_HATCH_YELLOW;}
        /** 导流轮廓采用任意凹形，横道与网状线仍用三点定义。 */
        public boolean contour() {return this==HATCH_WHITE||this==HATCH_YELLOW||chevron()||this==PARKING_GAP;}
        /** 两种停车位区别仅在入口横线，定位点一直保留，单格按入口两点独立拆除。 */
        public boolean parking() {return this==PARKING||this==PARKING_OPEN||this==PARKING_DASHED||this==PARKING_TIMED;}
    }
    /** 整数毫米规格；自定义必须显式标识，标准模式只接受已核对的范围。 */
    public record Parameters(int width,int gap,int border,boolean custom) {
        /** 限制实际图案的最小间距和尺寸，不能通过自定义绕过采样预算。 */
        public Parameters {if(width<60||width>5000||gap<100||gap>20000||border<60||border>500)throw invalid();}
        /** 按区域用途取得明确基础预设，不将网状线改为黄色。 */
        public static Parameters defaults(Kind kind) {
            if(kind==Kind.BICYCLE_CROSSWALK)return new Parameters(100,1000,100,false);
            if(kind==Kind.PARKING_GAP)return new Parameters(100,1000,100,false);
            return kind.parking()?new Parameters(100,1000,100,false):kind==Kind.GRID?new Parameters(100,1000,200,false):kind==Kind.GRID_CROSS?new Parameters(400,1000,400,false)
                    :new Parameters(400,kind==Kind.CROSSWALK?600:1000,150,false);
        }
        /** 核验该类型的标准离散宽度和范围；标准未规定的参数不冒充标准数值。 */
        public void validate(Kind kind) {
            if(custom)return;
            boolean valid=kind==Kind.BICYCLE_CROSSWALK?width>=80&&width<=100&&gap==1000:kind==Kind.PARKING_GAP?width>=60&&width<=100&&gap==1000
                    :kind.parking()?width>=60&&width<=100&&border==width&&(kind!=Kind.PARKING_TIMED||width==100):kind==Kind.GRID?width==100&&border==200&&gap>=1000&&gap<=5000
                    :kind==Kind.CROSSWALK?(width==400||width==450)&&gap>=600&&gap<=800
                    :kind==Kind.GRID_CROSS?(width==400||width==450)&&border==width
                    :(width==400||width==450)&&gap==1000||width==300&&gap==2000;
            if(!valid)throw invalid();
        }
    }
    /** 复制点序并拒绝重复引用，区域有效性在关联图中进一步检查。 */
    public RoadRegion {
        if(id==null||kind==null||points==null||revision<0||points.size()<3||points.size()>128||new HashSet<>(points).size()!=points.size())throw invalid();
        points=List.copyOf(points);
        axis=axis==null?List.of():List.copyOf(axis);parameters=parameters==null?Parameters.defaults(kind):parameters;
        smooth=smooth==null?Set.of():Set.copyOf(smooth);
        if(!points.containsAll(smooth)||!kind.contour()&&!smooth.isEmpty())throw invalid();
        if(kind.chevron()&&axis.size()!=2||!axis.isEmpty()&&(axis.size()!=2||axis.get(0).equals(axis.get(1))))throw invalid();
        parameters.validate(kind);
        if(kind.parking()){parking=parking==null?RoadParking.Settings.defaults():parking;if(parking.count()!=1)throw invalid();}
        else if(parking!=null)throw invalid();
    }
    /** 旧区域和普通参数调用不启用平滑；缺少字段的旧档案也由主构造器兼容。 */
    public RoadRegion(UUID id,Kind kind,List<UUID> points,List<UUID> axis,Parameters parameters,RoadParking.Settings parking,long revision) {
        this(id,kind,points,axis,parameters,parking,Set.of(),revision);
    }
    /** 非车位兼容构造器保持旧区域布局；车位专用创建入口另传入实际尺寸与排列形式。 */
    public RoadRegion(UUID id,Kind kind,List<UUID> points,List<UUID> axis,Parameters parameters,long revision) {
        this(id,kind,points,axis,parameters,null,revision);
    }
    /** 创建工具点序时，V 型最后两点作为轴参考，允许复用轮廓点但不改变轮廓次序。 */
    public RoadRegion(UUID id,Kind kind,List<UUID> selected,long revision) {
        this(id,kind,kind.chevron()&&selected.size()>=5?selected.subList(0,selected.size()-2):selected,
                kind.chevron()&&selected.size()>=5?selected.subList(selected.size()-2,selected.size()):List.of(),Parameters.defaults(kind),null,revision);
    }
    /** 所有实际定义引用用于共享点移动、强拆、权限和修订冲突；轴点不应被漏掉。 */
    public List<UUID> refs() {var result=new LinkedHashSet<>(points);result.addAll(axis);return List.copyOf(result);}
    /** 返回实际覆盖轮廓；横道允许斜交，网状线由第三点到首边的垂距形成矩形。 */
    public List<RoadVector> outline(RoadGraph graph) {
        var vertices=points.stream().map(id->graph.point(id).position()).toList();
        if(kind.contour())return RoadContour.outline(points,smooth,graph);
        if(kind.parking()){RoadPolygon.validate(vertices);if(vertices.size()!=4)throw invalid();return vertices;}
        if(vertices.size()!=3)throw invalid();
        var a=vertices.get(0);var b=vertices.get(1);var c=vertices.get(2);double edge=a.distance(b);if(edge<.001)throw invalid();
        double dx=c.x()-a.x(),dy=c.y()-a.y(),dz=c.z()-a.z();
        if(kind!=Kind.CROSSWALK){double t=(dx*(b.x()-a.x())+dz*(b.z()-a.z()))/(edge*edge);dx-=t*(b.x()-a.x());dy-=t*(b.y()-a.y());dz-=t*(b.z()-a.z());}
        double width=Math.hypot(dx,dz);if(width<.001)throw invalid();
        if(kind==Kind.CROSSWALK && !parameters.custom && (width<2-1e-6||Math.abs(width-Math.rint(width))>1e-4
                || Math.abs((dx*(b.x()-a.x())+dz*(b.z()-a.z()))/(edge*width))>.500001))throw invalid();
        if(kind==Kind.GRID_CROSS && !parameters.custom && Math.max(edge,width)>12+1e-6)throw invalid();
        if(kind==Kind.BICYCLE_CROSSWALK&&!parameters.custom&&width<2-1e-6)throw invalid();
        var result=List.of(a,b,b.add(dx,dy,dz),a.add(dx,dy,dz));RoadPolygon.validate(result);return result;
    }
    /** 仅横道和导流区遮盖同路面纵向线；网状线保留已有车道线。 */
    public boolean masksLanes() { return kind==Kind.CROSSWALK||kind.contour()&&kind!=Kind.PARKING_GAP; }
    /** 参数无效时保留整份草稿，不把超限区域自动改成其他规格。 */
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("error.slcatcityfacilities.road_geometry");}
}
