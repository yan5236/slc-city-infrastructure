package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.util.function.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
//? if fabric {
/*import net.fabricmc.fabric.api.networking.v1.*;
*///?} else {
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
//?}

/** 七条车辆通道共用同一份字段定义。旧 Fabric 先在回调内解码，再将不可变请求交回主线程。 */
final class VehiclePackets {
    record Channel<T extends CustomPacketPayload>(CustomPacketPayload.Type<T> type, StreamCodec<FriendlyByteBuf,T> codec) {
        /** 用同一对有界读写器构造原生或旧版封装的编解码器。 */
        Channel(CustomPacketPayload.Type<T> type,BiConsumer<FriendlyByteBuf,T> write,Function<FriendlyByteBuf,T> read){
            this(type,CustomPacketPayload.codec((msg,buf)->write.accept(buf,msg),read::apply));
        }
        //? if <1.21.1 {
        /*// 旧通道按消息新建缓冲区，所有权交给加载器，禁止跨收件人复用。
        FriendlyByteBuf encode(T message){
            var buffer=PacketByteBufs.create();
            codec.encode(buffer,message);
            return buffer;
        }
        *///?}
    }
    static final Channel<Vehicles.Action> ACTION=new Channel<>(Vehicles.Action.TYPE,(b,m)->b.writeByte(m.action()),b->new Vehicles.Action(b.readByte()));
    static final Channel<Workshop.Order> ORDER=new Channel<>(Workshop.Order.TYPE,Workshop.Order::write,Workshop.Order::read);
    static final Channel<Workshop.Request> WORKSHOP=new Channel<>(Workshop.Request.TYPE,Workshop.Request::write,Workshop.Request::read);
    static final Channel<Workshop.Roster> ROSTER=new Channel<>(Workshop.Roster.TYPE,Workshop.Roster::write,Workshop.Roster::read);
    static final Channel<Cabin.Request> INPUT=new Channel<>(Cabin.Request.TYPE,Cabin.Request::write,Cabin.Request::read);
    static final Channel<Cabin.State> STATE=new Channel<>(Cabin.State.TYPE,Cabin.State::write,Cabin.State::read);
    static final Channel<Cabin.Audio> AUDIO=new Channel<>(Cabin.Audio.TYPE,Cabin.Audio::write,Cabin.Audio::read);

    //? if neoforge {
    /** 使用同一协议版本注册普通请求、单向回包和乘员双向音频。 */
    static void register(RegisterPayloadHandlersEvent event){
        var reg=event.registrar("3");
        server(reg,ACTION,(p,a)->CarUse.act(p,a.action()));
        server(reg,ORDER,Workshop::order);
        server(reg,WORKSHOP,Workshop::handle);
        server(reg,INPUT,Cabin::input);
        //? if >=1.21.11 {
        reg.playToClient(ROSTER.type(),ROSTER.codec());
        reg.playToClient(STATE.type(),STATE.codec());
        reg.playBidirectional(AUDIO.type(),AUDIO.codec(),(msg,ctx)->{
            if(ctx.player() instanceof ServerPlayer p)Cabin.audio(p,msg);
        });
        //?} else {
        /*reg.playToClient(ROSTER.type(),ROSTER.codec(),(msg,ctx)->VehicleClientPackets.roster(msg));
        reg.playToClient(STATE.type(),STATE.codec(),(msg,ctx)->DeckClient.update(msg));
        reg.playBidirectional(AUDIO.type(),AUDIO.codec(),(msg,ctx)->{
            if(ctx.player() instanceof ServerPlayer p)Cabin.audio(p,msg);
            else DeckClient.receive(msg);
        });
        *///?}
    }
    /** 默认主线程回调只接受来自实际服务端玩家的请求。 */
    private static <T extends CustomPacketPayload> void server(PayloadRegistrar reg,Channel<T> ch,BiConsumer<ServerPlayer,T> handle){
        reg.playToServer(ch.type(),ch.codec(),(msg,ctx)->{
            if(ctx.player() instanceof ServerPlayer p)handle.accept(p,msg);
        });
    }
    //?} else {
    /*// 公共入口先声明回包类型，专服不引用任何客户端接收器。
    static void register(){
        //? if >=1.21.1 {
        PayloadTypeRegistry.playS2C().register(ROSTER.type(),ROSTER.codec());
        PayloadTypeRegistry.playS2C().register(STATE.type(),STATE.codec());
        PayloadTypeRegistry.playS2C().register(AUDIO.type(),AUDIO.codec());
        //?}
        server(ACTION,(p,a)->CarUse.act(p,a.action()));
        server(ORDER,Workshop::order);
        server(WORKSHOP,Workshop::handle);
        server(INPUT,Cabin::input);
        server(AUDIO,Cabin::audio);
    }
    // 旧网络线程离开回调后不能再读取缓冲区，先完整解码再排队。
    private static <T extends CustomPacketPayload> void server(Channel<T> ch,BiConsumer<ServerPlayer,T> handle){
        //? if >=1.21.1 {
        PayloadTypeRegistry.playC2S().register(ch.type(),ch.codec());
        ServerPlayNetworking.registerGlobalReceiver(ch.type(),(msg,ctx)->handle.accept(ctx.player(),msg));
        //?} else {
        /^ServerPlayNetworking.registerGlobalReceiver(ch.type().id(),(server,player,handler,buf,sender)->{
            T msg=ch.codec().decode(buf);
            server.execute(()->handle.accept(player,msg));
        });
        ^///?}
    }
    *///?}

    /** 只向业务校验后的单个玩家发送消息，不向普通追踪者广播车库或座舱数据。 */
    static <T extends CustomPacketPayload> void send(ServerPlayer player,Channel<T> ch,T message){
        //? if neoforge {
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,message);
        //?} else if >=1.21.1 {
        /*ServerPlayNetworking.send(player,message);
        *///?} else {
        /*ServerPlayNetworking.send(player,ch.type().id(),ch.encode(message));
        *///?}
    }
}
