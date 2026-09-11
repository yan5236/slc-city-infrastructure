package top.nanhaiblog.slcattrafficlights.platform.neoforge;

import net.neoforged.fml.common.Mod;
import top.nanhaiblog.slcattrafficlights.SkeletonBootstrap;

/** NeoForge 公共入口，不引用任何客户端类型。 */
@Mod(SkeletonBootstrap.MOD_ID)
public final class NeoForgeEntrypoint {
    /** 由加载器构造并记录公共初始化，暂不装配业务。 */
    public NeoForgeEntrypoint() {
        SkeletonBootstrap.initialize("neoforge", "common");
    }
}
