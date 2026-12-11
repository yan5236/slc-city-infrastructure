package top.nanhaiblog.slcatcityfacilities.mixin;

import net.minecraft.client.gui.font.FontManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.nanhaiblog.slcatcityfacilities.client.RoadClient;

/** 资源包字体、涂料材质变化后废弃只读渲染缓存，不重新读取或修改服务端档案。 */
@Mixin(FontManager.class)
public abstract class RoadResourceMixin {
    /** 等原生资源重载完成再释放旧字形图集引用，下一帧使用当前资源包重建。 */
    @Inject(method="apply",at=@At("TAIL"))
    private void roadResourcesChanged(CallbackInfo callback) {RoadClient.reloadResources();top.nanhaiblog.slcatcityfacilities.client.SignTextures.clear();}
}
