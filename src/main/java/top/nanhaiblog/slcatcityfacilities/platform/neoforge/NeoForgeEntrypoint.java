//? if neoforge {
package top.nanhaiblog.slcatcityfacilities.platform.neoforge;

import top.nanhaiblog.slcatcityfacilities.SLCatCityFacilities;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import top.nanhaiblog.slcatcityfacilities.network.SignalNetworking;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks;

/** 模组公共入口，仅装配注册与服务端消息处理。 */
@Mod(SLCatCityFacilities.MODID)
public final class NeoForgeEntrypoint {

    /** 绑定设施注册和配置协议，不在公共入口加载客户端类。 */
    public NeoForgeEntrypoint(IEventBus modEventBus) {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific event)->{
            if(top.nanhaiblog.slcatcityfacilities.item.PlateConfiguratorItem.interact(event.getEntity(),event.getHand(),event.getTarget())) {
                event.setCanceled(true);event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            }
        });
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event)->{
            if(top.nanhaiblog.slcatcityfacilities.item.PlateConfiguratorItem.interact(event.getEntity(),event.getHand(),event.getTarget())) {
                event.setCanceled(true);event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            }
        });
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event)->{
            if(top.nanhaiblog.slcatcityfacilities.parking.ParkingPayments.interact(event.getEntity(),event.getLevel(),event.getHand(),event.getPos())) {
                event.setCanceled(true);event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            }
        });
        TrafficBlocks.register();
        top.nanhaiblog.slcatcityfacilities.registry.TrafficEntities.register();
        top.nanhaiblog.slcatcityfacilities.platform.neoforge.registry.ContentRegistration.bind(modEventBus);
        modEventBus.addListener(top.nanhaiblog.slcatcityfacilities.platform.neoforge.network.ServerTransport::register);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) ->
                        top.nanhaiblog.slcatcityfacilities.network.ConfigSessions.tick(event.getServer()));
    }
}

//?}
