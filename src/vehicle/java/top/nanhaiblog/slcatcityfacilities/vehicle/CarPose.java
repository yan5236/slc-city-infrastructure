package top.nanhaiblog.slcatcityfacilities.vehicle;

/** 单车客户端的机械姿态。角度一律为弧度，网络仍只同步原有的车身位置、车速与转向。 */
final class CarPose {
    private static final float TAU=(float)(2*Math.PI);
    private final float[] phase=new float[4],step=new float[4],lastOpening=new float[4];
    private float lastSteer,steer,lastLever,lever;
    private int previousGear;
    private float impulse;

    /** 取整为仪表显示的无符号公里时速，驾驶舱和屏幕仪表共用。 */
    static int kmh(float speed){return Math.round(Math.abs(speed)*72);}

    /** 返回有符号挡位，-1 为倒挡，0 为空挡，六个前进挡以 21 km/h 为升挡间隔。 */
    static int gear(float speed){
        return speed<0?-1:speed==0?0:Math.min(6,1+kmh(speed)/21);
    }

    /** 按挡位计算转速比例；逆行只使用一个倒挡，换挡回落与仪表和音效共用同一分界。 */
    static float rpm(Car c){
        if(c.seat(0)<0)return 0;
        float v=Math.abs(c.speed())*72;
        float inGear=Math.max(0,v-21*Math.max(0,gear(c.speed())-1));
        return Math.min(.99f,.12f+v*.005f+inGear*.016f);
    }

    /** 保存动画步进前的开度；下一次渲染在两次仿真采样之间插值。 */
    void remember(float[] panels){System.arraycopy(panels,0,lastOpening,0,4);}

    /** 位移取自客户端已插值的车身，按中间航向投影到车头方向；跳跃和传送不计入轮程。 */
    void update(Car car){
        double yaw=Math.toRadians(car.getYRot());
        float turn=(float)Math.toRadians(net.minecraft.util.Mth.wrapDegrees(car.getYRot()-car.yRotO));
        double heading=yaw-turn*.5;
        double distance=(car.getZ()-car.zo)*Math.cos(heading)-(car.getX()-car.xo)*Math.sin(heading);
        advance(Math.abs(distance)>3?0:(float)distance/Car.SCALE,turn,car.steer(),gear(car.speed()));
    }

    /** 以模型米数和车身偏航增量求四轮行程；左右轮走不同弧长，先保存步长再回绕，跨周与倒车都连续。 */
    void advance(float travel,float yaw,float steering,int gear){
        lastSteer=steer;
        steer=steering;
        for(int i=0;i<4;i++){
            boolean front=i%2==0;
            float side=i<2?-1:1;
            float length=travel==0?0:travel-side*yaw*(front?.852f:.867f);
            phase[i]=(phase[i]+step[i])%TAU;
            step[i]=length/(front?.354f:.365f);
        }
        lastLever=lever;
        if(gear>0&&previousGear>0&&gear!=previousGear)impulse=Math.signum(gear-previousGear)*.20f;
        else if(gear<=0)impulse=0;
        float target=(gear<0?-.31416f:gear==0?0:.22689f)+impulse;
        lever+=Math.clamp(target-lever,-.105f,.105f);
        impulse=Math.copySign(Math.max(0,Math.abs(impulse)-.043f),impulse);
        previousGear=gear;
    }

    /** 按左前、左后、右前、右后的顺序取得轮角，t 为当前帧在本刻的进度。 */
    float roll(int wheel,float t){return phase[wheel]+step[wheel]*t;}

    /** 绘制时对盖板做缓入缓出，保持原有服务端交互开度不变。 */
    float panel(Car c,int i,float t){
        float a=lastOpening[i]+(c.opening[i]-lastOpening[i])*t;
        return a*a*(3-2*a);
    }

    /** 前轮与方向盘共用同一插值后的转向输入。 */
    float steer(float t){return lastSteer+(steer-lastSteer)*t;}

    /** 输出挡杆相对空挡的前后倾角，换挡时包含短行程脉冲。 */
    float lever(float t){return lastLever+(lever-lastLever)*t;}
}
