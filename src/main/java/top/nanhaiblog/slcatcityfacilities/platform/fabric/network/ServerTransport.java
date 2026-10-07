//? if fabric {
/*package top.nanhaiblog.slcatcityfacilities.platform.fabric.network;

//? if >=1.21.1 {
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
//?}
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import top.nanhaiblog.slcatcityfacilities.network.ConfigNetworking;
import top.nanhaiblog.slcatcityfacilities.network.ConfigRequest;
import top.nanhaiblog.slcatcityfacilities.network.ConfigResponse;

/^* Fabric 协议五传输，只转换加载器收发入口，不复制业务校验。 ^/
public final class ServerTransport {
    /^* 会话和上传仍归共享服务端管理，不创建传输单例状态。 ^/
    private ServerTransport() {}
    /^* 注册有界双向载荷，Fabric 回调在服务器线程执行相同业务入口。 ^/
    public static void register() {
        //? if >=1.21.1 {
        PayloadTypeRegistry.playC2S().register(ConfigRequest.TYPE, ConfigRequest.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(ConfigResponse.TYPE, ConfigResponse.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ConfigRequest.TYPE,
                (request, context) -> ConfigNetworking.dispatch(context.player(), request));
        //?} else {
        /^ServerPlayNetworking.registerGlobalReceiver(ConfigRequest.TYPE.id(), (server, player, handler, buffer, sender) -> {
            var request = ConfigRequest.STREAM_CODEC.decode(buffer);
            server.execute(() -> ConfigNetworking.dispatch(player, request));
        });
        ^///?}
    }
    /^* 查询玩家声明的响应通道；未安装客户端协议时不建立主动订阅。 ^/
    public static boolean canSend(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, ConfigResponse.TYPE.id());
    }
    /^* 只发送给请求所属玩家，响应正文和预算由共享逻辑检查。 ^/
    public static void send(ServerPlayer player, ConfigResponse response) {
        //? if >=1.21.1 {
        ServerPlayNetworking.send(player, response);
        //?} else {
        /^var buffer = net.fabricmc.fabric.api.networking.v1.PacketByteBufs.create();
        ConfigResponse.STREAM_CODEC.encode(buffer, response);
        ServerPlayNetworking.send(player, ConfigResponse.TYPE.id(), buffer);
        ^///?}
    }
}

*///?}
