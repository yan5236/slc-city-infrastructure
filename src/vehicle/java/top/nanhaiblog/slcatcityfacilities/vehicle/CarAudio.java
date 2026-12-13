package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.*;
import net.neoforged.neoforge.registries.DeferredRegister;

/** 车辆音效统一注册，瞬态声音只由服务端广播一次。 */
public final class CarAudio {
    static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(Registries.SOUND_EVENT,Vehicles.ID);
    static {
        for(String key:new String[]{"open","close","start","motor","brake","crash","music","relay"})SOUNDS.register("s7_"+key,()->sound(key));
        for(String name:new String[]{"indicator_stalk","indicator_return","s12_relay"})
            SOUNDS.register(name,()->event(name));
    }
    /** 为车型表指定的仪表声音保留完整资源名称，避免强制套用某款车的前缀。 */
    static SoundEvent event(String name){
        return SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Vehicles.ID,name));
    }
    /** 根据短名称生成与资源清单一致的衰减音源。 */
    public static SoundEvent sound(String key){
        return SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Vehicles.ID,"s7_"+key));
    }
    /** 在车辆当前位置播放近距离机械声，音高由调用侧指定。 */
    static void play(Car car,String key,float pitch){
        car.level().playSound(null,car.getX(),car.getY(),car.getZ(),sound(key),SoundSource.NEUTRAL,.7f,pitch);
    }
}
