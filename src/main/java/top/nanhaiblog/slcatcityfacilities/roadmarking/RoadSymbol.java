package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.util.List;
import java.util.UUID;

/** 独立箭头对象：第一点定义整体外框中心，第二点仅定义方向，距离不缩放。 */
public record RoadSymbol(UUID id, UUID anchor, UUID direction, RoadArrows.Kind kind, RoadArrows.Size size,RoadGraphics.Kind graphic,RoadGraphics.Settings settings,long revision) {
    /** 符号必须引用两个不同点并选择已核对的离散规格。 */
    public RoadSymbol {
        if (id == null || anchor == null || direction == null || anchor.equals(direction) || (kind==null)==(graphic==null) || size == null || revision < 0)
            throw new IllegalArgumentException("error.slcatcityfacilities.road_geometry");
        if(graphic!=null){settings=settings==null?RoadGraphics.Settings.defaults(graphic):settings;settings.validate(graphic);}
        else if(settings!=null)throw new IllegalArgumentException("error.slcatcityfacilities.road_geometry");
    }
    /** 兼容既有箭头和旧存档调用，图形定义与箭头规格互斥。 */
    public RoadSymbol(UUID id,UUID anchor,UUID direction,RoadArrows.Kind kind,RoadArrows.Size size,long revision){this(id,anchor,direction,kind,size,null,null,revision);}
    /** 返回稳定物品后缀供编辑与拆除列表使用，不让玩家读取内部 UUID。 */
    public String tool(){return graphic==null?"arrow_"+kind.name().toLowerCase(java.util.Locale.ROOT):"graphic_"+graphic.name().toLowerCase(java.util.Locale.ROOT);}
    /** 共享点移动只更新修订，保留所有独立图形类型与规格。 */
    public RoadSymbol revised(long revision){return new RoadSymbol(id,anchor,direction,kind,size,graphic,settings,revision);}
    /** 将标准轮廓旋转至两点方向；长度不缩放，高度参考沿两点坡度延伸，供连续台阶逐格映射。 */
    public List<RoadVector> outline(RoadGraph graph) {
        if(graphic!=null){
            var vertices=paints(graph).stream().flatMap(p->p.vertices().stream()).toList();
            double minX=vertices.stream().mapToDouble(RoadVector::x).min().orElseThrow(),maxX=vertices.stream().mapToDouble(RoadVector::x).max().orElseThrow();
            double minZ=vertices.stream().mapToDouble(RoadVector::z).min().orElseThrow(),maxZ=vertices.stream().mapToDouble(RoadVector::z).max().orElseThrow();double y=graph.point(anchor).position().y();
            return List.of(new RoadVector(minX,y,minZ),new RoadVector(maxX,y,minZ),new RoadVector(maxX,y,maxZ),new RoadVector(minX,y,maxZ));
        }
        var a = graph.point(anchor).position(); var b = graph.point(direction).position(); double length = a.distance(b);
        if (length < .001) throw new IllegalArgumentException("error.slcatcityfacilities.road_geometry");
        double dx=(b.x()-a.x())/length,dz=(b.z()-a.z())/length;
        double slope=(b.y()-a.y())/length;
        return RoadArrows.outline(kind,size).stream().map(p -> new RoadVector(a.x()-dz*p.x()-dx*p.z(),a.y()-p.z()*slope,a.z()+dx*p.x()-dz*p.z())).toList();
    }
    /** 图形按定位中心、方向和坡度映射，保留每片颜色与孔洞；服务端只同步定义及两个位置。 */
    public List<RoadRegionGeometry.Paint> paints(RoadGraph graph) {
        if(graphic==null)return RoadPolygon.triangles(outline(graph)).stream().map(p->new RoadRegionGeometry.Paint(p,0xffffff)).toList();
        var a=graph.point(anchor).position();var b=graph.point(direction).position();double distance=a.distance(b);
        if(distance<.001)throw new IllegalArgumentException("error.slcatcityfacilities.road_geometry");
        double dx=(b.x()-a.x())/distance,dz=(b.z()-a.z())/distance,slope=(b.y()-a.y())/distance;
        return RoadGraphics.paints(graphic,settings,size).stream().map(p->new RoadRegionGeometry.Paint(p.vertices().stream().map(v->RoadText.transform(a,dx,dz,v.x(),v.z(),slope)).toList(),p.color())).toList();
    }
}
