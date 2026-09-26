//? if fabric {
/*package top.nanhaiblog.slcatcityfacilities.platform.fabric.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import top.nanhaiblog.slcatcityfacilities.network.ConfigRequest;

/^* Fabric 客户端传输适配，草稿、分块与请求重试保持共享。 ^/
public final class ClientTransport {
    /^* 无连接缓存，不持有跨服务器状态。 ^/
    private ClientTransport() {}
    /^* 向当前服务端发送原协议五有界请求。 ^/
    public static void send(ConfigRequest request) {
        //? if >=1.21.1 {
        ClientPlayNetworking.send(request);
        //?} else {
        /^var buffer = net.fabricmc.fabric.api.networking.v1.PacketByteBufs.create();
        ConfigRequest.STREAM_CODEC.encode(buffer, request);
        ClientPlayNetworking.send(ConfigRequest.TYPE.id(), buffer);
        ^///?}
    }
}

*///?}