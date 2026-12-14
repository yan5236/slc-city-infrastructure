package top.nanhaiblog.slcatcityfacilities.vehicle.mixin;

import com.mojang.blaze3d.audio.Channel;
import java.util.Map;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.nanhaiblog.slcatcityfacilities.vehicle.DeckClient;

/** 只暂停原版背景配乐对应的通道。所有声源操作交由游戏音频线程，通道释放后自动失效。 */
@Mixin(SoundEngine.class)
abstract class CabinSoundMixin {
    @Shadow @Final private Map<SoundInstance,ChannelAccess.ChannelHandle> instanceToChannel;
    @Unique private ChannelAccess.ChannelHandle slcatHeldChannel;

    /** 选曲逻辑在音效更新之前运行。按实例取得当前通道，兼容延迟加载的流，结束接管时原位续播。 */
    @Inject(method="tick",at=@At("HEAD"))
    private void slcatSyncMusic(boolean paused,CallbackInfo callback){
        SoundInstance track=DeckClient.heldMusic();
        var target=track==null?null:instanceToChannel.get(track);
        if(slcatHeldChannel!=null&&slcatHeldChannel!=target)slcatHeldChannel.execute(Channel::unpause);
        slcatHeldChannel=target;
        if(target!=null)target.execute(Channel::pause);
    }

    /** 收起 GUI 会触发游戏统一恢复声音，在同一音频队列中紧接着重新暂停被车机接管的配乐。 */
    @Inject(method="resume",at=@At("RETURN"))
    private void slcatKeepMusicPaused(CallbackInfo callback){
        if(slcatHeldChannel!=null)slcatHeldChannel.execute(Channel::pause);
    }
}
