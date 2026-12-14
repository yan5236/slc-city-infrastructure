package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.network.chat.Component;

/** 车辆画布使用游戏当前语言，服务端提示则保留可翻译组件直到客户端显示。 */
final class VehicleText {
    /** 每次绘制才解析语言键和参数，切换语言后不复用旧字符串。 */
    static String tr(String key,Object... args){return Component.translatable("vehicle."+key,args).getString();}
}
