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
        if(!tab.contains(new net.minecraft.world.item.ItemStack(Vehicles.SPAWN.get()))||!tab.contains(new net.minecraft.world.item.ItemStack(Vehicles.REMOVE.get()))||!tab.contains(new net.minecraft.world.item.ItemStack(Vehicles.TUNER.get())))throw new AssertionError("tools missing");
        try{
            var field=CreativeModeInventoryScreen.class.getDeclaredField("selectedTab");
            field.setAccessible(true);
            field.set(null,tab);
        }catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
        mc.setScreen(screen);
    }
    /** 在测试服建立无外部连接的玩家，先同步档案再加入场景，供乘坐和行人投影测试共用。 */
    static ServerPlayer player(ServerLevel level,double x,double z){
        var server=level.getServer();
        var profile=new GameProfile(UUID.randomUUID(),"Guest");
        var guest=new ServerPlayer(server,level,profile,ClientInformation.createDefault());
        guest.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),guest,CommonListenerCookie.createInitial(profile,false));
        guest.snapTo(x,-60,z,-90,10);
        server.getPlayerList().getPlayers().getFirst().connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(guest)));
        level.addNewPlayer(guest);
        guest.connection.markClientLoaded();
        return guest;
    }
    /** 添加或移除测试乘客，使用真实乘坐关系检查双人同时在车内的情况。 */
    static void guest(Minecraft mc,int phase){
        int id=CarClient.cars.iterator().next().getId();
        var server=mc.getSingleplayerServer();
        server.execute(()->{
            var level=server.overworld();
            Car car=(Car)level.getEntity(id);
            if(phase==0){
                passenger=player(level,-3,-.8);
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
