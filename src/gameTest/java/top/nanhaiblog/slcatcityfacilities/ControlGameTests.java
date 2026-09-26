package top.nanhaiblog.slcatcityfacilities;

import java.util.function.Consumer;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import top.nanhaiblog.slcatcityfacilities.block.ControllerBlock;
import top.nanhaiblog.slcatcityfacilities.block.SignalBlock;
import top.nanhaiblog.slcatcityfacilities.block.SignalPhase;
import top.nanhaiblog.slcatcityfacilities.control.ControllerEntity;
import top.nanhaiblog.slcatcityfacilities.control.SignalEntity;
import top.nanhaiblog.slcatcityfacilities.control.TimingPlan;
import top.nanhaiblog.slcatcityfacilities.network.ControllerNetworking;
import top.nanhaiblog.slcatcityfacilities.network.ControllerSettingsPayload;
import top.nanhaiblog.slcatcityfacilities.network.SignalNetworking;
import top.nanhaiblog.slcatcityfacilities.network.SignalSettingsPayload;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficItems;

/** 真实服务器覆盖配时边界、物品双端交互、持久化与最后九秒闪烁。 */
@EventBusSubscriber(modid = SLCatCityFacilities.MODID)
public final class ControlGameTests {
    private static final Identifier ID = Identifier.fromNamespaceAndPath(SLCatCityFacilities.MODID, "automatic_control");
    private static final ResourceKey<Consumer<GameTestHelper>> FUNCTION = ResourceKey.create(Registries.TEST_FUNCTION, ID);
    /** 静态订阅入口不创建实例。 */
    private ControlGameTests() {}
    /** 注册有界集成测试函数。 */
    @SubscribeEvent
    public static void registerFunction(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, registry -> registry.register(ID, ControlGameTests::verify));
    }
    /** 在独立测试世界中运行一个完整首阶段，不接触玩家存档。 */
    @SubscribeEvent
    public static void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(ID);
        event.registerTest(ID, new FunctionGameTestInstance(FUNCTION,
                new TestData<>(environment, Identifier.withDefaultNamespace("empty"), 400, 0, true)));
    }
    /** 验证两个连续阶段保留共同组，倒计时跨阶段累计且循环边界没有零秒。 */
    private static void timing(GameTestHelper helper) {
        var plan = TimingPlan.parse("3:25;1:10;4:15", 3, 2);
        helper.assertValueEqual(65 * 20L, plan.cycleTicks(), "周期包含三次过渡");
        helper.assertValueEqual(40, plan.sample(0, 0, false).seconds(), "共同组跨黄灯和清空持续放行");
        helper.assertValueEqual(SignalPhase.GREEN, plan.sample(25 * 20, 0, false).phase(), "共同组不闪断");
        helper.assertValueEqual(SignalPhase.YELLOW, plan.sample(25 * 20, 1, false).phase(), "退出组进入黄灯");
        helper.assertValueEqual(SignalPhase.RED, plan.sample(25 * 20, 1, true).phase(), "人行灯直接红灯");
        helper.assertValueEqual(1, plan.sample(40 * 20 - 1, 0, false).seconds(), "转灯前最后一刻显示一秒");
        helper.assertValueEqual(SignalPhase.YELLOW, plan.sample(40 * 20, 0, false).phase(), "到点转黄");
        helper.assertValueEqual(0, plan.sample(0, 7, false).seconds(), "从不放行组不虚报倒计时");
        helper.assertValueEqual(plan.sample(0, 0, false), plan.sample(plan.cycleTicks(), 0, false), "周期回绕");
        helper.assertValueEqual(0, TimingPlan.parse("1:20", 3, 2).sample(0, 0, false).seconds(), "常绿组不伪造剩余秒数");
        for (String invalid : new String[]{"", "0:10", "256:10", "1:0", "1:601", "1:2;", "1:-1", "a:5"}) {
            boolean rejected = false;
            try { TimingPlan.parse(invalid, 3, 2); } catch (IllegalArgumentException expected) { rejected = true; }
            helper.assertTrue(rejected, "非法阶段应拒绝：" + invalid);
        }
    }
    /** 走真实物品右键方法，玩家视点移动到待点击端点附近。 */
    private static void click(ServerPlayer player, BlockPos pos) {
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 1.5);
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
        player.getMainHandItem().getItem().useOn(context);
    }
    /** 比较原生实体存档往返，不以测试专用模型替代游戏序列化。 */
    private static void persistence(GameTestHelper helper, SignalEntity signal, ControllerEntity cabinet) {
        var registries = helper.getLevel().registryAccess();
        var loadedSignal = (SignalEntity) BlockEntity.loadStatic(signal.getBlockPos(), signal.getBlockState(), signal.saveWithFullMetadata(registries), registries);
        var loadedCabinet = (ControllerEntity) BlockEntity.loadStatic(cabinet.getBlockPos(), cabinet.getBlockState(), cabinet.saveWithFullMetadata(registries), registries);
        helper.assertTrue(loadedSignal != null && loadedCabinet != null, "实体必须能够恢复");
        helper.assertTrue(loadedSignal.linkedTo(loadedCabinet), "连接身份往返");
        helper.assertValueEqual(signal.flags(), loadedSignal.flags(), "显示选项及三秒闪烁模式往返");
        helper.assertValueEqual(cabinet.plan().encode(), loadedCabinet.plan().encode(), "阶段表往返");
        helper.assertValueEqual(cabinet.running(), loadedCabinet.running(), "运行状态往返");
    }
    /** 覆盖连接与解除双顺序、柜门归一、非法保存及一个真实运行阶段。 */
    private static void verify(GameTestHelper helper) {
        timing(helper);
        var level = helper.getLevel();
        BlockPos signalPos = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos cabinetPos = helper.absolutePos(new BlockPos(3, 2, 1));
        level.setBlock(cabinetPos.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(cabinetPos, TrafficBlocks.TRAFFIC_CONTROLLER.get().defaultBlockState(), 3);
        level.setBlock(cabinetPos.above(), TrafficBlocks.TRAFFIC_CONTROLLER.get().defaultBlockState().setValue(ControllerBlock.HALF, DoubleBlockHalf.UPPER), 3);
        level.setBlock(signalPos, TrafficBlocks.VERTICAL.get().defaultBlockState(), 3);
        var signal = (SignalEntity) level.getBlockEntity(signalPos);
        var cabinet = (ControllerEntity) level.getBlockEntity(cabinetPos);
        ServerPlayer player = GameTestPlayers.create(helper);
        player.setGameMode(GameType.CREATIVE);
        player.setItemInHand(InteractionHand.MAIN_HAND, TrafficItems.SIGNAL_LINKER.get().getDefaultInstance());
        click(player, signalPos); click(player, cabinetPos.above());
        helper.assertTrue(signal.linkedTo(cabinet), "灯到上半柜门连接");
        click(player, cabinetPos); click(player, signalPos);
        helper.assertTrue(signal.controller() == null, "柜到灯解除");
        click(player, cabinetPos); click(player, signalPos);
        helper.assertTrue(signal.linkedTo(cabinet), "柜到灯连接");
        click(player, signalPos); click(player, cabinetPos);
        helper.assertTrue(signal.controller() == null, "灯到柜解除");
        click(player, signalPos);
        level.setBlock(signalPos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(signalPos, TrafficBlocks.VERTICAL.get().defaultBlockState(), 3);
        click(player, cabinetPos);
        var replacement = (SignalEntity) level.getBlockEntity(signalPos);
        helper.assertTrue(replacement.controller() == null, "旧选点不能连接同位置的新灯");
        click(player, signalPos); click(player, cabinetPos);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        var settings = new ControllerSettingsPayload(cabinetPos, "1:12;2:12", 3, 2, true);
        helper.assertTrue(!ControllerNetworking.apply(player, settings), "空手不能伪造柜体配置");
        player.setItemInHand(InteractionHand.MAIN_HAND, TrafficItems.CONFIGURATION_WRENCH.get().getDefaultInstance());
        helper.assertTrue(ControllerNetworking.apply(player, settings), "合法配时保存");
        String original = cabinet.plan().encode();
        helper.assertTrue(!ControllerNetworking.apply(player, new ControllerSettingsPayload(cabinetPos, "0:12", 3, 2, false)), "非法掩码拒绝");
        helper.assertValueEqual(original, cabinet.plan().encode(), "非法请求不部分写入");
        player.setPos(signalPos.getX() + 0.5, signalPos.getY(), signalPos.getZ() + 1.5);
        helper.assertTrue(SignalNetworking.apply(player, new SignalSettingsPayload(signalPos, 0, 3, 0, 0, 15, true)), "仅绿灯闪烁选项保存");
        helper.assertTrue(!SignalNetworking.apply(player, new SignalSettingsPayload(signalPos, 0, 3, 0, 8, 7, true)), "越界灯组拒绝");
        helper.assertTrue(!SignalNetworking.apply(player, new SignalSettingsPayload(signalPos, 0, 3, 0, 0, 16, true)), "未知显示位拒绝");
        persistence(helper, replacement, cabinet);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            ControllerSettingsPayload.STREAM_CODEC.encode(buffer, settings);
            helper.assertValueEqual(settings, ControllerSettingsPayload.STREAM_CODEC.decode(buffer), "柜体协议往返");
        } finally { buffer.release(); }
        // 两款人行灯复用同一控制柜，验证注册实体、配置校验和人行配时分支。
        var pedestrians = new SignalEntity[2];
        var pedestrianBlocks = java.util.List.of(TrafficBlocks.PEDESTRIAN_COUNTDOWN_TOP, TrafficBlocks.PEDESTRIAN_COUNTDOWN_BOTTOM);
        for (int i = 0; i < pedestrians.length; i++) {
            var pos = helper.absolutePos(new BlockPos(1 + i, 2, 3));
            level.setBlock(pos, pedestrianBlocks.get(i).get().defaultBlockState(), 3);
            pedestrians[i] = (SignalEntity) level.getBlockEntity(pos);
            pedestrians[i].link(cabinet);
            player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 1.5);
            helper.assertTrue(SignalNetworking.apply(player, new SignalSettingsPayload(pos, 0, 1, 1, 0, 7, true)), "倒计时人行灯使用人行配置");
            helper.assertTrue(!SignalNetworking.apply(player, new SignalSettingsPayload(pos, 0, 2, 1, 0, 7, true)), "倒计时人行灯拒绝黄灯");
            persistence(helper, pedestrians[i], cabinet);
        }
        long start = level.getGameTime() + 40;
        int[] flashes = {0};
        boolean[] wasOff = {false};
        helper.onEachTick(() -> {
            replacement.tickSignal();
            for (var pedestrian : pedestrians) {
                pedestrian.tickSignal();
                var expected = cabinet.sample(0, true);
                helper.assertValueEqual(expected.phase(), pedestrian.active(), "人行灯使用无黄灯配时");
                helper.assertValueEqual(expected.seconds(), pedestrian.seconds(), "两款人行灯同步实际剩余秒数");
            }
            long elapsed = level.getGameTime() - start;
            if (elapsed < 0) {
                helper.assertValueEqual(SignalPhase.RED, replacement.active(), "启动清空期保持红灯");
            } else if (elapsed < 240) {
                helper.assertValueEqual(SignalPhase.GREEN, replacement.active(), "首阶段逻辑绿灯");
                int expected = (int) ((240 - elapsed + 19) / 20);
                helper.assertValueEqual(expected, replacement.seconds(), "真实倒计时秒数");
                boolean off = replacement.getBlockState().getValue(SignalBlock.PHASE) == SignalPhase.OFF;
                if (off && !wasOff[0]) flashes[0]++;
                wasOff[0] = off;
            } else {
                helper.assertValueEqual(4, flashes[0], "九秒一次及三二一各一次，共四次闪烁");
                helper.assertValueEqual(SignalPhase.YELLOW, replacement.active(), "倒到一后直接进入黄灯");
                level.setBlock(cabinetPos, Blocks.AIR.defaultBlockState(), 3);
                replacement.tickSignal();
                helper.assertTrue(replacement.controller() == null, "拆柜解除失效连接");
                helper.assertValueEqual(SignalPhase.RED, replacement.getBlockState().getValue(SignalBlock.PHASE), "拆柜回到红灯");
                for (var pedestrian : pedestrians) {
                    helper.assertValueEqual(SignalPhase.RED, pedestrian.active(), "人行灯绿灯结束直接转红");
                    pedestrian.tickSignal();
                    helper.assertTrue(pedestrian.controller() == null, "人行灯拆柜解除连接");
                    helper.assertValueEqual(0, pedestrian.seconds(), "解除连接清除数字");
                }
                player.discard();
                helper.succeed();
            }
        });
    }
}
