package top.nanhaiblog.slcatcityfacilities.network;
//? if fabric {
/*import top.nanhaiblog.slcatcityfacilities.platform.fabric.network.ServerTransport;
*///?} else {
import top.nanhaiblog.slcatcityfacilities.platform.neoforge.network.ServerTransport;
//?}


import com.google.gson.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import top.nanhaiblog.slcatcityfacilities.control.*;
import top.nanhaiblog.slcatcityfacilities.group.*;
import top.nanhaiblog.slcatcityfacilities.block.*;

/** 配置协议五的服务端编排；目录、传输和设备写入各自校验。 */
public final class ConfigNetworking {
    private static final Gson JSON = new Gson();
    private static final UUID OPEN_REQUEST = new UUID(0, 0);
    /** 注册入口不创建业务状态。 */
    private ConfigNetworking() {}
    /** 大分类先在线程外分配名称；最终提交仍在主线程复核权限与相关对象版本。 */
    public static void dispatch(ServerPlayer player, ConfigRequest request) {
        try {
            if (request.action().equals("mutate")) {
                JsonObject data = JsonParser.parseString(request.data()).getAsJsonObject();
                var session = ConfigSessions.get(player).require(player, request.session());
                if (!session.mode.equals("device") || player.level().getBlockEntity(session.pos) instanceof top.nanhaiblog.slcatcityfacilities.model.ModelVariantTarget)
                    throw new IllegalArgumentException("error.slcatcityfacilities.invalid_options");
                if (request.request().equals(session.mutationRequest)) return;
                var catalog = GroupCatalogStorage.get((net.minecraft.server.level.ServerLevel) player.level()).catalog();
                if (data.get("operation").getAsString().equals("deleteCategory") && catalog.snapshot().groups().size() > 512
                        && !session.results.containsKey(request.request())) {
                    if (request.request().equals(session.mutationRequest)) return;
                    if (session.mutationRequest != null) throw new IllegalArgumentException("error.slcatcityfacilities.catalog_busy");
                    var snapshot = catalog.snapshot();
                    UUID id = UUID.fromString(data.get("id").getAsString()); long revision = data.get("revision").getAsLong();
                    reserveResult(player, session); session.mutationRequest = request.request();
                    var server = player.level().getServer();
                    java.util.concurrent.CompletableFuture.supplyAsync(() -> CategoryRemoval.prepare(snapshot, id, revision))
                            .whenComplete((prepared, failure) -> server.execute(() -> {
                                ConfigResponse response;
                                try {
                                    ConfigSessions.get(player).require(player, request.session());
                                    if (failure != null) throw new IllegalArgumentException("error.slcatcityfacilities.category_merge");
                                    GroupCatalogStorage.get((net.minecraft.server.level.ServerLevel) player.level()).catalog().applyRemoval(prepared);
                                    response = response(session, request.request(), "ok", new JsonObject());
                                } catch (RuntimeException invalid) {
                                    JsonObject error = new JsonObject(); error.addProperty("error", "error.slcatcityfacilities.category_access_changed");
                                    response = response(session, request.request(), "error", error);
                                }
                                session.mutationRequest = null; cache(session, request.request(), response, request.action());
                                ServerTransport.send(player, response);
                            }));
                    return;
                }
            }
        } catch (RuntimeException invalid) { /* 普通入口返回同样的有界错误响应。 */ }
        ServerTransport.send(player, apply(player, request));
    }
    /** 设备扳手入口建立短期上下文，发送小配置快照而非完整目录。 */
    public static void open(ServerPlayer player, BlockPos pos) {
        if (!ControlAccess.hasWrench(player) || !ControlAccess.allowed(player, pos, true)) return;
        var entity = player.level().getBlockEntity(pos);
        String identity = entity instanceof top.nanhaiblog.slcatcityfacilities.roadsign.SignEntity sign ? sign.identity : entity instanceof ControllerEntity c ? c.identity() : entity instanceof SignalEntity s ? s.identity() : top.nanhaiblog.slcatcityfacilities.parking.ParkingLinks.identity(entity);
        if (identity == null) return;
        var sessions = ConfigSessions.get(player); var session = sessions.open(player, pos, identity);
        if(entity instanceof top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity || entity instanceof top.nanhaiblog.slcatcityfacilities.parking.ParkingServerEntity)session.mode="parking";
        if(entity instanceof top.nanhaiblog.slcatcityfacilities.roadsign.SignEntity)session.mode="road_sign";
        try { ServerTransport.send(player, response(session, OPEN_REQUEST, "open", device(player, session))); }
        catch (RuntimeException invalid) { player.displayClientMessage(net.minecraft.network.chat.Component.translatable("error.slcatcityfacilities.read_config"), true); }
    }
    /** 模型工具建立同一套短期设备会话；只支持实现通用外观契约的实体。 */
    public static void openModel(ServerPlayer player, BlockPos pos) {
        if (!hasModelTool(player) || !ControlAccess.allowed(player, pos, true)
                || !(player.level().getBlockEntity(pos) instanceof top.nanhaiblog.slcatcityfacilities.model.ModelVariantTarget target)) return;
        var session = ConfigSessions.get(player).open(player, pos, target.identity());
        ServerTransport.send(player, response(session, OPEN_REQUEST, "open", device(player, session)));
    }
    /** 每次请求重新检查主副手工具，防止放下工具后继续写入。 */
    public static boolean hasModelTool(ServerPlayer player) {
        var tool = top.nanhaiblog.slcatcityfacilities.registry.TrafficItems.MODEL_TRANSFORMER.get();
        return player.getMainHandItem().is(tool) || player.getOffhandItem().is(tool);
    }
    /** 返回设备快照；模型提供自己的列表，柜体方案仅缓存在本会话并由客户端分块拉取。 */
    private static JsonObject device(ServerPlayer player, ConfigSessions.Session session) {
        if(session.mode.equals("road_sign"))return ((top.nanhaiblog.slcatcityfacilities.roadsign.SignEntity)player.level().getBlockEntity(session.pos)).snapshot();
        if(session.mode.equals("parking")||session.mode.equals("plate"))return ParkingNetworking.snapshot(player,session);
        JsonObject data = new JsonObject(); data.addProperty("pos", session.pos.asLong()); data.addProperty("identity", session.identity);
        var entity = player.level().getBlockEntity(session.pos);
        if (entity instanceof top.nanhaiblog.slcatcityfacilities.model.ModelVariantTarget target) {
            data.addProperty("kind", "model");
            data.addProperty("model", target.modelIndex());
            data.addProperty("revision", target.modelRevision());
            JsonArray names = new JsonArray(); target.modelNames().forEach(names::add); data.add("models", names);
            JsonArray previews = new JsonArray(); target.modelPreviews().forEach(previews::add); data.add("previews", previews);
            return data;
        }
        if (entity instanceof ControllerEntity c) {
            session.download = c.plan().encode().getBytes(StandardCharsets.UTF_8);
            if (session.charge() + 48 * 1024 > playerBudget() || ConfigSessions.get(player).charge() > serverBudget()) {
                session.download = null; throw new IllegalArgumentException("error.slcatcityfacilities.plan_budget");
            }
            JsonArray presetIds = new JsonArray();
            var catalog = GroupCatalogStorage.get((net.minecraft.server.level.ServerLevel) player.level()).catalog();
            for (int i = 0; i < 4; i++) presetIds.add((catalog.group(catalog.legacyId(i)) == null ? TimingPlan.legacyId(i) : catalog.legacyId(i)).toString());
            data.add("presetIds", presetIds);
            data.addProperty("kind", "controller"); data.addProperty("revision", c.configRevision());
            data.addProperty("running", c.running()); data.addProperty("yellowFlash", c.yellowFlash());
            data.addProperty("bytes", session.download.length); data.addProperty("hash", PlanTransfer.digest(session.download));
        } else if (entity instanceof SignalEntity s) {
            var state = s.getBlockState(); int kind = state.getBlock() instanceof PedestrianBlock ? 1 : state.getBlock() instanceof CountdownBlock ? 2 : 0;
            var catalog = GroupCatalogStorage.get((net.minecraft.server.level.ServerLevel) player.level()).catalog(); UUID id = s.groupId();
            data.addProperty("kind", "signal"); data.addProperty("revision", s.configRevision());
            data.addProperty("deviceKind", kind); data.addProperty("group", catalog.group(id) == null ? "" : id.toString());
            data.add("groupName", CatalogNetworking.groupName(catalog, catalog.group(id)));
            data.addProperty("phase", s.configuredPhase().ordinal()); data.addProperty("flags", s.flags());
            data.addProperty("yellowFlash", s.yellowFlash()); data.addProperty("linked", s.controller() != null);
            data.addProperty("connection", s.controller() == null ? "" : s.controller().toShortString());
            data.addProperty("option", kind == 0 ? state.getValue(SignalBlock.PATTERN).ordinal() : kind == 2 ? state.getValue(CountdownBlock.NUMBER) : 0);
        } else throw new IllegalArgumentException("error.slcatcityfacilities.device_removed");
        return data;
    }
    /** 道路世界点选先验工具并取得会话，其他请求验证既有令牌；统一预算、去重与错误响应，失败不提交半份配置。 */
    public static ConfigResponse apply(ServerPlayer player, ConfigRequest request) {
        ConfigSessions.Session session = null;
        try {
            session = request.action().equals("roadPick") ? RoadNetworking.pickSession(player) : ConfigSessions.get(player).require(player, request.session());
            if (request.action().equals("keepAlive")) return response(session, request.request(), "ok", new JsonObject());
            if (session.results.containsKey(request.request())) return session.results.get(request.request());
            if (session.recent.containsKey(request.request())) return session.recent.get(request.request());
            reserveResult(player, session);
            if (request.action().equals("mutate") && session.mutationRequest != null) throw new IllegalArgumentException("error.slcatcityfacilities.catalog_busy");
            JsonObject data = JsonParser.parseString(request.data()).getAsJsonObject();
            JsonObject result = execute(player, session, request.action(), data);
            ConfigResponse response = response(session, request.request(), request.action().equals("roadPick")
                    ? (session.road.candidates.isEmpty() && !(session.road.tool.equals("editor")&&session.road.path.size()==2) ? "roadDraft" : "open") : "ok", result);
            cache(session, request.request(), response, request.action().equals("parking") && data.has("op") && data.get("op").getAsString().equals("page") ? "page" : request.action()); return response;
        } catch (RuntimeException invalid) {
            JsonObject error = new JsonObject();
            error.addProperty("error", invalid instanceof IllegalArgumentException && invalid.getMessage() != null
                    && invalid.getMessage().matches("error\\.slcatcityfacilities\\.[a-z_]+")
                    ? invalid.getMessage() : "error.slcatcityfacilities.invalid_config");
            ConfigResponse response = new ConfigResponse(request.session(), request.request(), "error", error.toString());
            if (session != null) cache(session, request.request(), response, "error"); return response;
        }
    }
    /** 写操作结果保留到会话结束，读操作只保留最近四项，防止重试重新创建组。 */
    private static void cache(ConfigSessions.Session session, UUID id, ConfigResponse response, String action) {
        if (Set.of("mutate", "commit", "signal", "sign", "begin", "parking", "road", "roadPick").contains(action)) session.results.put(id, response);
        else {
            session.recent.put(id, response);
            while (session.recent.size() > 4) session.recent.remove(session.recent.keySet().iterator().next());
        }
    }
    /** 执行动作前预留响应缓存，不能先修改目录再因预算不足丢失幂等结果。 */
    private static void reserveResult(ServerPlayer player, ConfigSessions.Session session) {
        if (session.charge() + 48 * 1024 > playerBudget() || ConfigSessions.get(player).charge() + 48 * 1024 > serverBudget())
            throw new IllegalArgumentException("error.slcatcityfacilities.editor_budget");
    }
    /** 模型会话仅接受外观、刷新及退出；其余设备继续处理分块与目录动作。 */
    private static JsonObject execute(ServerPlayer player, ConfigSessions.Session s, String action, JsonObject data) {
        if(s.mode.equals("road_sign"))return SignNetworking.execute(player,s,action,data);
        if(s.mode.equals("road"))return RoadNetworking.execute(player,s,action,data);
        if(s.mode.equals("parking")||s.mode.equals("plate"))return ParkingNetworking.execute(player,s,action,data);
        if (player.level().getBlockEntity(s.pos) instanceof top.nanhaiblog.slcatcityfacilities.model.ModelVariantTarget target) {
            if (action.equals("refresh") || action.equals("abort")) return device(player, s);
            if (!action.equals("model")) throw new IllegalArgumentException("error.slcatcityfacilities.invalid_options");
            if (target.modelRevision() != data.get("revision").getAsBigDecimal().longValueExact()) throw new IllegalArgumentException("error.slcatcityfacilities.config_changed");
            int index = data.get("model").getAsBigDecimal().intValueExact();
            if (index < 0 || index >= target.modelNames().size()) throw new IllegalArgumentException("error.slcatcityfacilities.invalid_options");
            target.selectModel(index);
            return device(player, s);
        }
        var storage = GroupCatalogStorage.get((net.minecraft.server.level.ServerLevel) player.level()); var catalog = storage.catalog();
        JsonObject result = new JsonObject();
        switch (action) {
            case "preset" -> {
                JsonArray ids = new JsonArray();
                for (int i = 0; i < 4; i++) ids.add((catalog.group(catalog.legacyId(i)) == null ? TimingPlan.legacyId(i) : catalog.legacyId(i)).toString());
                result.add("ids", ids);
            }
            case "resolve" -> {
                UUID id = UUID.fromString(data.get("id").getAsString()); var group = catalog.group(id);
                result.add("name", CatalogNetworking.groupName(catalog, group));
            }
            case "page" -> { return CatalogNetworking.page(catalog, data); }
            case "mutate" -> { return CatalogNetworking.mutate(player, s, catalog, data); }
            case "refresh" -> { s.upload = null; return device(player, s); }
            case "download" -> {
                int offset = data.get("offset").getAsInt();
                if (s.download == null || offset < 0 || offset > s.download.length) throw new IllegalArgumentException("error.slcatcityfacilities.invalid_offset");
                int end = Math.min(offset + PlanTransfer.CHUNK_BYTES, s.download.length);
                result.addProperty("chunk", Base64.getEncoder().encodeToString(Arrays.copyOfRange(s.download, offset, end)));
                result.addProperty("next", end); result.addProperty("done", end == s.download.length);
                if (end == s.download.length) s.download = null;
            }
            case "begin" -> { requireCabinet(player, s, data); s.download = null; s.upload = new PlanTransfer(); }
            case "chunk" -> {
                if (s.upload == null) throw new IllegalArgumentException("error.slcatcityfacilities.restart_save");
                long remaining = Math.min(playerBudget() - s.charge() - 48 * 1024, serverBudget() - ConfigSessions.get(player).charge() - 48 * 1024);
                s.upload.append(data.get("sequence").getAsInt(), Base64.getDecoder().decode(data.get("chunk").getAsString()), remaining);
            }
            case "commit" -> {
                ControllerEntity cabinet = requireCabinet(player, s, data);
                if (s.upload == null) throw new IllegalArgumentException("error.slcatcityfacilities.restart_save");
                String text = s.upload.finish(data.get("bytes").getAsInt(), data.get("hash").getAsString());
                TimingPlan plan = TimingPlan.decode(text);
                GroupCatalog prepared = catalog;
                if (data.has("preset") && data.get("preset").getAsBoolean()) {
                    prepared = new GroupCatalog(catalog.snapshot());
                    Map<UUID, UUID> replacements = new HashMap<>();
                    Set<String> occupied = new HashSet<>();
                    prepared.snapshot().groups().stream().filter(g -> g.categoryId().equals(GroupCatalog.UNCATEGORIZED)).forEach(g -> occupied.add(g.name()));
                    for (UUID id : plan.groups()) {
                        int index = TimingPlan.legacyIndex(id);
                        if (index >= 0 && index < 4) replacements.put(id, prepared.addGroup(GroupCatalog.availableName(Character.toString('A' + index), occupied), GroupCatalog.UNCATEGORIZED).id());
                    }
                    plan = plan.mapGroups(id -> replacements.getOrDefault(id, id));
                }
                GroupCatalog target = prepared;
                if (plan.groups().stream().anyMatch(id -> target.group(id) == null)) throw new IllegalArgumentException("error.slcatcityfacilities.group_deleted");
                if (prepared != catalog) storage.replace(prepared);
                try { cabinet.configure(plan, data.get("running").getAsBoolean(), data.get("yellowFlash").getAsBoolean()); }
                catch (RuntimeException invalid) { if (prepared != catalog) storage.replace(catalog); throw invalid; }
                s.upload = null; result.addProperty("saved", true);
            }
            case "signal" -> { saveSignal(player, s, data, catalog); result.addProperty("saved", true); }
            case "abort" -> { s.upload = null; s.download = null; }
            default -> throw new IllegalArgumentException("error.slcatcityfacilities.unknown_config");
        }
        return result;
    }
    /** 同柜编辑冲突与目标类型必须在开始和最终提交时重新校验。 */
    private static ControllerEntity requireCabinet(ServerPlayer player, ConfigSessions.Session s, JsonObject data) {
        if (!(player.level().getBlockEntity(s.pos) instanceof ControllerEntity c) || c.configRevision() != data.get("revision").getAsLong())
            throw new IllegalArgumentException("error.slcatcityfacilities.config_changed");
        return c;
    }
    /** 先验证完整单灯草稿和组身份，再复用设备显示配置，不信任客户端类型。 */
    private static void saveSignal(ServerPlayer player, ConfigSessions.Session s, JsonObject data, GroupCatalog catalog) {
        if (!(player.level().getBlockEntity(s.pos) instanceof SignalEntity lamp) || lamp.configRevision() != data.get("revision").getAsLong())
            throw new IllegalArgumentException("error.slcatcityfacilities.config_changed");
        UUID id = data.get("group").getAsString().isEmpty() ? null : UUID.fromString(data.get("group").getAsString());
        if (id != null && catalog.group(id) == null) throw new IllegalArgumentException("error.slcatcityfacilities.group_deleted");
        int kind = lamp.getBlockState().getBlock() instanceof PedestrianBlock ? 1 : lamp.getBlockState().getBlock() instanceof CountdownBlock ? 2 : 0;
        int option = data.get("option").getAsInt(), phase = data.get("phase").getAsInt(), flags = data.get("flags").getAsInt();
        boolean flash = data.get("yellowFlash").getAsBoolean();
        var legacy = new SignalSettingsPayload(s.pos, option, phase, kind, 0, flags, false, flash);
        if (!legacy.hasValidOptions()) throw new IllegalArgumentException("error.slcatcityfacilities.invalid_options");
        boolean wasFlashing = lamp.yellowFlash(); lamp.configure(id, flags, flash, SignalPhase.values()[phase]);
        var state = lamp.getBlockState(); var updated = state;
        if (lamp.controller() == null && !wasFlashing && !flash)
            updated = updated.setValue(kind == 1 ? PedestrianBlock.PHASE : SignalBlock.PHASE, SignalPhase.values()[phase]);
        if (kind == 0) updated = updated.setValue(SignalBlock.PATTERN, SignalPattern.values()[option]);
        if (kind == 2 && lamp.controller() == null) updated = updated.setValue(CountdownBlock.NUMBER, option);
        if (updated != state) player.level().setBlock(s.pos, updated, 3);
        lamp.tickSignal();
    }
    /** 服务器启动参数可调整资源预算，不把它变为固定阶段数量限制。 */
    private static long playerBudget() { return Math.max(1024, Long.getLong("slcatcityfacilities.editorPlayerBytes", 32L * 1024 * 1024)); }
    /** 服务器合计预算覆盖所有当前玩家，默认一百二十八兆字节。 */
    private static long serverBudget() { return Math.max(1024, Long.getLong("slcatcityfacilities.editorServerBytes", 128L * 1024 * 1024)); }
    /** 创建与请求身份对应的小结果信封。 */
    private static ConfigResponse response(ConfigSessions.Session s, UUID request, String action, JsonObject data) {
        return new ConfigResponse(s.token, request, action, data.toString());
    }
}
