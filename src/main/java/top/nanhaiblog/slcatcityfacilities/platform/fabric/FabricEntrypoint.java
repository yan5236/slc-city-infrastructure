//? if fabric {
/*package top.nanhaiblog.slcatcityfacilities.platform.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import top.nanhaiblog.slcatcityfacilities.control.ControlEntity;
import top.nanhaiblog.slcatcityfacilities.control.LoadedControlReferences;
import top.nanhaiblog.slcatcityfacilities.network.ConfigSessions;
import top.nanhaiblog.slcatcityfacilities.platform.fabric.network.ServerTransport;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficEntities;

/^* Fabric 公共入口，只装配共享内容、协议和服务端生命周期。 ^/
public final class FabricEntrypoint implements ModInitializer {
    /^* 保持设施注册次序；以实际实体加载事件替代 NeoForge onLoad 扩展。 ^/
    @Override
    public void onInitialize() {
        TrafficBlocks.register();
        TrafficEntities.register();
        top.nanhaiblog.slcatcityfacilities.vehicle.Vehicles.bind();
        ServerTransport.register();
        net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((player,world,hand,entity,hit)->
                top.nanhaiblog.slcatcityfacilities.item.PlateConfiguratorItem.interact(player,hand,entity)?net.minecraft.world.InteractionResult.SUCCESS:net.minecraft.world.InteractionResult.PASS);
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player,world,hand,hit)->
                top.nanhaiblog.slcatcityfacilities.parking.ParkingPayments.interact(player,world,hand,hit.getBlockPos())?net.minecraft.world.InteractionResult.SUCCESS:net.minecraft.world.InteractionResult.PASS);
        ServerTickEvents.END_SERVER_TICK.register(ConfigSessions::tick);
        ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof ControlEntity control) LoadedControlReferences.track(control);
        });
    }
}

*///?}
