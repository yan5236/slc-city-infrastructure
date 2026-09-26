package top.nanhaiblog.slcatcityfacilities;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import top.nanhaiblog.slcatcityfacilities.client.ModernScreenCaptures;

/** 仅测试构建启用的 Fabric 客户端入口，执行同一组几何与界面断言后自动退出。 */
public final class FabricClientChecks implements ClientModInitializer {
    /** 将现有检查接到真实客户端生命周期，不进入玩家存档。 */
    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            try {
                ClientModelTests.tick(null);
                ModernScreenCaptures.tick(null);
                ModernScreenCaptures.frame(null);
            } catch (Exception error) { throw new IllegalStateException("Client verification failed", error); }
        });
    }
}
