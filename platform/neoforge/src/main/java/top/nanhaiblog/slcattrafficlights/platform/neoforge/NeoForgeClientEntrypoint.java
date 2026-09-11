package top.nanhaiblog.slcattrafficlights.platform.neoforge;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import top.nanhaiblog.slcattrafficlights.SkeletonBootstrap;

/** 仅客户端构造的 NeoForge 入口，专用服务端不会加载。 */
@Mod(value = SkeletonBootstrap.MOD_ID, dist = Dist.CLIENT)
public final class NeoForgeClientEntrypoint {
    /** 记录客户端装配入口，不引入业务渲染实现。 */
    public NeoForgeClientEntrypoint() {
        SkeletonBootstrap.initialize("neoforge", "client");
    }
}
