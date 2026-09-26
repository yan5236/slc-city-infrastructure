package top.nanhaiblog.slcatcityfacilities;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;

/** 测试专用真实服务端玩家，游戏模式和物品掉落均走原生逻辑。 */
public final class GameTestPlayers {
    /** 工厂不保存玩家状态，不创建自身实例。 */
    private GameTestPlayers() {}

    /** 使用内存连接加入隔离测试世界；调用方负责设置模式并在结束时移除玩家。 */
    public static ServerPlayer create(GameTestHelper helper) {
        var level = helper.getLevel();
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "signal-check"), false);
        var player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        return player;
    }
}
