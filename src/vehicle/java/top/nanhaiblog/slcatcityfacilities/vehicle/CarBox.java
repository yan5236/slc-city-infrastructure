package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import java.util.*;

/** 外接盒只供区块查询。实际接触按随航向旋转的保险杠、翼子板、座舱和车尾判断。 */
public final class CarBox extends AABB {
    // 各截面使用模型的车头负 Z 坐标，长度、半宽和顶面高度均以原车米制标注。
    private static final double[][] PROFILE={
        {-2.36,-2.21,.77,.54},{-2.21,-1.97,.91,.62},{-1.97,-1.12,1.00,.76},
        {-1.12,-.77,.96,.83},{-.77,.86,.96,.82},{.86,1.91,1.01,.89},
        {1.91,2.18,.96,.82},{2.18,2.31,.83,.74},
        {-.86,-.57,.78,.99},{-.57,-.27,.75,1.13},{-.27,.77,.73,1.25},
        {.77,1.15,.75,1.14},{1.15,1.53,.79,1.01}
    };
    private static final double EPS=1e-6;
    final Vec3 center;
    private final double sin,cos;
    private List<VoxelShape> cached;
    /** 计算整车水平投影的外接范围，供世界索引快速排除远处目标。 */
    static CarBox at(Vec3 center,float yaw){
        double r=Math.toRadians(yaw),s=Math.sin(r),c=Math.cos(r);
        return new CarBox(center,s,c,Car.SCALE*(Math.abs(c)*1.01+Math.abs(s)*2.36),
            Car.SCALE*(Math.abs(s)*1.01+Math.abs(c)*2.36));
    }
    /** 保存同一姿态的三角函数，避免对每个方块重新计算。 */
    private CarBox(Vec3 p,double s,double c,double x,double z){
        super(p.x-x,p.y,p.z-z,p.x+x,p.y+1.25*Car.SCALE,p.z+z);
        center=p;sin=s;cos=c;
    }
    /** 分离轴检测，同时检查世界 X/Z 和车宽、车长方向，贴面不算交叠。 */
    public boolean touches(AABB box){
        if(!intersects(box)||box.maxY<=minY+EPS)return false;
        double x=(box.minX+box.maxX)*.5-center.x,z=(box.minZ+box.maxZ)*.5-center.z;
        double dx=box.getXsize()*.5,dz=box.getZsize()*.5;
        double s=Math.abs(sin),c=Math.abs(cos);
        double localX=Math.abs(x*cos+z*sin),localZ=x*sin-z*cos;
        for(double[] part:PROFILE){
            if(box.minY>=minY+part[3]*Car.SCALE-EPS)continue;
            double middle=(part[0]+part[1])*.5*Car.SCALE;
            double half=(part[1]-part[0])*.5*Car.SCALE,w=part[2]*Car.SCALE;
            if(localX>=w+dx*c+dz*s-EPS||Math.abs(localZ-middle)>=half+dx*s+dz*c-EPS)continue;
            if(Math.abs(x-middle*sin)<dx+w*c+half*s-EPS&&Math.abs(z+middle*cos)<dz+w*s+half*c-EPS)return true;
        }
        return false;
    }
    /** 在世界坐标中按窄条截取旋转后的轮廓，供原版实体沿轴移动。每次只在有实体接近时构造一次。 */
    public List<VoxelShape> slices(){
        if(cached!=null)return cached;
        List<VoxelShape> result=new ArrayList<>();
        for(double[] part:PROFILE){
            double middle=(part[0]+part[1])*.5*Car.SCALE;
            double length=(part[1]-part[0])*.5*Car.SCALE,w=part[2]*Car.SCALE;
            double x=center.x+middle*sin,z=center.z-middle*cos;
            double radius=Math.abs(sin)*w+Math.abs(cos)*length;
            int rows=Math.abs(sin*cos)<.00001?1:(int)Math.ceil(radius*2/.14);
            for(int i=0;i<rows;i++){
                double low=-radius+2*radius*i/rows,high=-radius+2*radius*(i+1)/rows;
                double mid=(low+high)*.5;
                double left=-Math.abs(cos)*w-Math.abs(sin)*length,right=-left;
                if(Math.abs(cos)>EPS){
                    left=Math.max(left,-mid*sin/cos-w/Math.abs(cos));
                    right=Math.min(right,-mid*sin/cos+w/Math.abs(cos));
                }
                if(Math.abs(sin)>EPS){
                    left=Math.max(left,mid*cos/sin-length/Math.abs(sin));
                    right=Math.min(right,mid*cos/sin+length/Math.abs(sin));
                }
                if(right-left>EPS)result.add(Shapes.box(x+left,minY,z+low,x+right,minY+part[3]*Car.SCALE,z+high));
            }
        }
        return cached=result;
    }
}
