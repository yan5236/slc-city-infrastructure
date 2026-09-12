//? if neoforge {
package top.nanhaiblog.slcattrafficlights.platform.neoforge;

import top.nanhaiblog.slcattrafficlights.SLCATtrafficlights;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import top.nanhaiblog.slcattrafficlights.network.SignalNetworking;
import top.nanhaiblog.slcattrafficlights.registry.TrafficBlocks;

/** 模组公共入口，仅装配注册与服务端消息处理。 */
@Mod(SLCATtrafficlights.MODID)
public final class NeoForgeEntrypoint {

    /** 绑定设施注册和配置协议，不在公共入口加载客户端类。 */
    public NeoForgeEntrypoint(IEventBus modEventBus) {
        TrafficBlocks.register();
        top.nanhaiblog.slcattrafficlights.registry.TrafficEntities.register();
        top.nanhaiblog.slcattrafficlights.platform.neoforge.registry.ContentRegistration.bind(modEventBus);
        modEventBus.addListener(top.nanhaiblog.slcattrafficlights.platform.neoforge.network.ServerTransport::register);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) ->
                        top.nanhaiblog.slcattrafficlights.network.ConfigSessions.tick(event.getServer()));
    }
}

//?}
