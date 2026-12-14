package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.server.level.ServerPlayer;

/** 把不同年代的原版骑乘输入统一为油门、方向和制动三个值。 */
record DriverInput(int throttle,int wheel,boolean jump) {
    static final DriverInput NONE=new DriverInput(0,0,false);
    /** 原版横轴向左为正，车轮角度向右为正，对角输入仍按两个完整按键计算。 */
    static DriverInput axes(float forward,float left,boolean brake){
        return new DriverInput((int)Math.signum(forward),-(int)Math.signum(left),brake);
    }
    /** 只读取本车核验过的主驾，空座既不加速也不点亮制动灯。 */
    static DriverInput read(ServerPlayer driver){
        if(driver==null)return NONE;
        //? if >=1.21.11 {
        var input=driver.getLastClientInput();
        return axes((input.forward()?1:0)-(input.backward()?1:0),(input.left()?1:0)-(input.right()?1:0),input.jump());
        //?} else {
        /*return axes(driver.zza,driver.xxa,((top.nanhaiblog.slcatcityfacilities.vehicle.mixin.RiderInputAccess)driver).slcatJumping());
        *///?}
    }
}
