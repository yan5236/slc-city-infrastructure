package top.nanhaiblog.slcatcityfacilities;

import java.util.function.Consumer;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.block.SignalBlock;
import top.nanhaiblog.slcatcityfacilities.block.PedestrianBlock;
import top.nanhaiblog.slcatcityfacilities.block.CountdownBlock;
import top.nanhaiblog.slcatcityfacilities.block.SignalMount;
import top.nanhaiblog.slcatcityfacilities.block.SignalPattern;
import top.nanhaiblog.slcatcityfacilities.block.SignalPhase;
import top.nanhaiblog.slcatcityfacilities.network.SignalNetworking;
import top.nanhaiblog.slcatcityfacilities.network.SignalSettingsPayload;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks;

/** 在真实游戏测试服务器中验证状态序列化及服务端保存边界。 */
@EventBusSubscriber(modid = SLCatCityFacilities.MODID)
public final class SignalGameTests {
    private static final Identifier TEST_ID = Identifier.fromNamespaceAndPath(SLCatCityFacilities.MODID, "settings");
    private static final ResourceKey<Consumer<GameTestHelper>> FUNCTION = ResourceKey.create(Registries.TEST_FUNCTION, TEST_ID);

    /** 事件订阅类无需实例。 */
    private SignalGameTests() {}

