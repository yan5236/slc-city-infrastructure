package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.awt.BasicStroke;
import java.awt.Shape;
import java.awt.geom.*;
import java.util.*;

/** 独立地面图形目录；整数毫米规格与来源分开，含孔图案不能被普通轮廓三角化填实。 */
public final class RoadGraphics {
    /** 图形独立物品，组合实例的文字仍由文字物品分别放置。 */
    public enum Kind {
        CROSSWALK_WARNING(1500,3000,"5.8.6 图15 PDF18"),DISTANCE_CHEVRON(3000,2598,"5.9.2a 图18 PDF19；长度由3m横宽和60°计算，毫米取整"),DISTANCE_SEMICIRCLE(600,300,"5.9.2b 图19 PDF19"),
        YIELD_TRIANGLE(1200,3000,"6.5.2.2 图77 PDF58"),CENTER_CIRCLE(1200,1200,"6.7.2 图82 PDF60"),CENTER_DIAMOND(1500,1500,"6.7.2 图83 PDF61"),
        BICYCLE(1500,1100,"5.15.2 图51 PDF44"),SHARED_BICYCLE(1500,2400,"5.15.3 图54 PDF45"),E_BICYCLE(1500,1100,"5.15.4 图56 PDF46"),
        PEDESTRIAN(1000,1800,"5.15.5 图57 PDF47"),ACCESSIBLE(1500,1800,"5.15.6 图59 PDF48"),SMALL_ARROW(300,2500,"5.15.2 图52 PDF44"),PEDESTRIAN_ARROW(150,1000,"5.8.8 图17 PDF19"),
        BUMP_LARGE(1800,1800,"5.12.2 图35 PDF30"),BUMP_SMALL(300,450,"5.12.2 图37 PDF32"),BUMP_WARNING(2400,30000,"5.12.5 图40 PDF34"),
        RAIL_CROSS(3000,6000,"7.6.1 图110 PDF84"),PROHIBIT_U_TURN(2800,3000,"6.11 图92 PDF67"),PROHIBIT_LEFT(2800,3000,"6.11 图93 PDF68"),PROHIBIT_RIGHT(2800,3000,"6.11 图93 PDF68");
        public final int width,length;public final String source;
        /** 保存录入尺寸与可追溯章节，场地可变尺寸不冒充固定国标尺寸。 */
        Kind(int width,int length,String source){this.width=width;this.length=length;this.source="GB 5768.3—2025 "+source;}
        /** 禁止转向的箭头保持四档离散规格，叉号作为同一独立图形的一部分。 */
        public boolean prohibition(){return name().startsWith("PROHIBIT_");}
    }
    /** 图形米制外框；方向参考点间距离不影响规格。 */
    public record Settings(int width,int length,boolean custom) {
        /** 自定义也有尺寸预算，禁止零面积、负数和无限工作量。 */
        public Settings {if(width<100||width>20000||length<100||length>30000)throw invalid();}
        /** 取得图示固定尺寸或明确的场地默认值，后者只核验条文允许范围。 */
        public static Settings defaults(Kind kind){return new Settings(kind.width,kind.length,false);}
        /** 国标图示固定规格禁止任意插值；中心圈和图形宽度按条文接受场地范围。 */
        public void validate(Kind kind) {
            if(custom||kind.prohibition())return;
            boolean allowed=switch(kind) {
                case CENTER_CIRCLE->width==length&&width>=1200;
                case CENTER_DIAMOND->width==length&&width>=1500;
                case BICYCLE,E_BICYCLE,ACCESSIBLE->width%100==0&&length==Math.round((double)width*kind.length/kind.width);
                case SHARED_BICYCLE->width%100==0&&width>=500&&length==Math.round((double)width*kind.length/kind.width);
                case PEDESTRIAN->length==Math.round((double)width*kind.length/kind.width);
                default->width==kind.width&&length==kind.length;
            };
            if(!allowed)throw invalid();
        }
    }
    private static final Map<String,List<RoadRegionGeometry.Paint>> CACHE=new HashMap<>();
    /** 图案值对象不保存世界或服务器。 */
    private RoadGraphics() {}
    /** 按实际外框生成红边与白底不重叠的限速椭圆，长短轴比例由文字用途统一核验。 */
    public static List<RoadRegionGeometry.Paint> speedSign(double width,double length) {
        var outer=new Ellipse2D.Double(-width/2,-length/2,width,length);double border=width*.08;
        var inner=new Ellipse2D.Double(-width/2+border,-length/2+border,width-border*2,length-border*2);var ring=new Area(outer);ring.subtract(new Area(inner));
        var out=new ArrayList<RoadRegionGeometry.Paint>();for(var p:RoadAreaMesh.polygons(ring))out.add(new RoadRegionGeometry.Paint(p,0xde2626));for(var p:RoadAreaMesh.polygons(new Area(inner)))out.add(new RoadRegionGeometry.Paint(p,0xffffff));return List.copyOf(out);
    }
    /** 固定平面图案按类型和规格复用；有限缓存最多 256 项，参数变化才重建标准库几何。 */
    public static synchronized List<RoadRegionGeometry.Paint> paints(Kind kind,Settings settings,RoadArrows.Size arrowSize) {
        settings.validate(kind);String key=kind+":"+settings+":"+arrowSize;var saved=CACHE.get(key);if(saved!=null)return saved;
        Area area=shape(kind,settings,arrowSize);var bounds=area.getBounds2D();
        area.transform(AffineTransform.getTranslateInstance(-bounds.getCenterX(),-bounds.getCenterY()));
        int color=kind.prohibition()?0xffd52a:0xffffff;
        var result=RoadAreaMesh.polygons(area).stream().map(p->new RoadRegionGeometry.Paint(p,color)).toList();
        if(CACHE.size()>=256)CACHE.clear();CACHE.put(key,result);return result;
    }
    /** 构建实画图案；标准库交并差保留环与车轮孔，条纹相位固定在局部原点。 */
    private static Area shape(Kind kind,Settings settings,RoadArrows.Size size) {
        double w=settings.width/1000.0,l=settings.length/1000.0;var result=new Area();
        switch(kind) {
            case CROSSWALK_WARNING->{result=ring(polygon(0,-l/2,w/2,0,0,l/2,-w/2,0),.2);}
            case YIELD_TRIANGLE->{
                result=new Area(polygon(-w/2,-l/2,w/2,-l/2,0,l/2));double edge=.15*Math.sqrt(1+w*w/(4*l*l)),top=-l/2+.4;
                double innerWidth=w/2*(l/2-top)/l-edge;result.subtract(new Area(polygon(-innerWidth,top,innerWidth,top,0,l/2-edge*2*l/w)));
            }
            case DISTANCE_CHEVRON->{double h=w*Math.sqrt(3)/2,dx=.4*Math.sqrt(3)/2;result.add(new Area(polygon(-w/2,h/2,0,-h/2,w/2,h/2,w/2-dx,h/2-.2,0,-h/2+.8,-w/2+dx,h/2-.2)));}
            case DISTANCE_SEMICIRCLE->{result.add(new Area(new Arc2D.Double(-w/2,-l,w,2*l,0,180,Arc2D.PIE)));}
            case CENTER_CIRCLE,CENTER_DIAMOND->{
                Shape outer=kind==Kind.CENTER_CIRCLE?new Ellipse2D.Double(-w/2,-l/2,w,l):polygon(0,-l/2,w/2,0,0,l/2,-w/2,0);
                result=ring(outer,.15);var stripes=new Area();
                for(double t=-w-l;t<w+l;t+=.5)stripes.add(stroke(path(-w-l,t-w-l,w+l,t+w+l),.15));
                stripes.intersect(new Area(outer));result.add(stripes);
                if(kind==Kind.CENTER_DIAMOND)for(int quarter=0;quarter<4;quarter++){
                    var arrow=stroke(path(-1,-.5,0,-.5,0,.5),.15);arrow.add(new Area(polygon(-.25,.15,0,.65,.25,.15)));
                    double angle=Math.PI/4+quarter*Math.PI/2;var transform=AffineTransform.getRotateInstance(angle);transform.translate(0,l/2+.8);arrow.transform(transform);result.add(arrow);
                }
            }
            case BICYCLE,SHARED_BICYCLE,E_BICYCLE,PEDESTRIAN,ACCESSIBLE->{result=RoadGraphicPeople.shape(kind,w,l);}
            case SMALL_ARROW,PEDESTRIAN_ARROW->{result.add(new Area(polygon(-w/6,l/2,w/6,l/2,w/6,-l/10,w/2,-l/10,0,-l/2,-w/2,-l/10,-w/6,-l/10)));}
            case BUMP_SMALL->{result.add(new Area(polygon(-w/2,-l/2,w/2,-l/2,0,l/2)));}
            case BUMP_LARGE->{result=new Area(polygon(-w/2,l/2,0,-l/2,w/2,l/2));double edge=.3*Math.sqrt(1+w*w/(4*l*l));result.subtract(new Area(polygon(-w/2+edge,l/2,0,-l/2+edge*2*l/w,w/2-edge,l/2)));result.add(new Area(polygon(-.15,l/2,.15,l/2,0,-l/2)));}
            case BUMP_WARNING->{double[] positions={0,6.1,11.5,16.4,20.6,24.3,27.3,29.7};for(int i=0;i<8;i++){double line=(i+1)*.3;result.add(new Area(new Rectangle2D.Double(-line/2,-positions[i],line,.3)));}}
            case RAIL_CROSS->{result=new Area(new BasicStroke(.4f,BasicStroke.CAP_BUTT,BasicStroke.JOIN_MITER).createStrokedShape(path(-w/2,-l/2,w/2,l/2)));result.add(new Area(new BasicStroke(.4f,BasicStroke.CAP_BUTT,BasicStroke.JOIN_MITER).createStrokedShape(path(w/2,-l/2,-w/2,l/2))));}
            case PROHIBIT_U_TURN,PROHIBIT_LEFT,PROHIBIT_RIGHT->{
                var arrow=RoadArrows.outline(kind==Kind.PROHIBIT_U_TURN?RoadArrows.Kind.U_TURN:kind==Kind.PROHIBIT_LEFT?RoadArrows.Kind.LEFT:RoadArrows.Kind.RIGHT,size);
                var p=new Path2D.Double();p.moveTo(arrow.get(0).x(),arrow.get(0).z());for(int i=1;i<arrow.size();i++)p.lineTo(arrow.get(i).x(),arrow.get(i).z());p.closePath();result.add(new Area(p));
                var b=p.getBounds2D();double x=b.getMinX()-.5-b.getWidth()/2,h=b.getHeight()/2,strokeWidth=size.stem/100.0;
                var cross=stroke(path(-b.getWidth()/2,-h,b.getWidth()/2,h),strokeWidth);cross.add(stroke(path(b.getWidth()/2,-h,-b.getWidth()/2,h),strokeWidth));
                var bounds=cross.getBounds2D();cross.transform(AffineTransform.getScaleInstance(b.getWidth()/bounds.getWidth(),b.getHeight()/bounds.getHeight()));cross.transform(AffineTransform.getTranslateInstance(x,0));result.add(cross);
            }
        }
        if(settings.custom&&!kind.prohibition()){var bounds=result.getBounds2D();result.transform(AffineTransform.getScaleInstance(w/bounds.getWidth(),l/bounds.getHeight()));}
        return result;
    }
    /** 建立局部闭合轮廓，多边形坐标始终按米保存。 */
    static Path2D.Double polygon(double... coordinates){var path=path(coordinates);path.closePath();return path;}
    /** 建立不闭合折线，标准库负责端帽和拐角连接。 */
    static Path2D.Double path(double... coordinates){var result=new Path2D.Double();result.moveTo(coordinates[0],coordinates[1]);for(int i=2;i<coordinates.length;i+=2)result.lineTo(coordinates[i],coordinates[i+1]);return result;}
    /** 沿中心路径生成定宽涂料，先取 Area 联合避免同一物体交叠闪烁。 */
    static Area stroke(Shape shape,double width){return new Area(new BasicStroke((float)width,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND).createStrokedShape(shape));}
    /** 闭合外边界向内描边，实画不扩展声明的外框。 */
    static Area ring(Shape outer,double width){var result=stroke(outer,width*2);result.intersect(new Area(outer));return result;}
    /** 规格异常整次拒绝，不自动切到自定义。 */
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("error.slcatcityfacilities.road_geometry");}
}
