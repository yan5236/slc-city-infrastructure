package top.nanhaiblog.slcatcityfacilities.network;
//? if fabric {
/*import top.nanhaiblog.slcatcityfacilities.platform.fabric.network.ServerTransport;
*///?} else {
import top.nanhaiblog.slcatcityfacilities.platform.neoforge.network.ServerTransport;
//?}


import com.mojang.serialization.Codec;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import top.nanhaiblog.slcatcityfacilities.storage.SavedDataTypes;
import top.nanhaiblog.slcatcityfacilities.control.*;

/** 存档实例内的短期编辑会话；不写磁盘，不使用跨服务器静态玩家表。 */
public final class ConfigSessions extends SavedData {
    private static final SavedDataTypes<ConfigSessions> TYPE = top.nanhaiblog.slcatcityfacilities.storage.SavedDataTypes.create("slcatcityfacilities_editor_sessions", ConfigSessions::new, Codec.INT.xmap(ignored -> new ConfigSessions(), ignored -> 0));
    private final Map<UUID, Session> players = new HashMap<>();
    /** 单玩家上下文；结果缓存有界，离开设备或超时后整体回收。 */
    public static final class Session {
        public final UUID token = UUID.randomUUID();
        public final BlockPos pos;
        public final String dimension;
        public final String identity;
        public String mode="device";
        public net.minecraft.world.InteractionHand hand=net.minecraft.world.InteractionHand.MAIN_HAND;
        public UUID target;
        public top.nanhaiblog.slcatcityfacilities.roadmarking.RoadDraft road;
        public long touched;
        public long catalogRevision = -1;
        public PlanTransfer upload;
        public byte[] download;
        public final Map<UUID, ConfigResponse> results = new LinkedHashMap<>();
        public final Map<UUID, ConfigResponse> recent = new LinkedHashMap<>();
        /** 暂存对象与重试缓存共同计入预算，不把消息缓存藏在预算之外。 */
        public long charge() {
            return (upload == null ? 0 : upload.charge()) + (download == null ? 0 : download.length * 8L)
                    + (road == null ? 0 : road.path.size() * 32L + road.expected.size() * 96L + road.candidates.size() * 128L)
                    + java.util.stream.Stream.concat(results.values().stream(), recent.values().stream())
                    .mapToLong(r -> 256L + r.data().length() * 2L).sum();
        }
        public UUID mutationRequest;
        public UUID deleteToken;
        public UUID deleteGroup;
        public long deleteRevision;
        public long deleteExpires;
        /** 保存设备身份与维度，使原位置新设备不能复用权限上下文。 */
        public Session(ServerPlayer player, BlockPos pos, String identity, long now) {
            this.pos = pos.immutable(); this.identity = identity;
            dimension = player.level().dimension().identifier().toString(); touched = now;
        }
    }
    /** 临时状态不需要初始化业务目录。 */
    private ConfigSessions() {}
    /** 所有维度共用本服务器的短期会话，服务器销毁时自然释放。 */
    public static ConfigSessions get(ServerPlayer player) {
        return TYPE.computeIfAbsent(player.level().getServer().overworld().getDataStorage());
    }
    /** 共同时间基准使用主世界游戏刻。 */
    public static long now(ServerPlayer player) { return player.level().getServer().overworld().getGameTime(); }
    /** 打开新设备时替换该玩家旧会话和未提交上传。 */
    public Session open(ServerPlayer player, BlockPos pos, String identity) {
        cleanup(player); Session session = new Session(player, pos, identity, now(player));
        players.put(player.getUUID(), session); return session;
    }
    /** 返回仍有效的道路草稿；工具切换或超时会先清理，不复用设备令牌。 */
    public Session road(ServerPlayer player) {
        cleanup(player); var session = players.get(player.getUUID());
        return session != null && session.mode.equals("road") ? session : null;
    }
    /** 每次请求复核设备、距离、维度和权限，失效即回收。 */
    public Session require(ServerPlayer player, UUID token) {
        cleanup(player); Session session = players.get(player.getUUID());
        if (session == null || !session.token.equals(token) || !valid(player, session)) {
            players.remove(player.getUUID()); throw new IllegalArgumentException("error.slcatcityfacilities.session_expired");
        }
        session.touched = now(player); return session;
    }
    /** 汇总当前暂存收费，上传和下载均计入服务器资源预算。 */
    public long charge() {
        return players.values().stream().mapToLong(Session::charge).sum();
    }
    /** 每秒回收失效会话；仅信号配置会话订阅目录变化，模型会话不创建或读取信号目录。 */
    public static void tick(net.minecraft.server.MinecraftServer server) {
        top.nanhaiblog.slcatcityfacilities.roadmarking.RoadStorage.tick(server);
        if (server.getTickCount() % 20 != 0) return;
        var sessions = TYPE.get(server.overworld().getDataStorage());
        if (sessions == null) return;
        long now = server.overworld().getGameTime();
        sessions.players.entrySet().removeIf(e -> {
            var player = server.getPlayerList().getPlayer(e.getKey());
            return player == null || now - e.getValue().touched > 1200 || !valid(player, e.getValue());
        });
        if (sessions.players.isEmpty()) return;
        var catalogSessions = sessions.players.entrySet().stream().filter(entry ->
                entry.getValue().mode.equals("device") && !(server.getPlayerList().getPlayer(entry.getKey()).level().getBlockEntity(entry.getValue().pos)
                        instanceof top.nanhaiblog.slcatcityfacilities.model.ModelVariantTarget)).toList();
        if (catalogSessions.isEmpty()) return;
        top.nanhaiblog.slcatcityfacilities.group.GroupCatalog catalog;
        try { catalog = top.nanhaiblog.slcatcityfacilities.group.GroupCatalogStorage.get(server.overworld()).catalog(); }
        catch (IllegalStateException damaged) { return; }
        for (var entry : catalogSessions) {
            var session = entry.getValue();
            if (session.catalogRevision != catalog.revision()) {
                session.catalogRevision = catalog.revision();
                ServerTransport.send(server.getPlayerList().getPlayer(entry.getKey()),
                        new ConfigResponse(session.token, new UUID(0, 0), "catalogChanged", "{}"));
            }
        }
    }
    /** 断线、换维度、超时与离开设备都释放临时数据。 */
    public void cleanup(ServerPlayer source) {
        long now = now(source); var server = source.level().getServer();
        players.entrySet().removeIf(e -> {
            var player = server.getPlayerList().getPlayer(e.getKey());
            return player == null || now - e.getValue().touched > 1200 || !valid(player, e.getValue());
        });
    }
    /** 校验上下文而不强制加载目标区块；通用模型设备必须继续持有模型工具。 */
    private static boolean valid(ServerPlayer player, Session s) {
        if(s.mode.equals("road"))return RoadNetworking.valid(player,s);
        if(s.mode.equals("plate"))return player.level().dimension().identifier().toString().equals(s.dimension) && ParkingNetworking.validPlate(player,s);
        if (!player.level().dimension().identifier().toString().equals(s.dimension)
                || !ControlAccess.allowed(player, s.pos, true)) return false;
        var entity = player.level().getBlockEntity(s.pos);
        if(s.mode.equals("road_sign"))return ControlAccess.hasWrench(player) && entity instanceof top.nanhaiblog.slcatcityfacilities.roadsign.SignEntity sign && sign.identity.equals(s.identity);
        if(s.mode.equals("parking"))return ControlAccess.hasWrench(player) && s.identity.equals(top.nanhaiblog.slcatcityfacilities.parking.ParkingLinks.identity(entity));
        if (entity instanceof top.nanhaiblog.slcatcityfacilities.model.ModelVariantTarget target)
            return ConfigNetworking.hasModelTool(player) && target.identity().equals(s.identity);
        if (!ControlAccess.hasWrench(player)) return false;
        return entity instanceof ControllerEntity c && c.identity().equals(s.identity)
                || entity instanceof SignalEntity lamp && lamp.identity().equals(s.identity);
    }
    /** 临时会话永不进入存档，重启不能复用旧令牌。 */
    @Override public boolean isDirty() { return false; }
    //? if <1.21.11 {
    /*// 旧版要求显式返回存档标签，沿用同一 Codec 的字段布局。
    @Override
    //? if >=1.21.1 {
    public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
    //?} else {
    /^public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag) {
    ^///?}
        return tag;
    }
    *///?}
}