    /** 在原生测试函数注册表中注册唯一的集成测试入口。 */
    @SubscribeEvent
    public static void registerFunction(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, registry -> registry.register(TEST_ID, SignalGameTests::verify));
    }

    /** 使用原版空结构运行测试，避免额外测试世界或结构文件。 */
    @SubscribeEvent
    public static void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(TEST_ID);
        event.registerTest(TEST_ID, new FunctionGameTestInstance(FUNCTION,
                new TestData<>(environment, Identifier.withDefaultNamespace("empty"), 100, 0, true)));
    }

    /** 遍历横竖灯全部组合，验证注册状态、存档编码和真实服务端配置更新。 */
    private static void verify(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        BlockPos pos = helper.absolutePos(relative);
        ServerPlayer player = GameTestPlayers.create(helper);
        try {
            player.setGameMode(GameType.CREATIVE);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, top.nanhaiblog.slcatcityfacilities.registry.TrafficItems.CONFIGURATION_WRENCH.get().getDefaultInstance());
            player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 2);
            for (var block : new SignalBlock[]{TrafficBlocks.VERTICAL.get(), TrafficBlocks.HORIZONTAL.get()}) {
                helper.assertValueEqual(80 * SignalMount.values().length, block.getStateDefinition().getPossibleStates().size(), "状态数");
                for (Direction facing : Direction.Plane.HORIZONTAL) {
                    for (SignalPattern pattern : SignalPattern.values()) {
                        for (SignalPhase phase : SignalPhase.values()) {
                            BlockState original = block.defaultBlockState().setValue(FacilityBlock.FACING, facing)
                                    .setValue(SignalBlock.MOUNT, SignalMount.POST);
                            helper.setBlock(relative, original);
                            SignalSettingsPayload payload = new SignalSettingsPayload(pos, pattern.ordinal(), phase.ordinal());
                            checkCodec(helper, payload);
                            helper.assertTrue(SignalNetworking.apply(player, payload), "合法配置必须保存成功");
                            BlockState expected = original.setValue(SignalBlock.PATTERN, pattern).setValue(SignalBlock.PHASE, phase);
                            helper.assertBlockState(relative, expected);
                            var encoded = BlockState.CODEC.encodeStart(JsonOps.INSTANCE, expected).getOrThrow();
                            helper.assertValueEqual(expected, BlockState.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow(), "存档状态");
                            helper.assertTrue(!expected.getShape(helper.getLevel(), pos).isEmpty(), "碰撞轮廓不能为空");
                        }
                    }
                }
            }
            checkRejectedChanges(helper, player, relative, pos);
            checkNewDevices(helper, player, relative, pos);
            helper.succeed();
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
    }

    /** 验证两种新设备的全部灯色和数字，检查跨设备请求及边界值不会写入。 */
    private static void checkNewDevices(GameTestHelper helper, ServerPlayer player, BlockPos relative, BlockPos pos) {
        for (int kind : new int[]{1, 2}) {
            var block = kind == 1 ? TrafficBlocks.PEDESTRIAN.get() : TrafficBlocks.COUNTDOWN.get();
            for (SignalPhase phase : SignalPhase.values()) {
                if (kind == 1 && phase == SignalPhase.YELLOW) continue;
                for (int number = 0; number < (kind == 1 ? 1 : 100); number++) {
                    BlockState original = block.defaultBlockState().setValue(FacilityBlock.FACING, Direction.EAST)
                            .setValue(SignalBlock.MOUNT, SignalMount.SLIM_POST);
                    helper.setBlock(relative, original);
                    SignalSettingsPayload payload = new SignalSettingsPayload(pos, number, phase.ordinal(), kind);
                    checkCodec(helper, payload);
                    helper.assertTrue(SignalNetworking.apply(player, payload), "新设备合法设置必须保存");
                    BlockState expected = original.setValue(kind == 1 ? PedestrianBlock.PHASE : CountdownBlock.PHASE, phase);
                    if (kind == 2) expected = expected.setValue(CountdownBlock.NUMBER, number);
                    helper.assertBlockState(relative, expected);
                    var encoded = BlockState.CODEC.encodeStart(JsonOps.INSTANCE, expected).getOrThrow();
                    helper.assertValueEqual(expected, BlockState.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow(), "新设备存档");
                }
            }
            BlockState expected = helper.getBlockState(relative);
            for (SignalSettingsPayload invalid : new SignalSettingsPayload[]{
                    new SignalSettingsPayload(pos, -1, 0, kind), new SignalSettingsPayload(pos, 100, 0, kind),
                    new SignalSettingsPayload(pos, 0, 0, 0), new SignalSettingsPayload(pos, 0, 0, 3),
                    new SignalSettingsPayload(pos, 0, 4, kind)}) {
                helper.assertTrue(!SignalNetworking.apply(player, invalid), "非法新设备设置必须拒绝");
                helper.assertBlockState(relative, expected);
            }
            if (kind == 1) {
                helper.assertTrue(!SignalNetworking.apply(player, new SignalSettingsPayload(pos, 0, 2, 1)), "人行灯禁止黄灯");
                helper.assertBlockState(relative, expected);
            }
        }
    }

    /** 验证真实消息编解码保持坐标和两个选项不变，并释放网络缓冲区。 */
    private static void checkCodec(GameTestHelper helper, SignalSettingsPayload payload) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            SignalSettingsPayload.STREAM_CODEC.encode(buffer, payload);
            helper.assertValueEqual(payload, SignalSettingsPayload.STREAM_CODEC.decode(buffer), "消息往返");
        } finally {
            buffer.release();
        }
    }

    /** 验证非法编号、超距离、无建造权限及目标替换均不会修改方块。 */
    private static void checkRejectedChanges(GameTestHelper helper, ServerPlayer player, BlockPos relative, BlockPos pos) {
        BlockState expected = helper.getBlockState(relative);
        for (int[] options : new int[][]{{-1, 0}, {5, 0}, {0, -1}, {0, 4}, {Integer.MAX_VALUE, 0}}) {
            helper.assertTrue(!SignalNetworking.apply(player, new SignalSettingsPayload(pos, options[0], options[1])), "非法选项必须拒绝");
            helper.assertBlockState(relative, expected);
        }
        SignalSettingsPayload valid = new SignalSettingsPayload(pos, 0, 0);
        player.setPos(pos.getX() + 100, pos.getY(), pos.getZ());
        helper.assertTrue(!SignalNetworking.apply(player, valid), "远程修改必须拒绝");
        helper.assertBlockState(relative, expected);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 2);
        player.setGameMode(GameType.ADVENTURE);
        helper.assertTrue(!SignalNetworking.apply(player, valid), "冒险模式修改必须拒绝");
        helper.assertBlockState(relative, expected);
        player.setGameMode(GameType.CREATIVE);
        helper.setBlock(relative, Blocks.STONE);
        helper.assertTrue(!SignalNetworking.apply(player, valid), "非信号灯目标必须拒绝");
        helper.assertBlockPresent(Blocks.STONE, relative);
    }
}
