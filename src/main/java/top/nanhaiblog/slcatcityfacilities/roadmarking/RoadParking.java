package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.util.*;

/** 停车位仅生成独立地面轮廓，成排格通过实际角点身份共用边，不读取停车场容量或收费。 */
public final class RoadParking {
    /** 总体长宽由场地配置，不能称为国标统一尺寸；角度 0 为平行，30—60 为倾斜，90 为垂直。 */
    public record Settings(int width,int length,int angle,int count,boolean custom) {
        /** 单轮最多 64 格，限制新角点和预览预算；无效尺寸不生成部分行。 */
        public Settings {if(width<600||width>20000||length<1000||length>30000||count<1||count>64||angle<0||angle>90||!custom&&angle!=0&&angle!=90&&(angle<30||angle>60))throw invalid();}
        /** 默认入口选择已核对的标准排布角度，自定义须由设置页明确选择。 */
        public Settings(int width,int length,int angle,int count) {this(width,length,angle,count,false);}
        /** 常用场地初值不冒充 GB 5768.3 对所有车位固定规定的长宽。 */
        public static Settings defaults() {return new Settings(2500,5000,90,1);}
    }
    /** 纯排布算法不保存档案。 */
    private RoadParking() {}
    /** 第一格固定入口中点及行向，第三点确定内部侧；整行按行向扩展，0 度平行位另按长边排列。 */
    public static List<List<RoadVector>> layout(RoadVector a,RoadVector b,RoadVector inside,Settings settings) {
        double distance=a.distance(b);if(distance<.001)throw invalid();
        double ux=(b.x()-a.x())/distance,uz=(b.z()-a.z())/distance;
        double side=Math.signum(ux*(inside.z()-a.z())-uz*(inside.x()-a.x()));if(side==0)throw invalid();
        double radians=Math.toRadians(settings.angle),stride=settings.angle==0?settings.length/1000.0:settings.width/1000.0/Math.sin(radians);
        double dx=settings.angle==0?-uz*side*settings.width/1000.0:(ux*Math.cos(radians)-uz*side*Math.sin(radians))*settings.length/1000.0;
        double dz=settings.angle==0?ux*side*settings.width/1000.0:(uz*Math.cos(radians)+ux*side*Math.sin(radians))*settings.length/1000.0;
        var start=a.lerp(b,.5).add(-ux*stride/2,0,-uz*stride/2);var result=new ArrayList<List<RoadVector>>();
        for(int i=0;i<settings.count;i++) {
            var left=start.add(ux*stride*i,0,uz*stride*i);var right=start.add(ux*stride*(i+1),0,uz*stride*(i+1));
            var outline=List.of(left,right,right.add(dx,0,dz),left.add(dx,0,dz));RoadPolygon.validate(outline);result.add(outline);
        }
        return List.copyOf(result);
    }
    /** 从当前四角反算实际单格规格供编辑；共享点移动后的测量成为新草稿初值。 */
    public static Settings measure(RoadRegion region,RoadGraph graph) {
        var outline=region.outline(graph);
        var a=outline.get(0);var b=outline.get(1);var c=outline.get(3);double edge=a.distance(b),depth=a.distance(c);
        boolean custom=region.parameters().custom()||region.parking().custom();
        if(region.parking().angle()==0)return new Settings((int)Math.round(depth*1000),(int)Math.round(edge*1000),0,1,custom);
        double cosine=((b.x()-a.x())*(c.x()-a.x())+(b.z()-a.z())*(c.z()-a.z()))/(edge*depth);
        int angle=(int)Math.round(Math.toDegrees(Math.acos(Math.max(-1,Math.min(1,cosine)))));angle=Math.min(90,angle);
        custom|=angle!=90&&(angle<30||angle>60);
        return new Settings((int)Math.round(edge*Math.sin(Math.toRadians(angle))*1000),(int)Math.round(depth*1000),angle,1,custom);
    }
    /** 返回可翻译的排布错误；已有行和独立文字图形均保持不变。 */
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("error.slcatcityfacilities.road_geometry");}
}
