package top.nanhaiblog.slcattrafficlights.platform.fabric;

import net.fabricmc.api.ClientModInitializer;
import top.nanhaiblog.slcattrafficlights.SkeletonBootstrap;

/** 仅由 Fabric 客户端加载的入口，与公共初始化分离。 */
public final class FabricClientEntrypoint implements ClientModInitializer {
    /** 记录客户端入口加载，暂不安装渲染或界面业务。 */
    @Override
    public void onInitializeClient() {
        SkeletonBootstrap.initialize("fabric", "client");
    }
}
