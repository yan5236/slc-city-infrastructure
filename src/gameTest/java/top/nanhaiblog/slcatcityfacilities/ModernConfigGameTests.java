package top.nanhaiblog.slcatcityfacilities;

import java.util.*;
import java.util.function.Consumer;
import java.nio.charset.StandardCharsets;
import com.google.gson.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import top.nanhaiblog.slcatcityfacilities.block.*;
import top.nanhaiblog.slcatcityfacilities.control.*;
import top.nanhaiblog.slcatcityfacilities.group.*;
import top.nanhaiblog.slcatcityfacilities.network.*;
import top.nanhaiblog.slcatcityfacilities.registry.*;

/** 真实服务端覆盖目录持久化、长方案协议和多人陈旧保存，不复制模拟业务实现。 */
@EventBusSubscriber(modid = SLCatCityFacilities.MODID)
public final class ModernConfigGameTests {
    private static final Identifier ID = Identifier.fromNamespaceAndPath(SLCatCityFacilities.MODID, "modern_config");
    private static final ResourceKey<Consumer<GameTestHelper>> FUNCTION = ResourceKey.create(Registries.TEST_FUNCTION, ID);
    private static final Gson JSON = new Gson();
    /** 静态测试注册不创建实例。 */
    private ModernConfigGameTests() {}
    /** 注册测试函数。 */
    @SubscribeEvent public static void registerFunction(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, r -> r.register(ID, ModernConfigGameTests::verify));
    }
    /** 在测试世界执行单个跨层场景。 */
    @SubscribeEvent public static void registerTests(RegisterGameTestsEvent event) {
        event.registerTest(ID, new FunctionGameTestInstance(FUNCTION, new TestData<>(event.registerEnvironment(ID), Identifier.withDefaultNamespace("empty"), 100, 0, true)));
    }
    /** 创建柜体后走真实配置入口，验证会话续期、失败不写入和原生存档恢复。 */
    private static void verify(GameTestHelper h) {
        var level = h.getLevel(); var storage = GroupCatalogStorage.get(level); var catalog = storage.catalog();
        h.assertTrue(storage == GroupCatalogStorage.get(level.getServer().getLevel(Level.NETHER)), "跨维度共享同一目录");
        var category = catalog.addCategory("协议测试" + UUID.randomUUID());
        var group = catalog.addGroup("测试灯组", category.id());
        var encoded = GroupCatalogStorage.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, storage).getOrThrow();
        var restored = GroupCatalogStorage.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, encoded).getOrThrow();
        h.assertTrue(restored.catalog().group(group.id()).equals(group), "真实目录编码往返");
        BlockPos pos = h.absolutePos(new BlockPos(1, 2, 1));
        level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(pos, TrafficBlocks.TRAFFIC_CONTROLLER.get().defaultBlockState(), 3);
        level.setBlock(pos.above(), TrafficBlocks.TRAFFIC_CONTROLLER.get().defaultBlockState().setValue(ControllerBlock.HALF, DoubleBlockHalf.UPPER), 3);
        ControllerEntity cabinet = (ControllerEntity) level.getBlockEntity(pos);
        ServerPlayer player = GameTestPlayers.create(h); player.setGameMode(GameType.CREATIVE);
        player.setItemInHand(InteractionHand.MAIN_HAND, TrafficItems.CONFIGURATION_WRENCH.get().getDefaultInstance());
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 1.5);
        var session = ConfigSessions.get(player).open(player, pos, cabinet.identity());
        for (int i = 0; i < 8; i++) {
            session.touched = ConfigSessions.now(player) - 1000;
            ok(h, player, session, "keepAlive", data());
            h.assertTrue(session.touched == ConfigSessions.now(player) && session.charge() == 0,
                    "续期刷新活动时间且不累积响应缓存");
        }
        // 通过真实配置响应检查名称结构，服务端不得拼接客户端语言。
        var resolved = ok(h, player, session, "resolve", data("id", group.id())).getAsJsonObject("name");
        h.assertTrue(resolved.get("name").getAsString().equals(group.name())
                && resolved.get("categoryId").getAsString().equals(category.id().toString())
                && resolved.get("categoryName").getAsString().equals(category.name()), "组名传原始名称和分类身份");
        var page = ok(h, player, session, "page", data("revision", -1, "offset", 0, "search", "", "category", category.id(), "categories", false));
        h.assertTrue(page.getAsJsonArray("rows").get(0).getAsJsonObject().getAsJsonObject("displayName").equals(resolved), "分页和解析使用同一组名结构");
        var rejected = request(player, session, "download", data("offset", -1));
        h.assertTrue(rejected.action().equals("error") && JsonParser.parseString(rejected.data()).getAsJsonObject()
                .get("error").getAsString().equals("error.slcatcityfacilities.invalid_offset"), "错误响应只传语言键");
        var stages = new ArrayList<TimingPlan.Stage>();
        for (int i = 0; i < 180; i++) stages.add(new TimingPlan.Stage(UUID.randomUUID(), i % 2 + 1, i % 2 == 0 ? Set.of(group.id()) : Set.of()));
        var plan = new TimingPlan(stages, 1, 1); byte[] bytes = plan.encode().getBytes(StandardCharsets.UTF_8);
        h.assertTrue(bytes.length > PlanTransfer.CHUNK_BYTES, "真实方案超过单块大小");
        long version = cabinet.configRevision();
        ok(h, player, session, "begin", data("revision", version));
        String old = cabinet.plan().encode();
        ok(h, player, session, "chunk", data("sequence", 0, "chunk", Base64.getEncoder().encodeToString(Arrays.copyOfRange(bytes, 0, PlanTransfer.CHUNK_BYTES))));
        var partial = request(player, session, "commit", data("revision", version, "bytes", bytes.length, "hash", PlanTransfer.digest(bytes), "running", true, "yellowFlash", false));
        h.assertTrue(partial.action().equals("error") && cabinet.plan().encode().equals(old), "缺块保存不部分写入");
        for (int offset = PlanTransfer.CHUNK_BYTES; offset < bytes.length; offset += PlanTransfer.CHUNK_BYTES)
            ok(h, player, session, "chunk", data("sequence", offset / PlanTransfer.CHUNK_BYTES, "chunk", Base64.getEncoder().encodeToString(Arrays.copyOfRange(bytes, offset, Math.min(bytes.length, offset + PlanTransfer.CHUNK_BYTES)))));
        ok(h, player, session, "commit", data("revision", version, "bytes", bytes.length, "hash", PlanTransfer.digest(bytes), "running", true, "yellowFlash", false));
        h.assertTrue(cabinet.plan().stages().size() == 180, "一百八十阶段完整保存");
        h.assertTrue(cabinet.getUpdateTag(level.registryAccess()).size() < 8, "区块同步不含完整阶段表");
        var saved = cabinet.saveWithFullMetadata(level.registryAccess());
        var loaded = (ControllerEntity) BlockEntity.loadStatic(pos, cabinet.getBlockState(), saved, level.registryAccess());
        h.assertTrue(loaded != null && loaded.plan().stages().size() == 180, "结构化长方案存档恢复");
        var legacyTag = saved.copy(); legacyTag.remove("controlSchema"); legacyTag.remove("activePlan"); legacyTag.remove("pendingPlan");
        legacyTag.putString("plan", "1:10;2:10"); legacyTag.putInt("yellow", 1); legacyTag.putInt("clearance", 1);
        legacyTag.putLong("epoch", level.getGameTime() - 17); legacyTag.putBoolean("running", true);
        var legacyCabinet = (ControllerEntity) BlockEntity.loadStatic(pos, cabinet.getBlockState(), legacyTag, level.registryAccess());
        legacyCabinet.setLevel(level);
        h.assertTrue(legacyCabinet.sample(catalog.legacyId(0), false).remainingTicks() == 183, "旧柜迁移保持精确相位");
        h.assertTrue(legacyCabinet.identity().equals(cabinet.identity()), "迁移不改变柜体身份");
        var legacySignal = new SignalEntity(pos, TrafficBlocks.VERTICAL.get().defaultBlockState());
        var legacySignalTag = legacySignal.saveWithFullMetadata(level.registryAccess()); legacySignalTag.remove("controlSchema"); legacySignalTag.putInt("group", 0);
        var migratedSignal = (SignalEntity) BlockEntity.loadStatic(pos, legacySignal.getBlockState(), legacySignalTag, level.registryAccess());
        migratedSignal.setLevel(level); h.assertTrue(migratedSignal.groupId().equals(catalog.legacyId(0)), "旧灯使用存档唯一映射");
        h.assertTrue(request(player, session, "begin", data("revision", version)).action().equals("error"), "拒绝陈旧柜体草稿");
        UUID requestId = UUID.randomUUID(); var create = new ConfigRequest(session.token, requestId, "mutate", data("operation", "addGroup", "name", "重复请求", "category", category.id()).toString());
        var first = ConfigNetworking.apply(player, create);
        for (int i = 0; i < 65; i++) ok(h, player, session, "page", data("revision", -1, "offset", 0, "search", "", "category", category.id(), "categories", false));
        var second = ConfigNetworking.apply(player, create);
        h.assertTrue(first.equals(second) && first.action().equals("ok"), "重复创建返回同一结果");
        var current = catalog.group(group.id());
        var prepare = ok(h, player, session, "mutate", data("operation", "prepareDelete", "id", group.id(), "revision", current.revision()));
        h.assertTrue(prepare.get("message").getAsString().startsWith("error.slcatcityfacilities.delete_"), "删除确认由客户端翻译");
        h.assertTrue(prepare.has("confirmation") && catalog.group(group.id()) != null, "引用组先确认而非直接删除");
        ok(h, player, session, "mutate", data("operation", "confirmDelete", "id", group.id(), "revision", current.revision(), "confirmation", prepare.get("confirmation").getAsString()));
        h.assertTrue(cabinet.sample(group.id(), false).phase() == SignalPhase.RED && cabinet.sample(group.id(), false).seconds() == 0, "删除立即红灯并清零数字");
        loaded.setLevel(level); h.assertTrue(loaded.sample(group.id(), false).phase() == SignalPhase.RED, "未加载柜体恢复不复活删除组");
        var missingPreset = new GroupCatalog(catalog.snapshot()); UUID oldPresetId = missingPreset.legacyId(0);
        missingPreset.deleteGroup(oldPresetId, missingPreset.group(oldPresetId).revision(), true, ConfigSessions.now(player));
        storage.replace(missingPreset);
        try {
            int countBefore = missingPreset.snapshot().groups().size();
            var presetRead = ok(h, player, session, "preset", data());
            h.assertTrue(missingPreset.snapshot().groups().size() == countBefore, "读取或取消预设不创建目录组");
            var presetPlan = TimingPlan.parse(TimingPlan.PRESET, 3, 2).mapGroups(id -> UUID.fromString(presetRead.getAsJsonArray("ids").get(TimingPlan.legacyIndex(id)).getAsString()));
            byte[] presetBytes = presetPlan.encode().getBytes(StandardCharsets.UTF_8); long presetVersion = cabinet.configRevision();
            ok(h, player, session, "begin", data("revision", presetVersion));
            ok(h, player, session, "chunk", data("sequence", 0, "chunk", Base64.getEncoder().encodeToString(presetBytes)));
            ok(h, player, session, "commit", data("revision", presetVersion, "bytes", presetBytes.length,
                    "hash", PlanTransfer.digest(presetBytes), "running", false, "yellowFlash", false, "preset", true));
            h.assertTrue(storage.catalog().snapshot().groups().size() == countBefore + 1 && storage.catalog().group(oldPresetId) == null,
                    "保存预设只创建缺失新身份，不复活旧映射");
        } finally { storage.replace(catalog); }
        session.touched = ConfigSessions.now(player) - 1201;
        h.assertTrue(request(player, session, "keepAlive", data()).data().contains("error.slcatcityfacilities.session_expired"),
                "停止续期后仍回收会话，心跳不能复活过期令牌");
        session = ConfigSessions.get(player).open(player, pos, cabinet.identity());
        player.setItemInHand(InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
        h.assertTrue(request(player, session, "keepAlive", data()).action().equals("error"), "续期不能绕过工具权限检查");
        h.assertTrue(request(player, session, "page", data("revision", -1, "offset", 0, "search", "", "category", "", "categories", false)).action().equals("error"), "每次请求复核扳手权限");
        var independent = catalog.addGroup("独立路口", category.id());
        cabinet.configure(new TimingPlan(List.of(new TimingPlan.Stage(UUID.randomUUID(), 20, Set.of(independent.id()))), 1, 1), true, false);
        BlockPos otherPos = h.absolutePos(new BlockPos(3, 2, 1));
        level.setBlock(otherPos.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(otherPos, TrafficBlocks.TRAFFIC_CONTROLLER.get().defaultBlockState(), 3);
        level.setBlock(otherPos.above(), TrafficBlocks.TRAFFIC_CONTROLLER.get().defaultBlockState().setValue(ControllerBlock.HALF, DoubleBlockHalf.UPPER), 3);
        var other = (ControllerEntity) level.getBlockEntity(otherPos);
        other.configure(new TimingPlan(List.of(new TimingPlan.Stage(UUID.randomUUID(), 20, Set.of())), 1, 1), true, false);
        SignalEntity[] lights = new SignalEntity[2];
        for (int i = 0; i < 2; i++) {
            BlockPos lampPos = h.absolutePos(new BlockPos(1 + i * 2, 2, 3)); level.setBlock(lampPos, TrafficBlocks.VERTICAL.get().defaultBlockState(), 3);
            lights[i] = (SignalEntity) level.getBlockEntity(lampPos); lights[i].configure(independent.id(), 0, false, SignalPhase.RED); lights[i].link(i == 0 ? cabinet : other);
        }
        h.runAfterDelay(45, () -> {
            lights[0].tickSignal(); lights[1].tickSignal();
            h.assertTrue(lights[0].active() == SignalPhase.GREEN && lights[1].active() == SignalPhase.RED, "同组两柜实际运行不串灯");
            h.succeed();
        });
    }
    /** 小请求数据用序列化构造，不引入客户端测试依赖。 */
    private static JsonObject data(Object... values) {
        JsonObject result = new JsonObject(); for (int i = 0; i < values.length; i += 2) result.add((String) values[i], JSON.toJsonTree(values[i + 1])); return result;
    }
    /** 经真实服务端入口发送单个请求。 */
    private static ConfigResponse request(ServerPlayer player, ConfigSessions.Session session, String action, JsonObject data) {
        return ConfigNetworking.apply(player, new ConfigRequest(session.token, UUID.randomUUID(), action, data.toString()));
    }
    /** 成功断言包含服务器错误信息，防止宽泛的非空断言。 */
    private static JsonObject ok(GameTestHelper h, ServerPlayer player, ConfigSessions.Session s, String action, JsonObject data) {
        var response = request(player, s, action, data); h.assertTrue(response.action().equals("ok"), "请求成功 " + action + " " + response.data());
        return JsonParser.parseString(response.data()).getAsJsonObject();
    }
}
