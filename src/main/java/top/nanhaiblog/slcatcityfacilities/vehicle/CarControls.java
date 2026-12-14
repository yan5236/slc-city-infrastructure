package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.world.level.storage.*;

/** 服务端驱动车灯与电窗，客户端仅按同步值插值。前后排分别占一个同步整数，旁观者中途加入也能还原当前开度。 */
final class CarControls {
    static final int OFF=0,LOW=1,HIGH=2,LEFT=1,RIGHT=2,HAZARD=3;
    // 低四位为大灯和转向，之后为制动、闪烁起点（模 16），每扇窗占目标三位、当前位置六位。
    private static final int PHASE=5,WINDOWS=9;
    // 余弦曲线反解的行程值，对应 0%、25%、50%、75%、100% 的实际开度。
    private static final int[] TRAVEL={0,20,30,40,60};
    private final Car car;
    private boolean armed;

    /** 只持有本车引用，状态归实体同步器所有，避免切换世界后共用旧灯光。 */
    CarControls(Car car){this.car=car;}

    /** 从已同步字段取一段无符号整数，mask 是右对齐后的位掩码。 */
    private int read(int shift,int mask){return car.getEntityData().get(shift>=27?Car.REAR_WINDOWS:Car.CONTROLS)>>>(shift%27)&mask;}

    /** 更新指定字段并保留其余车控状态，相同的值不会导致重复同步。 */
    private void set(int shift,int mask,int value){
        var data=car.getEntityData();
        var key=shift>=27?Car.REAR_WINDOWS:Car.CONTROLS;
        shift%=27;
        int bits=data.get(key);
        data.set(key,(bits&~(mask<<shift))|((value&mask)<<shift));
    }

    /** 当前主灯为关闭、近光或远光，驾驶位占用时另有日行灯。 */
    int beam(){return read(0,3);}
    /** 转向位为左一、右二、双闪三，包含闪烁间歇。 */
    int signal(){return read(2,3);}
    /** 以共享世界刻恢复本轮相位，开启立即亮，明暗各八刻。 */
    int flash(){return ((car.level().getGameTime()-read(PHASE,15))&15)<8?signal():OFF;}
    /** 服务端是否收到实际制动操作，不把自然滑行当作踩刹车。 */
    boolean braking(){return read(4,1)!=0;}
    /** 返回指定侧的目标开度档位，零为关严，四为全开。 */
    int target(int side){return read(WINDOWS+side*9,7);}
    /** 取得当前窗电机行程，零至六十对应模型的完整弧线。 */
    private int position(int side){return read(WINDOWS+side*9+3,63);}
    /** 将电机行程映射到原模型的余弦缓动曲线，在行程两端平滑起停。 */
    float opening(int side){return (float)(.5-.5*Math.cos(position(side)*Math.PI/60));}

    /** 灯光及各扇车窗只接受范围内的绝对目标，重复请求不会重启闪烁或抵消另一名乘员的操作。 */
    void request(int action,int value){
        if(value<0)return;
        switch(action){
            case Cabin.BEAM -> {if(value<=HIGH)set(0,3,value);}
            case Cabin.SIGNAL -> {
                if(value>HAZARD||signal()==value)return;
                set(2,3,value);
                set(PHASE,15,(int)car.level().getGameTime());
                armed=false;
            }
            case Cabin.WINDOW -> {if(value<car.spec().windows()*5)set(WINDOWS+value/5*9,7,value%5);}
        }
    }

    /** 同向前轮转过约 12° 才准备回位取消，回到约 3° 内或越过中线后熄灭。双闪与轻微修正不受影响。 */
    void tick(float steer,boolean brake){
        int direction=signal();
        if(direction==LEFT||direction==RIGHT){
            float directed=direction==LEFT?-steer:steer;
            if(directed>=.52f)armed=true;
            if(armed&&directed<=.13f)request(Cabin.SIGNAL,OFF);
        }
        if(brake!=braking())set(4,1,brake?1:0);
        for(int side=0;side<car.spec().windows();side++){
            int current=position(side),delta=TRAVEL[target(side)]-current;
            if(delta!=0)set(WINDOWS+side*9+3,63,current+net.minecraft.util.Mth.clamp(delta,-2,2));
        }
    }

    /** 保存主灯、各窗的位置与目标，制动与单次转向不跨存档保留。 */
    //? if >=1.21.11 {
    void save(ValueOutput out){
    //?} else {
    /*void save(top.nanhaiblog.slcatcityfacilities.storage.TagValues out){
    *///?}
        out.putInt("Headlights",beam());
        out.putBoolean("Hazard",signal()==HAZARD);
        for(int side=0;side<car.spec().windows();side++){
            out.putInt("WindowTarget"+side,target(side));
            out.putInt("WindowPosition"+side,position(side));
        }
    }

    /** 旧车默认熄灯升窗，行程中存档可从原位置继续，不让损坏的数值越出导轨。 */
    //? if >=1.21.11 {
    void load(ValueInput in){
    //?} else {
    /*void load(top.nanhaiblog.slcatcityfacilities.storage.TagValues in){
    *///?}
        request(Cabin.BEAM,in.getIntOr("Headlights",OFF));
        request(Cabin.SIGNAL,in.getBooleanOr("Hazard",false)?HAZARD:OFF);
        for(int side=0;side<car.spec().windows();side++){
            int shift=WINDOWS+side*9;
            set(shift,7,net.minecraft.util.Mth.clamp(in.getIntOr("WindowTarget"+side,0),0,4));
            set(shift+3,63,net.minecraft.util.Mth.clamp(in.getIntOr("WindowPosition"+side,0),0,60));
        }
    }
}
