//? if neoforge {
package top.nanhaiblog.slcatcityfacilities.platform.neoforge.network;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import top.nanhaiblog.slcatcityfacilities.network.ConfigNetworking;
import top.nanhaiblog.slcatcityfacilities.network.ConfigRequest;
import top.nanhaiblog.slcatcityfacilities.network.ConfigResponse;

/** NeoForge 协议五传输适配，业务校验始终由共享服务端入口执行。 */
public final class ServerTransport {
    /** 传输适配无会话状态，会话仍归当前存档所有。 */
    private ServerTransport() {}
    /** 以原默认主线程处理请求，公共端只声明客户端响应类型。 */
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("5");
        registrar.playToServer(ConfigRequest.TYPE, ConfigRequest.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) ConfigNetworking.dispatch(player, payload);
        });
        //? if >=1.21.11 {
        registrar.playToClient(ConfigResponse.TYPE, ConfigResponse.STREAM_CODEC);
        //?} else {
        /*registrar.playToClient(ConfigResponse.TYPE, ConfigResponse.STREAM_CODEC,
                (payload, context) -> top.nanhaiblog.slcatcityfacilities.client.EditorSession.receive(payload));
        *///?}
    }
    /** 只向已验证的目标玩家发送响应，不扩大广播范围。 */
    public static void send(ServerPlayer player, ConfigResponse response) {
        PacketDistributor.sendToPlayer(player, response);
    }
    /** 查询连接已协商的响应通道；主动世界订阅只向支持本协议的玩家推送。 */
    public static boolean canSend(ServerPlayer player) {
        return net.neoforged.neoforge.network.registration.NetworkRegistry.hasChannel(player.connection, ConfigResponse.TYPE.id());
    }
}

//?}
