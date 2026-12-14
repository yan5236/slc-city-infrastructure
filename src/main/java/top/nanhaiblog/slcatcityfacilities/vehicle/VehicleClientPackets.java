package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import static top.nanhaiblog.slcatcityfacilities.vehicle.VehiclePackets.*;
//? if fabric {
/*import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
*///?}

/** 客户端专属的请求发送与接收器，不让专服初始化界面或声音。 */
final class VehicleClientPackets {
    /** 仅向仍打开的本人车库投递列表，换世界后不缓存车单。 */
    static void roster(Workshop.Roster packet){
        if(Minecraft.getInstance().screen instanceof Garage g)g.receive(packet.rows());
    }
    //? if fabric {
    /*// 三条回包各自复用公共端声明过的类型和解码器。
    static void register(){
        receive(ROSTER,VehicleClientPackets::roster);
        receive(STATE,DeckClient::update);
        receive(AUDIO,DeckClient::receive);
    }
    // 旧 Fabric 必须在网络回调内读完消息，界面和音频状态只在客户端线程更新。
    private static <T extends CustomPacketPayload> void receive(Channel<T> ch,java.util.function.Consumer<T> handler){
        //? if >=1.21.1 {
        ClientPlayNetworking.registerGlobalReceiver(ch.type(),(msg,ctx)->handler.accept(msg));
        //?} else {
        /^ClientPlayNetworking.registerGlobalReceiver(ch.type().id(),(client,listener,buf,sender)->{
            T msg=ch.codec().decode(buf);
            client.execute(()->handler.accept(msg));
        });
        ^///?}
    }
    *///?} else if >=1.21.11 {
    /** 新版 NeoForge 在物理客户端单独注册下行处理器。 */
    static void register(net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent event){
        event.register(ROSTER.type(),(msg,ctx)->roster(msg));
        event.register(STATE.type(),(msg,ctx)->DeckClient.update(msg));
        event.register(AUDIO.type(),(msg,ctx)->DeckClient.receive(msg));
    }
    //?}
    /** 旧通道显式使用同一协议的编码函数，现代通道由平台按载荷类型编码。 */
    static <T extends CustomPacketPayload> void send(Channel<T> ch,T message){
        //? if neoforge && >=1.21.11 {
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(message);
        //?} else if neoforge {
        /*net.neoforged.neoforge.network.PacketDistributor.sendToServer(message);
        *///?} else if >=1.21.1 {
        /*ClientPlayNetworking.send(message);
        *///?} else {
        /*ClientPlayNetworking.send(ch.type().id(),ch.encode(message));
        *///?}
    }
}
