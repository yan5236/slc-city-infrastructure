package top.nanhaiblog.slcattrafficlights.platform.fabric;

import net.fabricmc.api.ModInitializer;
import top.nanhaiblog.slcattrafficlights.SkeletonBootstrap;

/** Fabric 公共入口，独立服务端可安全加载。 */
public final class FabricEntrypoint implements ModInitializer {
    /** 初始化公共骨架；本阶段不注册方块、物品或业务事件。 */
    @Override
    public void onInitialize() {
        SkeletonBootstrap.initialize("fabric", "common");
    }
}
