package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.util.*;

/** 上海存档的闭合引导线。只产生油门、方向和制动按键，不修改车身位置、角度、速度或世界方块。 */
final class ShanghaiCircuit {
    // 赛道平面采样，原点为世界 (-928, -555)，主直道往 +Z 方向发车。
    private static final int[][] LINE={
        {906,582},{906,930},{904,950},{897,971},{880,989},{853,1003},{827,1008},{800,1005},
        {779,995},{764,978},{759,961},{763,944},{780,924},{794,918},{818,921},{844,928},{857,924},
        {860,910},{852,886},{838,864},{819,843},{798,832},{781,830},{765,837},{693,883},
        {608,933},{548,965},{521,975},{436,986},{352,995},{314,993},{292,988},{281,980},{281,966},
        {295,948},{329,924},{392,900},{519,858},{570,835},{613,806},{635,780},{644,756},
        {641,730},{630,705},{603,678},{565,645},{538,613},{525,587},{521,564},{528,541},
        {544,519},{568,504},{593,496},{617,494},{632,488},{641,476},{639,458},{625,437},
        {603,413},{586,400},{561,392},{533,392},{493,402},{337,453},{256,484},{224,500},
        {211,514},{207,525},{216,537},{239,550},{254,567},{261,586},{258,607},{246,624},
        {223,639},{191,648},{158,650},{125,645},{99,634},{78,610},{66,580},{65,549},
        {73,510},{93,474},{119,444},{149,425},{1149,70},{1175,64},{1190,67},{1196,77},
        {1190,91},{1176,104},{924,197},{911,202},{906,215},{906,333}};
    private static final int N=5200;
    private static final double[] X=new double[N],Z=new double[N];
    private static final double[] LIMIT=new double[N];
    static {
        double[] length=new double[LINE.length+1];
        for(int i=0;i<LINE.length;i++){
            var a=LINE[i];var b=LINE[(i+1)%LINE.length];
            length[i+1]=length[i]+Math.hypot(b[0]-a[0],b[1]-a[1]);
        }
        for(int i=0,j=0;i<N;i++){
            double d=i*length[LINE.length]/N;
            while(length[j+1]<d)j++;
            double t=(d-length[j])/(length[j+1]-length[j]);
            var a=LINE[j];var b=LINE[(j+1)%LINE.length];
            X[i]=a[0]*(1-t)+b[0]*t-928;Z[i]=a[1]*(1-t)+b[1]*t-555;
        }
        smooth(X);smooth(Z);
        for(int i=0;i<N;i++){
            int a=(i+N-10)%N,b=(i+10)%N;
            double angle=wrap(Math.atan2(X[b]-X[i],Z[b]-Z[i])-Math.atan2(X[i]-X[a],Z[i]-Z[a]));
            LIMIT[i]=Math.clamp(Math.sqrt(.56/Math.max(.012,Math.abs(angle))),.68,4.55);
        }
        for(int i=0;i<2*N;i++)LIMIT[i%N]=Math.min(LIMIT[i%N],Math.sqrt(Math.pow(LIMIT[(i+N-1)%N],2)+.032));
        for(int i=N*2-1;i>=0;i--)LIMIT[i%N]=Math.min(LIMIT[i%N],Math.sqrt(Math.pow(LIMIT[(i+1)%N],2)+.055));
    }

    /** 对闭合路线做局部平滑，消除手选采样点的小折角并保留发夹弯。 */
    private static void smooth(double[] points){
        double[] input=points.clone();
        for(int i=0;i<N;i++){
            double sum=0;
            for(int k=-12;k<=12;k++)sum+=input[(i+k+N)%N]*(13-Math.abs(k));
            points[i]=sum/169;
        }
    }

    /** 跨越航向零度时取最短有符号角差，输入输出均为弧度。 */
    private static double wrap(double angle){return Math.IEEEremainder(angle,2*Math.PI);}

    final boolean rival;
    int progress,slides,peak;
    double error;
    private int drift,delay;

    /** 两车沿相互间隔的比赛线路行驶，副车采用另一套速度策略。 */
    ShanghaiCircuit(boolean rival){this.rival=rival;}

    /** 根据赛道局部法线平移目标点，允许两车在同一弯道并排通过。 */
    private double point(int index,boolean x){
        int k=index%N,a=(k+N-4)%N,b=(k+4)%N;
        double dx=X[b]-X[a],dz=Z[b]-Z[a];
        double offset=(rival?5:-5)/Math.hypot(dx,dz);
        return x?X[k]+offset*dz:Z[k]-offset*dx;
    }

    record Keys(int gas,int turn,boolean handbrake){}

    /** 搜索前方最近路点，按弯道曲率提前制动并预测回正余量。大半径弯短拉手刹，随后按实际车头角修正。 */
    Keys control(double x,double z,float yaw,float v,float steer,float slip){
        int nearest=progress;double min=Double.MAX_VALUE;
        for(int j=progress;j<=progress+22;j++){
            double distance=Math.hypot(point(j,true)-x,point(j,false)-z);
            if(distance<min){nearest=j;min=distance;}
        }
        progress=nearest;error=Math.max(error,min);
        peak=Math.max(peak,Math.round(v*72));
        if(Math.abs(slip)>5)slides++;
        if(progress>=N)return new Keys(0,0,true);
        int aim=progress+(int)(7+v*5);
        double heading=Math.atan2(x-point(aim,true),point(aim,false)-z);
        double diff=Math.toDegrees(wrap(heading-Math.toRadians(yaw-slip*.85)))-steer*Math.abs(steer)*5;
        int turn=diff>1?1:diff< -1?-1:0;
        double target=LIMIT[progress%N]*(rival?1.01:1);
        int gas=v<target?1:v>target+.08?-1:0;
        if(delay>0)delay--;
        if(!rival&&delay==0&&Math.abs(diff)>3.5&&v>1&&v<2.1&&Math.abs(steer)>.22&&steer*diff>0){
            drift=5;delay=135;
        }
        if(drift>0){drift--;return new Keys(1,steer>0?1:-1,true);}
        return new Keys(gas,turn,false);
    }

    /** 两车均需跨回起点并停稳才结束录制。 */
    boolean finished(){return progress>=N;}
}
