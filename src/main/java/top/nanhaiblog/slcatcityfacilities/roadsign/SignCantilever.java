package top.nanhaiblog.slcatcityfacilities.roadsign;

import java.util.*;
import net.minecraft.world.phys.AABB;

/** 双横杆悬臂的高度几何：只改变立柱长度、上下端间距和斜撑方向，保留各圆管截面与材质坐标。 */
public final class SignCantilever {
    public static final double MAX_HEIGHT=8;
    /** 几何函数不保存实体、世界或渲染缓存。 */
    private SignCantilever(){}
    /** 仅现有双横杆连接件可调架高，普通立柱与桁架继续按原节段长度拼装。 */
    public static boolean adjustable(String model){return model.startsWith("cantilever_");}
    /** 连接件顶端和上横杆随架高上移，下横杆保留距底部 0.2 米的安装位置。 */
    public static double portY(double original,double height){return original==1?height:original==.8?height-.2:original;}
    /** 按制作源的米制管径生成分段盒；斜撑沿横向分成十六段近似，架高只改变各段高度，不封死中间空隙。 */
    public static List<AABB> boxes(double height){
        var result=new ArrayList<AABB>();
        result.add(new AABB(-.1365,0,-.1365,.1365,height,.1365));
        for(double y:new double[]{.2,height-.2}){
            result.add(new AABB(0,y-.0795,-.0795,1,y+.0795,.0795));
            result.add(new AABB(-.15,y-.04,-.15,.15,y+.04,.15));
        }
        int steps=16;
        for(int i=0;i<steps;i++)result.add(new AABB(.15+.7*i/steps-.03,.25+(height-.45)*i/steps-.03,-.03,.15+.7*(i+1)/steps+.03,.25+(height-.45)*(i+1)/steps+.03,.03));
        return result;
    }
    /** 返回独立变形网格；默认高度和下部刚性部件直接复用原网格，未知角色明确失败，不默默拉伸整件。 */
    public static float[] deform(float[] source,String part,double height){
        if(height==1||part.equals("lower"))return source;
        if(!part.equals("shaft")&&!part.equals("upper")&&!part.equals("brace"))throw new IllegalStateException("Missing cantilever part: "+part);
        float[] result=source.clone();double oldLength=Math.hypot(.7,.55),newLength=Math.hypot(.7,height-.45);
        double ux=.7/oldLength,uy=.55/oldLength,vx=.7/newLength,vy=(height-.45)/newLength;
        for(int i=0;i<result.length;i+=8){
            if(part.equals("upper"))result[i+1]+=(float)(height-1);
            else if(part.equals("shaft"))result[i+1]*=(float)height;
            else{
                double x=source[i]-.15,y=source[i+1]-.25,t=(x*ux+y*uy)/oldLength,r=-x*uy+y*ux;
                result[i]=(float)(.15+t*.7-r*vy);result[i+1]=(float)(.25+t*(height-.45)+r*vx);
                double along=source[i+5]*ux+source[i+6]*uy,radial=-source[i+5]*uy+source[i+6]*ux;
                result[i+5]=(float)(along*vx-radial*vy);result[i+6]=(float)(along*vy+radial*vx);
            }
        }
        return result;
    }
}
