package top.nanhaiblog.slcatcityfacilities.vehicle;

import org.joml.Matrix4f;

/** 实车与两处三维预览共用的不可变姿态快照。编号对应 build_s7.py 中的显式导出顺序。 */
record VehicleRig(VehicleSpec spec,float backLeft,float backRight,float rearGlassL,float rearGlassR,int signal,float left,float right,float hood,float trunk,float steer,float leftGlass,float rightGlass,int lights) {
    static final int MAGIC=0x53375234, EXTENDED=0x43415235, PARTS=39, STRIDE=PARTS+1;
    static final int WINDOW_L=14,REPEAT_L=15,WINDOW_R=16,REPEAT_R=17,DAY=18,LOW=19,HIGH=20,
        TAIL=21,BRAKE=22,CENTER=23,REVERSE=24,FRONT_L=25,REAR_L=26,FRONT_R=27,REAR_R=28,MEDIA=29,DIAL=30,DOOR_BL=31,DOOR_BR=32,
        WINDOW_BL=33,WINDOW_BR=34,SPEED=35,STALK=36,ARROW_L=37,ARROW_R=38;
    /** 空车的所有关节归零，预览仍按所选车型使用对应轴距和开度。 */
    static VehicleRig parked(VehicleSpec spec){return new VehicleRig(spec,0,0,0,0,0,0,0,0,0,0,0,0,0);}
    static final float TAIL_INTENSITY=.48f;

    /** 由当前转向闪烁相位和真实驾驶输入组合出可叠加的光组，左右灯各控制三处发光面。 */
    private static int lights(Car c){
        var controls=c.controls;
        int beam=controls.beam(),flash=controls.flash();
        int mask=c.seat(0)>=0||beam>0?1<<DAY:0;
        if(c.occupied()>0)mask|=1<<MEDIA;
        if(beam>0)mask|=1<<LOW|1<<TAIL|1<<BRAKE;
        if(beam==CarControls.HIGH)mask|=1<<HIGH;
        if(controls.braking())mask|=1<<BRAKE|1<<CENTER;
        if(c.speed()<0)mask|=1<<REVERSE;
        if((flash&CarControls.LEFT)!=0)mask|=1<<FRONT_L|1<<REAR_L|1<<REPEAT_L;
        if((flash&CarControls.RIGHT)!=0)mask|=1<<FRONT_R|1<<REAR_R|1<<REPEAT_R;
        return mask;
    }

    /** 实车用帧插值，后台展车按八级量化，避免细微抖动持续生成图片；空目标用于新车和部署虚影。 */
    static VehicleRig capture(Car car,float t,boolean preview){
        if(car==null)return parked(VehicleSpec.DEFAULT);
        var p=car.pose;
        return new VehicleRig(car.spec(),sample(p.panel(car,4,t),preview),sample(p.panel(car,5,t),preview),
            sample(p.window(2,t),preview),sample(p.window(3,t),preview),car.controls.signal(),sample(p.panel(car,0,t),preview),sample(p.panel(car,1,t),preview),
            sample(p.panel(car,2,t),preview),sample(p.panel(car,3,t),preview),sample(p.steer(t),preview),
            sample(p.window(0,t),preview),sample(p.window(1,t),preview),lights(car));
    }

    /** 预览只保留肉眼可分辨的离散姿态，实车保留完整精度。 */
    private static float sample(float value,boolean preview){return preview?Math.round(value*8)/8f:value;}

    /** 关闭主灯或松开制动后恢复原来光级，外侧红灯作尾灯时比制动弱，高位灯只随制动亮。 */
    float brightness(int part){return part==BRAKE&&(lights&1<<CENTER)==0?TAIL_INTENSITY:1;}

    /** 玻璃、机械件和印刷刻度常驻，灯芯与中控内容只在通电时绘制。 */
    boolean visible(int part){
        if(part>=DOOR_BL)return spec.extended()&&switch(part){
            case ARROW_L -> visible(FRONT_L);
            case ARROW_R -> visible(FRONT_R);
            default -> true;
        };
        return part<=WINDOW_L||part==WINDOW_R||part==DIAL||(lights&1<<part)!=0;
    }

    /** 关门且前轮回正时，可使用不含玻璃、指示灯和车轮的合批车壳。 */
    boolean closed(){return left==0&&right==0&&hood==0&&trunk==0&&backLeft==0&&backRight==0&&steer==0;}

    /** 玻璃与镜灯位于门局部空间，其余节点的轴心均已在导出时转换到车体空间。 */
    int parent(int part){
        return switch(part){
            case WINDOW_L,REPEAT_L -> 3;
            case WINDOW_R,REPEAT_R -> 7;
            case WINDOW_BL -> DOOR_BL;
            case WINDOW_BR -> DOOR_BR;
            case REVERSE -> spec.extended()?2:0;
            default -> 0;
        };
    }

    /** 用车型的轴距、前轮距和最大舵角计算阿克曼外轮角，不影响服务端抓地和改装标定。 */
    static float wheelAngle(VehicleSpec spec,float steering,boolean left){
        float inner=-steering*(float)Math.toRadians(spec.steer());
        if(steering==0||left==(steering<0))return inner;
        double slope=Math.tan(inner);
        return (float)Math.atan(slope/(1+Math.abs(slope)*2*spec.track()[0]/spec.wheelbase()));
    }

    /** 先转门再绕其局部轴转玻璃。两只前轮按各自转弯半径偏转，卡钳跟随同侧车轮转向但不滚动。 */
    Matrix4f rotate(int part,Matrix4f pivot){
        return switch(part){
            case 1 -> pivot.rotateX(hood*.977f);
            case 2 -> pivot.rotateX(-trunk*1.134f);
            case 3 -> pivot.rotateY(-left*1.1f);
            case 7 -> pivot.rotateY(right*1.1f);
            case 4,5 -> pivot.rotateY(wheelAngle(spec,steer,true));
            case 8,9 -> pivot.rotateY(wheelAngle(spec,steer,false));
            case 11 -> pivot.rotate(-steer*2.3561945f,0,.35836795f,.93358043f);
            case DOOR_BL -> pivot.rotateY(-backLeft*1.1f);
            case DOOR_BR -> pivot.rotateY(backRight*1.1f);
            case STALK -> pivot.rotateZ(signal==1?.20944f:signal==2?-.20944f:0);
            case WINDOW_L -> pivot.rotateZ(leftGlass*(float)Math.toRadians(spec.window()));
            case WINDOW_R -> pivot.rotateZ(-rightGlass*(float)Math.toRadians(spec.window()));
            case WINDOW_BL -> pivot.rotateZ(rearGlassL*(float)Math.toRadians(spec.window()));
            case WINDOW_BR -> pivot.rotateZ(-rearGlassR*(float)Math.toRadians(spec.window()));
            default -> pivot;
        };
    }
}
