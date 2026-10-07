package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.util.*;

/** 独立道路文字与数字；定义保存可见文字和字体选择，不复制 Minecraft 字体文件。 */
public record RoadText(UUID id,UUID anchor,UUID direction,String content,Settings settings,Kind kind,long revision) {
    /** 用途随对象保存，扳手编辑仍执行数字、停字、限时停车与限速标志的同一校验。 */
    public enum Kind {GENERAL,STOP,SPEED_MAX,SPEED_MIN,PARKING_TIME,TIME,SPEED_SIGN}
    /** 游戏字体按当前资源包引用，Noto 使用随包交付且带 OFL 许可的固定原文件。 */
    public enum Font { MINECRAFT, NOTO }
    /** 单字长宽及纵向净间隔按毫米保存，整组以外框中心定位。 */
    public record Settings(Font font,int height,int width,int gap,boolean vertical,int color,boolean custom) {
        /** 限制尺寸、颜色和总工作量；国标模式核验已读表 3 的范围和长宽比，特殊停字允许 2.5 米规格。 */
        public Settings {
            if(font==null||height<500||height>9000||width<200||width>3000||gap<0||gap>6000||color<0||color>0xffffff)throw invalid();
        }
        /** 常用中速档参考值，实际放置仍显示参数，不宣称替代道路条件判断。 */
        public static Settings defaults() {return new Settings(Font.MINECRAFT,3000,1000,2000,true,0xffffff,false);}
    }
    /** 可见内容有界，拒绝控制字符、格式控制符和孤立代理项；输入始终按字面内容绘制。 */
    public RoadText {
        kind=kind==null?Kind.GENERAL:kind;
        if(id==null||anchor==null||direction==null||anchor.equals(direction)||content==null||content.isBlank()||settings==null||revision<0
                ||content.codePointCount(0,content.length())>32||content.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>192
                ||content.codePoints().anyMatch(c->Character.isISOControl(c)||Character.getType(c)==Character.FORMAT||Character.getType(c)==Character.SURROGATE||c=='§'))throw invalid();
        if(!settings.custom&&!settings.vertical&&content.codePoints().filter(c->Character.UnicodeScript.of(c)==Character.UnicodeScript.HAN).count()>3)throw invalid();
        if((kind==Kind.SPEED_MAX||kind==Kind.SPEED_MIN||kind==Kind.SPEED_SIGN)&&!content.matches("[1-9][0-9]{0,2}"))throw invalid();
        if(kind==Kind.STOP&&!content.equals("停"))throw invalid();
        if(kind==Kind.SPEED_SIGN&&settings.vertical)throw invalid();
        if((kind==Kind.TIME||kind==Kind.PARKING_TIME)&&!content.matches("(?:[01]?[0-9]|2[0-3]):[0-5][0-9][-~—](?:[01]?[0-9]|2[0-3]):[0-5][0-9]"))throw invalid();
        if(!settings.custom)standard(content,settings,kind);
    }
    /** 兼容旧普通文字和测试调用，用途缺失的旧档案仍按普通文字校验。 */
    public RoadText(UUID id,UUID anchor,UUID direction,String content,Settings settings,long revision){this(id,anchor,direction,content,settings,Kind.GENERAL,revision);}
    /** 修改文字或共享点时保留用途，不通过编辑入口绕过专用数字和停字约束。 */
    public RoadText edited(String content,Settings settings,long revision){return new RoadText(id,anchor,direction,content,settings,kind,revision);}
    /** 椭圆限速标志底色与红边保持独立实画片，数字仍由当前选定原生字体绘制，不复制字体。 */
    public List<RoadRegionGeometry.Paint> decoration(RoadVector a,RoadVector b) {
        if(kind!=Kind.SPEED_SIGN)return List.of();double distance=a.distance(b),dx=(b.x()-a.x())/distance,dz=(b.z()-a.z())/distance,slope=(b.y()-a.y())/distance;
        return RoadGraphics.speedSign(settings.width/1000.0,settings.height/1000.0).stream().map(p->new RoadRegionGeometry.Paint(p.vertices().stream().map(v->transform(a,dx,dz,v.x(),v.z(),slope)).toList(),p.color())).toList();
    }
    /** 标准模式核验表 3 的三个允许档位及特殊条款；不偷偷修改玩家定义的尺寸或内容。 */
    private static void standard(String content,Settings s,Kind kind) {
        if(kind==Kind.SPEED_SIGN){if(s.height>6000||Math.abs(s.height/(double)s.width-2.5)>1e-9||s.vertical||s.color!=0)throw invalid();return;}
        if(kind==Kind.PARKING_TIME){if(s.height!=600||s.color!=0xffffff)throw invalid();return;}
        if(s.height/(double)s.width<2.5||s.height/(double)s.width>3||s.color!=0xffffff&&s.color!=0xffd52a)throw invalid();
        if(kind==Kind.STOP){if(s.height!=2500||s.width!=1000||s.color!=0xffffff)throw invalid();return;}
        if(kind==Kind.SPEED_MAX&&s.color!=0xffd52a||kind==Kind.SPEED_MIN&&s.color!=0xffffff)throw invalid();
        int factor=kind==Kind.TIME?2:1;boolean spacing=s.vertical&&content.codePointCount(0,content.length())>1,valid=false;
        int[][] rows={{1500,3000,500,1000,1000,2000},{3000,6000,1000,2000,2000,4000},{4500,9000,1500,3000,3000,6000}};
        for(var row:rows)if(s.height*factor>=row[0]&&s.height*factor<=row[1]&&s.width*factor>=row[2]&&s.width*factor<=row[3]&&(!spacing||s.gap>=row[4]&&s.gap<=row[5]))valid=true;
        if(!valid)throw invalid();
    }
    /** 以定位点为中心取得整组覆盖框，第二点仅决定朝向；用于服务端预算、权限和区块订阅。 */
    public List<RoadVector> outline(RoadGraph graph) {return outline(graph.point(anchor).position(),graph.point(direction).position());}
    /** 字体的实际字形可以变化，整组米制外框不受资源包像素宽度或两点距离影响。 */
    public List<RoadVector> outline(RoadVector a,RoadVector b) {
        double distance=a.distance(b);if(distance<.001)throw invalid();int count=content.codePointCount(0,content.length());
        double width=settings.width/1000.0*(settings.vertical||kind==Kind.SPEED_SIGN?1:count);
        double length=(settings.vertical?count*settings.height+(count-1)*settings.gap:settings.height)/1000.0;
        if(length>512)throw invalid();double dx=(b.x()-a.x())/distance,dz=(b.z()-a.z())/distance;
        double slope=(b.y()-a.y())/distance;
        return List.of(transform(a,dx,dz,-width/2,-length/2,slope),transform(a,dx,dz,width/2,-length/2,slope),
                transform(a,dx,dz,width/2,length/2,slope),transform(a,dx,dz,-width/2,length/2,slope));
    }
    /** 局部 X 为横向、Z 为从远到近的阅读方向，变换始终保持定位点高度参考。 */
    public static RoadVector transform(RoadVector anchor,double dx,double dz,double x,double z) {
        return transform(anchor,dx,dz,x,z,0);
    }
    /** 固定米制字框沿参考坡度延伸；坡度只改变贴地参考高度，不改变字形平面尺寸。 */
    public static RoadVector transform(RoadVector anchor,double dx,double dz,double x,double z,double slope) {
        return new RoadVector(anchor.x()-dz*x-dx*z,anchor.y()-z*slope,anchor.z()+dx*x-dz*z);
    }
    /** 无效文字保留原对象和草稿，不向绘制端传入异常字符串。 */
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("error.slcatcityfacilities.road_geometry");}
}
