package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.sounds.*;

/** 车辆音效统一注册，瞬态声音只由服务端广播一次。 */
public final class CarAudio {
    /** 统一枚举声音路径，平台只接收稳定键与延迟工厂。 */
    static void register(java.util.function.BiConsumer<String,java.util.function.Supplier<SoundEvent>> registry){
        for(String key:new String[]{"open","close","start","motor","brake","crash","music","relay"})
            registry.accept("s7_"+key,()->sound(key));
        for(String name:new String[]{"indicator_stalk","indicator_return","s12_relay"})
            registry.accept(name,()->event(name));
    }
    /** 为车型表指定的仪表声音保留完整资源名称，避免强制套用某款车的前缀。 */
    static SoundEvent event(String name){
        return SoundEvent.createVariableRangeEvent(top.nanhaiblog.slcatcityfacilities.compat.Ids.of(Vehicles.ID,name));
    }
    /** 根据短名称生成与资源清单一致的衰减音源。 */
    public static SoundEvent sound(String key){
        return SoundEvent.createVariableRangeEvent(top.nanhaiblog.slcatcityfacilities.compat.Ids.of(Vehicles.ID,"s7_"+key));
    }
    /** 在车辆当前位置播放近距离机械声，音高由调用侧指定。 */
    static void play(Car car,String key,float pitch){
        car.level().playSound(null,car.getX(),car.getY(),car.getZ(),sound(key),SoundSource.NEUTRAL,.7f,pitch);
    }
}
