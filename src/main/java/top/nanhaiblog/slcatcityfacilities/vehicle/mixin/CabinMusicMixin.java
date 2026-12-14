package top.nanhaiblog.slcatcityfacilities.vehicle.mixin;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.MusicManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.nanhaiblog.slcatcityfacilities.vehicle.DeckClient;

/** 车机播放期间保留原版曲目与下一首的倒计时，不改变音量和音乐频率选项。 */
@Mixin(MusicManager.class)
abstract class CabinMusicMixin {
    @Shadow private SoundInstance currentMusic;

    /** 在原版淡入、换曲和选曲前冻结调度，原本没有配乐时也不会突然开始另一首。 */
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void slcatHoldMusic(CallbackInfo callback){
        if(DeckClient.holdMusic(currentMusic))callback.cancel();
    }
}
