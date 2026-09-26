//? if neoforge {
package top.nanhaiblog.slcatcityfacilities.platform.neoforge.client;

//? if >=1.21.11 {
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
//?} else {
/*import net.neoforged.neoforge.network.PacketDistributor;
*///?}
import top.nanhaiblog.slcatcityfacilities.network.ConfigRequest;

/** NeoForge 客户端请求适配，只负责发送，编辑草稿与重试保持共享。 */
public final class ClientTransport {
    /** 无连接缓存或静态玩家状态。 */
    private ClientTransport() {}
    /** 将已编码的有界请求发送到当前连接的服务端。 */
    public static void send(ConfigRequest request) {
        //? if >=1.21.11 {
        ClientPacketDistributor.sendToServer(request);
        //?} else {
        /*PacketDistributor.sendToServer(request);
        *///?}
    }
}

//?}
