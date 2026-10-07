package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.awt.geom.*;

/** 图 51、54、56、57、59 的车辆与人形构件；无文字字体依赖，轮廓由米制宽长映射。 */
final class RoadGraphicPeople {
    /** 独立图案构建工具无需实例。 */
    private RoadGraphicPeople() {}
    /** 按已读原图的构件位置建立图案，再按场地宽度和排版长宽映射，方向由符号定义处理。 */
    static Area shape(RoadGraphics.Kind kind,double width,double length) {
        var area=new Area();
        if(kind==RoadGraphics.Kind.PEDESTRIAN) {
            area.add(new Area(new Ellipse2D.Double(.35,0,.3,.3)));
            area.add(new Area(RoadGraphics.polygon(.4,.35,.62,.35,.62,1.0,.45,1.2,.34,1.0,.34,.63)));
            area.add(RoadGraphics.stroke(RoadGraphics.path(.4,.44,.22,.7,0,.79),.12));area.add(RoadGraphics.stroke(RoadGraphics.path(.61,.43,.77,.69,.77,.83),.12));
            area.add(RoadGraphics.stroke(RoadGraphics.path(.45,1.0,.22,1.3,.15,1.55),.15));area.add(RoadGraphics.stroke(RoadGraphics.path(.55,1.0,.56,1.21,.75,1.56),.15));
        } else if(kind==RoadGraphics.Kind.ACCESSIBLE) {
            area.add(new Area(new Ellipse2D.Double(.47,0,.22,.22)));
            area.add(RoadGraphics.stroke(new Arc2D.Double(.18,.48,.8,1.0,60,-270,Arc2D.OPEN),.09));
            area.add(new Area(RoadGraphics.polygon(.43,.27,.62,.27,.59,.92,.29,.92,.15,1.5,0,1.46,.16,.75,.39,.75)));
            area.add(RoadGraphics.stroke(RoadGraphics.path(.15,.54,.55,.54),.085));
        } else {
            area.add(RoadGraphics.ring(new Ellipse2D.Double(0,.47,.36,.36),.045));
            area.add(RoadGraphics.ring(new Ellipse2D.Double(.62,.47,.36,.36),.045));
            if(kind==RoadGraphics.Kind.E_BICYCLE) {
                area.add(RoadGraphics.stroke(RoadGraphics.path(.18,.65,.32,.14,.41,.14,.42,.05,.5,.05),.045));
                area.add(new Area(RoadGraphics.polygon(.35,.3,.5,.56,.54,.58,.7,.38,.92,.38,.92,.27,.55,.27,.55,.37,.62,.5,.56,.62,.49,.62)));
                area.add(RoadGraphics.stroke(RoadGraphics.path(.5,.65,.8,.65,.65,.42),.045));
            } else {
                area.add(RoadGraphics.stroke(RoadGraphics.path(.18,.65,.32,.4,.66,.4,.8,.65,.52,.65,.32,.4,.34,.27,.29,.19,.41,.18),.045));
                area.add(RoadGraphics.stroke(RoadGraphics.path(.52,.65,.66,.31),.045));
                area.add(RoadGraphics.stroke(RoadGraphics.path(.61,.3,.71,.3),.045));
                area.add(RoadGraphics.ring(new Ellipse2D.Double(.475,.60,.11,.11),.025));
                area.add(RoadGraphics.stroke(RoadGraphics.path(.53,.7,.55,.76,.59,.75,.55,.76,.5,.56,.47,.56),.025));
            }
            if(kind==RoadGraphics.Kind.SHARED_BICYCLE) {
                for(int i=0;i<3;i++)area.add(RoadGraphics.stroke(RoadGraphics.path(.04,-.15-i*.18,.49,-.6-i*.18,.94,-.15-i*.18),.045));
            }
        }
        var box=area.getBounds2D();area.transform(AffineTransform.getTranslateInstance(-box.getX(),-box.getY()));
        area.transform(AffineTransform.getScaleInstance(width/box.getWidth(),length/box.getHeight()));return area;
    }
}
