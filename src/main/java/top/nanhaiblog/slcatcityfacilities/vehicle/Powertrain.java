package top.nanhaiblog.slcatcityfacilities.vehicle;

/** 服务端逐刻解算驱动力和侧滑。车身偏航与轮胎实际运动方向分开，碰撞仍由 CarMotion 扫掠。 */
final class Powertrain {
    private int hold;
    float speed,steer,slip,rotation;

    /** 只用当前实际车速和按键推进一步。空格配合转向拉手刹，松开后可用油门维持，反打会更快收回后轴。 */
    void step(Tune t,float actual,int throttle,int wheel,boolean brake,boolean grounded,boolean locked){
        steer=approach(steer,wheel,t.response());
        boolean entry=!locked&&grounded&&brake&&wheel!=0&&actual>.53f&&Math.signum(steer)==wheel;
        if(entry)hold=13;
        else if(hold>0)hold--;
        boolean opposite=wheel*slip<0;
        if(locked||!grounded||actual<.41f||opposite||brake&&wheel==0)hold=0;
        float before=slip;
        float target=0;
        if(hold>0&&(entry||throttle>0)){
            float angle=(16+t.lock()*.17f+(t.part(Tune.TYRE)==3?8:0))/t.grip(actual);
            target=net.minecraft.util.Mth.clamp(steer*angle,-42f,42f);
        }
        slip=approach(slip,target,entry?4.8f:opposite?5f:2.15f);
        if(locked||brake&&!entry)speed=approach(actual,0,t.brake(actual));
        else if(entry)speed=approach(actual,0,throttle>0?.014f:.034f);
        else if(throttle==0)speed=approach(actual,0,.012f);
        else if(throttle*actual<0)speed=approach(actual,0,t.brake(actual)*.94f);
        else if(throttle<0)speed=approach(actual,-.31f,.021f);
        else speed=approach(actual,t.top()/72f,t.drive(actual)*(1-Math.abs(slip)*.013f));
        if(speed<=.05f)slip=0;
        rotation=t.yaw(speed)*steer+(slip-before)*.87f;
    }

    /** 沿目标方向移动不超过给定步长，到达后精确停在目标，避免零速抖动。 */
    private static float approach(float value,float target,float step){return value+net.minecraft.util.Mth.clamp(target-value,-step,step);}

    /** 硬碰撞或完全停稳后立刻释放漂移锁定，防止起步重新触发。 */
    void stop(){hold=0;slip=0;}
}
