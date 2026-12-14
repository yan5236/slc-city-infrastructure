package top.nanhaiblog.slcatcityfacilities.vehicle;

/** 原厂的编码为零。八个硬件槽各占两位，两个微调量分别保存在高四位，客户端只提交这份选择。 */
record Tune(int bits,VehicleSpec spec) {
    /** 默认试装和已有纯物理检查以目录首车为基准，不依赖游戏世界。 */
    Tune(int bits){this(bits,VehicleSpec.DEFAULT);}
    /** 套用同一配件选择到指定底盘；原厂的功率、质量和限速取自车型表。 */
    Tune forCar(VehicleSpec model){return spec==model?this:new Tune(bits,model);}
    static final int ENGINE=0,BOX=1,TYRE=2,BRAKE=3,SPRING=4,DIFF=5,AERO=6,BODY=7;
    static final Tune STOCK=new Tune(0);
    static final Tune STREET=kit(1,1,1,1,1,1,1,1);
    static final Tune RACE=kit(3,3,2,3,2,2,2,3);
    static final Tune DRIFT=kit(2,1,3,2,3,3,1,2);

    /** 将预设按硬件槽顺序打包，微调均从标准值起步。 */
    private static Tune kit(int... parts){
        int code=0;
        for(int i=0;i<parts.length;i++)code|=parts[i]<<(i*2);
        return new Tune(code);
    }

    /** 禁用保留位和越界刻度，拒绝客户端通过自造编号获得目录外性能。 */
    static boolean valid(int bits){return bits>=0&&bits<0x1000000&&(bits>>16&15)<=8&&(bits>>20)<=8;}

    /** 老存档或非法编码恢复原厂，避免带着未知配件继续驾驶。 */
    static Tune load(int bits){return valid(bits)?new Tune(bits):STOCK;}

    /** 按目录编号返回该槽位装配的选项，范围为零到三。 */
    int part(int slot){return bits>>(slot*2)&3;}

    /** 只替换指定配件，保持其他配件和手工微调不变。 */
    Tune with(int slot,int value){return new Tune(bits&~(3<<(slot*2))|value<<(slot*2),spec);}

    /** 以零为中心编码正负四档，保证原厂零值兼容无改装的旧实体。 */
    int trim(int axis){int n=bits>>(16+axis*4)&15;return n>4?4-n:n;}

    /** 调节终传或差速锁止，每次一档，到达端点后保持当前值。 */
    Tune adjust(int axis,int step){
        int n=net.minecraft.util.Mth.clamp(trim(axis)+step,-4,4),shift=16+axis*4;
        return new Tune(bits&~(15<<shift)|(n<0?4-n:n)<<shift,spec);
    }

    /** 按选中的零部件从四项标定表中取出物理系数。 */
    private float pick(int slot,float a,float b,float c,float d){
        return switch(part(slot)){case 1->b;case 2->c;case 3->d;default->a;};
    }

    /** 输出用于驱动力换算的峰值功率，单位为公制马力。 */
    int power(){return (int)pick(ENGINE,spec.power(),415,585,790);}

    /** 返回整备质量，含不同发动机、制动器和轻量化套件的增减重。 */
    int mass(){return (int)(spec.mass()+pick(ENGINE,0,5,26,54)+pick(BRAKE,0,6,-9,-17)-pick(BODY,0,75,155,245));}

    /** 变速箱与微调共同确定终传，数值越高轮上扭矩越大，同转速车速越低。 */
    float ratio(){return pick(BOX,1,1.16f,.906f,1.015f)*(1+trim(0)*.025f);}

    /** 引擎调校解除原厂限速，终传、尾翼风阻和减重共同决定六挡末端速度。 */
    int top(){
        return Math.round(pick(ENGINE,spec.limit(),190,248,310)/ratio()*pick(AERO,1,.994f,.974f,.93f));
    }

    /** 有效锁止比例用于弯中油门和后轴滑移控制，范围为 0 到 100%。 */
    int lock(){return net.minecraft.util.Mth.clamp((int)pick(DIFF,20,40,65,80)+trim(1)*5,0,100);}

    /** 返回直行轮胎的抓地系数，悬挂只影响侧向极限。 */
    private float rubber(){return pick(TYRE,1,1.12f,1.28f,.88f);}

    /** 根据实际速度平方叠加尾翼下压力，返回可用横向加速度的游戏标定系数。 */
    float grip(float speed){
        return rubber()*pick(SPRING,1,1.06f,1.15f,.99f)*(1+pick(AERO,0,.008f,.027f,.049f)*speed*speed);
    }

    /** 前轮从回正到打满的响应速率，漂移转向节允许更快反打。 */
    float response(){return pick(SPRING,.15f,.19f,.245f,.31f);}

    /** 每刻可减少的速度，轮胎极限和制动器扭矩取较小值，单位为格每刻。 */
    float brake(float speed){
        return Math.min(.028f*rubber()*(1+pick(AERO,0,.008f,.018f,.03f)*speed*speed),
            pick(BRAKE,.024f,.029f,.034f,.038f)*1530/mass());
    }

    /** 通过统一六挡速度表推算挡位，原厂仍按本车极速成比例分挡。 */
    int gear(float speed){
        if(speed<=0)return speed<0?-1:0;
        return Math.min(6,1+Math.round(speed*72)*120/(top()*21));
    }

    /** 挡内转速归一到红线，传动系、仪表和引擎声音共用该曲线。 */
    float rpm(float speed){
        float v=Math.abs(speed)*72;
        if(speed<0)return Math.min(.98f,.12f+v*.035f);
        float segment=top()*21/120f;
        int gear=Math.max(1,gear(speed));
        float start=gear==1?.12f:part(BOX)==3?.72f:.57f;
        return net.minecraft.util.Mth.clamp(start+(.99f-start)*(v-(gear-1)*segment)/(gear==6?top()-5*segment:segment),.12f,.99f);
    }

    /** 计算每刻轮上牵引力。低速受胎面附着限制，高速受转速、质量和空气阻力限制。 */
    float drive(float speed){
        float rev=rpm(speed),fraction=Math.max(0,speed*72/top());
        float motor=.0215f*power()/280*1530/mass()*ratio();
        float torque=.86f+.19f*(float)Math.sin(rev*2.8f);
        float drag=1-.73f*fraction*fraction;
        float gearing=1-.074f*Math.max(0,gear(speed)-1);
        float traction=.021f*rubber()*(.90f+lock()*.0025f);
        return Math.min(traction,motor*torque*drag*gearing*pick(BOX,1,.99f,.98f,1.07f));
    }

    /** 依据车速与轮胎计算方向盘打满时每刻偏航角，倒车保持反向；高速转向受侧向抓地约束。 */
    float yaw(float v){
        float speed=Math.abs(v);
        float rack=speed*10/(1+speed*1.65f)*Math.min(1.34f,grip(v));
        float lateral=2.85f*grip(v)/Math.max(.1f,speed);
        return Math.copySign(Math.min(rack,lateral),v);
    }

    /** 在相同驱动力模型上逐刻测量静止到百公里时速的秒数，达不到则返回正无穷。 */
    float sprint(){
        if(top()<100)return Float.POSITIVE_INFINITY;
        float v=0;int ticks=0;
        while(v*72<100){v+=drive(v);ticks++;}
        return ticks/20f;
    }

    /** 从百公里时速按直线满刹模拟制动距离，单位为游戏格。 */
    float stopping(){
        float d=0;
        for(float v=100/72f;v>0;){v=Math.max(0,v-brake(v));d+=v;}
        return d;
    }
}
