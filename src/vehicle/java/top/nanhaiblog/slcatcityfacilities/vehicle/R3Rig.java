package top.nanhaiblog.slcatcityfacilities.vehicle;

import org.joml.Matrix4f;

/** 实车与两处三维预览共用的不可变姿态快照。编号对应 build_s7.py 中 R3 的显式导出顺序。 */
record R3Rig(float left,float right,float hood,float trunk,float steer,float leftGlass,float rightGlass,int lights) {
    static final int MAGIC=0x53375234, PARTS=31, STRIDE=PARTS+1;
    static final int WINDOW_L=14,REPEAT_L=15,WINDOW_R=16,REPEAT_R=17,DAY=18,LOW=19,HIGH=20,
        TAIL=21,BRAKE=22,CENTER=23,REVERSE=24,FRONT_L=25,REAR_L=26,FRONT_R=27,REAR_R=28,MEDIA=29,DIAL=30;
    static final R3Rig PARKED=new R3Rig(0,0,0,0,0,0,0,0);
    static final float TAIL_INTENSITY=.48f;

    /** 由当前转向闪烁相位和真实驾驶输入组合出可叠加的光组，左右灯各控制三处发光面。 */
    private static int lights(Car c){
        var controls=c.controls;
        int beam=controls.beam(),flash=controls.flash();
        int mask=c.seat(0)>=0||beam>0?1<<DAY:0;
        if(c.seat(0)>=0||c.seat(1)>=0)mask|=1<<MEDIA;
        if(beam>0)mask|=1<<LOW|1<<TAIL|1<<BRAKE;
        if(beam==CarControls.HIGH)mask|=1<<HIGH;
        if(controls.braking())mask|=1<<BRAKE|1<<CENTER;
        if(c.speed()<0)mask|=1<<REVERSE;
        if((flash&CarControls.LEFT)!=0)mask|=1<<FRONT_L|1<<REAR_L|1<<REPEAT_L;
        if((flash&CarControls.RIGHT)!=0)mask|=1<<FRONT_R|1<<REAR_R|1<<REPEAT_R;
        return mask;
    }

    /** 实车用帧插值，后台展车按八级量化，避免细微抖动持续生成图片；空目标用于新车和部署虚影。 */
    static R3Rig capture(Car car,float t,boolean preview){
        if(car==null)return PARKED;
        var p=car.pose;
        return new R3Rig(sample(p.panel(car,0,t),preview),sample(p.panel(car,1,t),preview),
            sample(p.panel(car,2,t),preview),sample(p.panel(car,3,t),preview),sample(p.steer(t),preview),
            sample(p.window(0,t),preview),sample(p.window(1,t),preview),lights(car));
    }

    /** 预览只保留肉眼可分辨的离散姿态，实车保留完整精度。 */
    private static float sample(float value,boolean preview){return preview?Math.round(value*8)/8f:value;}

    /** 关闭主灯或松开制动后恢复原来光级，外侧红灯作尾灯时比制动弱，高位灯只随制动亮。 */
    float brightness(int part){return part==BRAKE&&(lights&1<<CENTER)==0?TAIL_INTENSITY:1;}

    /** 玻璃、机械件和印刷刻度常驻，灯芯与中控内容只在通电时绘制。 */
    boolean visible(int part){return part<=WINDOW_L||part==WINDOW_R||part==DIAL||(lights&1<<part)!=0;}

    /** 关门且前轮回正时，可使用不含玻璃、指示灯和车轮的合批车壳。 */
    boolean closed(){return left==0&&right==0&&hood==0&&trunk==0&&steer==0;}

    /** 玻璃与镜灯位于门局部空间，其余节点的轴心均已在导出时转换到车体空间。 */
    static int parent(int part){
        return switch(part){
            case WINDOW_L,REPEAT_L -> 3;
            case WINDOW_R,REPEAT_R -> 7;
            default -> 0;
        };
    }

    /** 用模型轴距 2.72 米、前轮距 1.704 米计算阿克曼外轮角，内轮沿用原模型最大 23°，不影响服务端抓地和改装标定。 */
    static float wheelAngle(float steering,boolean left){
        float inner=-steering*.401426f;
        if(steering==0||left==(steering<0))return inner;
        double slope=Math.tan(inner);
        return (float)Math.atan(slope/(1+Math.abs(slope)*1.704/2.72));
    }

    /** 先转门再绕其局部轴转玻璃。两只前轮按各自转弯半径偏转，卡钳跟随同侧车轮转向但不滚动。 */
    Matrix4f rotate(int part,Matrix4f pivot){
        return switch(part){
            case 1 -> pivot.rotateX(hood*.977f);
            case 2 -> pivot.rotateX(-trunk*1.134f);
            case 3 -> pivot.rotateY(-left*1.1f);
            case 7 -> pivot.rotateY(right*1.1f);
            case 4,5 -> pivot.rotateY(wheelAngle(steer,true));
            case 8,9 -> pivot.rotateY(wheelAngle(steer,false));
            case 11 -> pivot.rotate(-steer*2.3561945f,0,.35836795f,.93358043f);
            case WINDOW_L -> pivot.rotateZ(leftGlass*.43633232f);
            case WINDOW_R -> pivot.rotateZ(-rightGlass*.43633232f);
            default -> pivot;
        };
    }
}
