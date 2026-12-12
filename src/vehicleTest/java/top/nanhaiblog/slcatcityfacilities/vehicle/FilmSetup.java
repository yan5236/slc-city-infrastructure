package top.nanhaiblog.slcatcityfacilities.vehicle;

import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.world.entity.Entity;

/** 仅在专用录制世界中构造第二名服务端玩家与打开真实创造标签。 */
final class FilmSetup {
    static ServerPlayer passenger;
    /** 选择实际注册的标签页并核实三个工具均在其中，反射只用于测试端的原版私有标签字段。 */
    static void inventory(Minecraft mc){
        var screen=new CreativeModeInventoryScreen(mc.player,mc.level.enabledFeatures(),true);
        var tab=BuiltInRegistries.CREATIVE_MODE_TAB.getValue(Identifier.fromNamespaceAndPath(Vehicles.ID,"vehicles"));
        if(!tab.contains(Vehicles.SPAWN.toStack())||!tab.contains(Vehicles.REMOVE.toStack())||!tab.contains(Vehicles.TUNER.toStack()))throw new AssertionError("tools missing");
        try{
            var field=CreativeModeInventoryScreen.class.getDeclaredField("selectedTab");
            field.setAccessible(true);
            field.set(null,tab);
        }catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
        mc.setScreen(screen);
    }
    /** 添加没有外部网络连接的测试乘客，使用真实乘坐关系检查双人同时在车内的情况。 */
    static void guest(Minecraft mc,int phase){
        int id=CarClient.cars.iterator().next().getId();
        var server=mc.getSingleplayerServer();
        server.execute(()->{
            var level=server.overworld();
            Car car=(Car)level.getEntity(id);
            if(phase==0){
                var profile=new GameProfile(UUID.randomUUID(),"Guest");
                passenger=new ServerPlayer(server,level,profile,ClientInformation.createDefault());
                passenger.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),passenger,CommonListenerCookie.createInitial(profile,false));
                passenger.snapTo(-3,-60,-.8,-90,10);
                server.getPlayerList().getPlayers().getFirst().connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(passenger)));
                level.addNewPlayer(passenger);
                passenger.connection.markClientLoaded();
                ImpactChecks.permissions(server.getPlayerList().getPlayers().getFirst(),passenger,car);
                car.toggle(1);
            }else if(phase==1){
                car.board(passenger,1);
                if(!passenger.isPassenger())throw new AssertionError("guest failed");
            }else{
                passenger.stopRiding();
                level.removePlayerImmediately(passenger,Entity.RemovalReason.DISCARDED);
                passenger=null;
            }
        });
    }
}
