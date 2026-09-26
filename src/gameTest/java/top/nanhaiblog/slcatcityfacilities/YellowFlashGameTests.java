package top.nanhaiblog.slcatcityfacilities;

import java.util.function.Consumer;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import top.nanhaiblog.slcatcityfacilities.block.PedestrianBlock;
import top.nanhaiblog.slcatcityfacilities.block.SignalBlock;
import top.nanhaiblog.slcatcityfacilities.block.SignalPhase;
import top.nanhaiblog.slcatcityfacilities.control.ControllerEntity;
import top.nanhaiblog.slcatcityfacilities.control.SignalEntity;
import top.nanhaiblog.slcatcityfacilities.control.YellowFlashPolicy;
import top.nanhaiblog.slcatcityfacilities.network.ControllerNetworking;
import top.nanhaiblog.slcatcityfacilities.network.ControllerSettingsPayload;
import top.nanhaiblog.slcatcityfacilities.network.SignalNetworking;
import top.nanhaiblog.slcatcityfacilities.network.SignalSettingsPayload;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficItems;

/** 在真实服务器中验证单灯隔离、整柜覆盖、退出恢复及存档和非法消息。 */
@EventBusSubscriber(modid = SLCatCityFacilities.MODID)
public final class YellowFlashGameTests {
    private static final Identifier ID = Identifier.fromNamespaceAndPath(SLCatCityFacilities.MODID, "yellow_flash");
    private static final ResourceKey<Consumer<GameTestHelper>> FUNCTION = ResourceKey.create(Registries.TEST_FUNCTION, ID);
    /** 静态测试入口不创建实例。 */
    private YellowFlashGameTests() {}
    /** 注册独立测试函数，不进入发布包。 */
    @SubscribeEvent
    public static void registerFunction(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, registry -> registry.register(ID, YellowFlashGameTests::verify));
    }
    /** 使用有限刻数测试，避免触碰玩家世界。 */
    @SubscribeEvent
    public static void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(ID);
        event.registerTest(ID, new FunctionGameTestInstance(FUNCTION,
                new TestData<>(environment, Identifier.withDefaultNamespace("empty"), 160, 0, true)));
    }
    /** 移动持扳手的玩家到目标设备，走实际网络保存入口。 */
    private static void approach(ServerPlayer player, BlockPos pos) {
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 1.5);
    }
    /** 保存机动车本灯黄闪，同时启用既有显示位以检查覆盖优先级。 */
    private static void local(GameTestHelper helper, ServerPlayer player, SignalEntity lamp, boolean flash) {
        approach(player, lamp.getBlockPos());
        helper.assertTrue(SignalNetworking.apply(player, new SignalSettingsPayload(lamp.getBlockPos(), 0,
                lamp.configuredPhase().ordinal(), 0, 0, 7, lamp.controller() != null, flash)), "保存本灯黄闪");
    }
    /** 保存短周期方案及两个独立柜体开关。 */
    private static void cabinet(GameTestHelper helper, ServerPlayer player, ControllerEntity cabinet, boolean running, boolean flash) {
        approach(player, cabinet.getBlockPos());
        helper.assertTrue(ControllerNetworking.apply(player,
                new ControllerSettingsPayload(cabinet.getBlockPos(), "1:12;2:12", 3, 2, running, flash)), "保存柜体黄闪");
    }
    /** 获取实际可见灯色，人行设备使用其独立状态属性。 */
    private static SignalPhase visible(SignalEntity lamp) {
        return lamp.getBlockState().getValue(lamp.getBlockState().getBlock() instanceof PedestrianBlock
                ? PedestrianBlock.PHASE : SignalBlock.PHASE);
    }
    /** 实际推进输出并断言黄闪或熄灭，所有黄闪输出都不得残留数字。 */
    private static void overridden(GameTestHelper helper, SignalEntity lamp, boolean motor) {
        lamp.tickSignal();
        SignalPhase expected = motor && Math.floorMod(helper.getLevel().getGameTime(), 20) < 10 ? SignalPhase.YELLOW : SignalPhase.OFF;
        helper.assertValueEqual(expected, visible(lamp), "覆盖后的实际灯色");
        helper.assertValueEqual(0, lamp.seconds(), "覆盖清空倒计时");
    }
    /** 检查新状态真实存档及协议往返，缺失字段必须按旧存档默认关闭。 */
    private static void persistence(GameTestHelper helper, SignalEntity lamp, ControllerEntity cabinet) {
        var registries = helper.getLevel().registryAccess();
        var tag = lamp.saveWithFullMetadata(registries);
        var restored = (SignalEntity) BlockEntity.loadStatic(lamp.getBlockPos(), lamp.getBlockState(), tag, registries);
        helper.assertTrue(restored.yellowFlash(), "单灯开关存档");
        helper.assertValueEqual(lamp.configuredPhase(), restored.configuredPhase(), "手动恢复灯色存档");
        var cabinetTag = cabinet.saveWithFullMetadata(registries);
        var restoredCabinet = (ControllerEntity) BlockEntity.loadStatic(cabinet.getBlockPos(), cabinet.getBlockState(), cabinetTag, registries);
        helper.assertTrue(restoredCabinet.yellowFlash() && restored.linkedTo(restoredCabinet), "整柜开关和连接身份存档");
        tag.remove("yellowFlash"); tag.remove("manualPhase"); cabinetTag.remove("yellowFlash");
        restored = (SignalEntity) BlockEntity.loadStatic(lamp.getBlockPos(), lamp.getBlockState(), tag, registries);
        restoredCabinet = (ControllerEntity) BlockEntity.loadStatic(cabinet.getBlockPos(), cabinet.getBlockState(), cabinetTag, registries);
        helper.assertTrue(!restored.yellowFlash() && !restoredCabinet.yellowFlash(), "旧存档默认关闭");
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var single = new SignalSettingsPayload(lamp.getBlockPos(), 0, 1, 0, 0, 7, true, true);
            SignalSettingsPayload.STREAM_CODEC.encode(buffer, single);
            helper.assertValueEqual(single, SignalSettingsPayload.STREAM_CODEC.decode(buffer), "单灯消息往返");
            var all = new ControllerSettingsPayload(cabinet.getBlockPos(), "1:12;2:12", 3, 2, false, true);
            ControllerSettingsPayload.STREAM_CODEC.encode(buffer, all);
            helper.assertValueEqual(all, ControllerSettingsPayload.STREAM_CODEC.decode(buffer), "柜体消息往返");
        } finally { buffer.release(); }
    }
    /** 一个场景复用六种灯具，分别检查正常控制、两种覆盖及连接生命周期。 */
    private static void verify(GameTestHelper helper) {
        for (int tick : new int[]{0, 9, 10, 19, 20}) {
            helper.assertValueEqual(tick % 20 < 10 ? SignalPhase.YELLOW : SignalPhase.OFF,
                    YellowFlashPolicy.resolve(true, true, false, tick), "闪烁边界");
            helper.assertTrue(YellowFlashPolicy.resolve(true, false, false, tick) == null, "无覆盖保持正常");
            helper.assertValueEqual(SignalPhase.OFF, YellowFlashPolicy.resolve(false, false, true, tick), "非机动车整柜熄灭");
        }
        var level = helper.getLevel();
        BlockPos cabinetPos = helper.absolutePos(new BlockPos(1, 2, 3));
        level.setBlock(cabinetPos.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(cabinetPos, TrafficBlocks.TRAFFIC_CONTROLLER.get().defaultBlockState(), 2);
        var controller = (ControllerEntity) level.getBlockEntity(cabinetPos);
        Block[] blocks = {TrafficBlocks.VERTICAL.get(), TrafficBlocks.HORIZONTAL.get(), TrafficBlocks.PEDESTRIAN.get(),
                TrafficBlocks.PEDESTRIAN_COUNTDOWN_TOP.get(), TrafficBlocks.PEDESTRIAN_COUNTDOWN_BOTTOM.get(), TrafficBlocks.COUNTDOWN.get()};
        SignalEntity[] lamps = new SignalEntity[6];
        for (int i = 0; i < lamps.length; i++) {
            BlockPos pos = helper.absolutePos(new BlockPos(1 + i % 3, 2, i < 3 ? 1 : 2));
            level.setBlock(pos, blocks[i].defaultBlockState(), 2);
            lamps[i] = (SignalEntity) level.getBlockEntity(pos);
        }
        BlockPos otherPos = helper.absolutePos(new BlockPos(5, 2, 3));
        level.setBlock(otherPos.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(otherPos, TrafficBlocks.TRAFFIC_CONTROLLER.get().defaultBlockState(), 2);
        var otherCabinet = (ControllerEntity) level.getBlockEntity(otherPos);
        BlockPos otherLampPos = otherPos.north();
        level.setBlock(otherLampPos, TrafficBlocks.VERTICAL.get().defaultBlockState(), 2);
        var otherLamp = (SignalEntity) level.getBlockEntity(otherLampPos);
        otherLamp.link(otherCabinet);
        BlockPos unlinkedPos = otherLampPos.north();
        level.setBlock(unlinkedPos, TrafficBlocks.HORIZONTAL.get().defaultBlockState().setValue(SignalBlock.PHASE, SignalPhase.GREEN), 2);
        var unlinked = (SignalEntity) level.getBlockEntity(unlinkedPos);
        var player = GameTestPlayers.create(helper);
        player.setGameMode(GameType.CREATIVE);
        player.setItemInHand(InteractionHand.MAIN_HAND, TrafficItems.CONFIGURATION_WRENCH.get().getDefaultInstance());
        approach(player, lamps[0].getBlockPos());
        helper.assertTrue(SignalNetworking.apply(player, new SignalSettingsPayload(lamps[0].getBlockPos(), 0, SignalPhase.GREEN.ordinal())), "手动绿灯");
        local(helper, player, lamps[0], true);
        for (int tick = 1; tick <= 20; tick++) helper.runAtTickTime(tick, () -> {
            overridden(helper, lamps[0], true);
            helper.assertValueEqual(SignalPhase.GREEN, lamps[0].configuredPhase(), "黄闪两半周期保持手动恢复值");
            local(helper, player, lamps[0], true);
        });
        helper.runAtTickTime(21, () -> {
            var registries = level.registryAccess();
            var restored = (SignalEntity) BlockEntity.loadStatic(lamps[0].getBlockPos(), lamps[0].getBlockState(),
                    lamps[0].saveWithFullMetadata(registries), registries);
            level.setBlockEntity(restored);
            lamps[0] = restored;
            overridden(helper, lamps[0], true);
            helper.assertValueEqual(SignalPhase.GREEN, lamps[0].configuredPhase(), "重载后保留手动绿灯");
        });
        helper.runAtTickTime(22, () -> {
            local(helper, player, lamps[0], false);
            helper.assertValueEqual(SignalPhase.GREEN, visible(lamps[0]), "未连接退出恢复绿灯");
            for (var lamp : lamps) lamp.link(controller);
            cabinet(helper, player, controller, true, false);
            local(helper, player, lamps[0], true);
        });
        helper.runAtTickTime(65, () -> {
            overridden(helper, lamps[0], true);
            for (int i = 1; i < lamps.length; i++) {
                lamps[i].tickSignal();
                helper.assertValueEqual(SignalPhase.GREEN, visible(lamps[i]), "单灯黄闪不影响同组设备");
                helper.assertTrue(lamps[i].seconds() > 0, "其他设备倒计时正常");
            }
            local(helper, player, lamps[0], false);
            helper.assertValueEqual(controller.sample(0, false).phase(), visible(lamps[0]), "退出接回当前阶段而不重启");
            cabinet(helper, player, controller, false, true);
            local(helper, player, lamps[0], true);
            for (int i = 0; i < lamps.length; i++) overridden(helper, lamps[i], i < 2);
            persistence(helper, lamps[0], controller);
            otherLamp.tickSignal(); unlinked.tickSignal();
            helper.assertValueEqual(SignalPhase.RED, visible(otherLamp), "全路段黄闪不影响其他柜体");
            helper.assertValueEqual(SignalPhase.GREEN, visible(unlinked), "全路段黄闪不影响未连接灯");
            lamps[1].unlink();
            helper.assertValueEqual(SignalPhase.RED, visible(lamps[1]), "解除连接移除柜体覆盖");
            lamps[1].link(controller);
            overridden(helper, lamps[1], true);
            approach(player, controller.getBlockPos());
            helper.assertTrue(!ControllerNetworking.apply(player,
                    new ControllerSettingsPayload(controller.getBlockPos(), "0:12", 3, 2, true, false)), "非法方案不能关闭黄闪");
            helper.assertTrue(controller.yellowFlash() && !controller.running(), "拒绝后柜体开关完整保留");
            for (int i = 2; i < lamps.length; i++) {
                approach(player, lamps[i].getBlockPos());
                helper.assertTrue(!SignalNetworking.apply(player, new SignalSettingsPayload(lamps[i].getBlockPos(), 0, 0,
                        i == 5 ? 2 : 1, 7, 0, true, true)), "非机动车拒绝单灯黄闪");
                helper.assertValueEqual(0, lamps[i].group(), "拒绝请求不能部分修改组号");
            }
            cabinet(helper, player, controller, false, false);
            lamps[2].tickSignal();
            helper.assertValueEqual(SignalPhase.RED, visible(lamps[2]), "停机退出恢复人行红灯");
            cabinet(helper, player, controller, true, true);
            cabinet(helper, player, controller, true, false);
            lamps[1].tickSignal();
            helper.assertValueEqual(SignalPhase.RED, visible(lamps[1]), "全路段退出先全红");
            overridden(helper, lamps[0], true);
        });
        helper.runAtTickTime(106, () -> {
            lamps[1].tickSignal();
            helper.assertValueEqual(SignalPhase.GREEN, visible(lamps[1]), "退出四十刻后首阶段运行");
            overridden(helper, lamps[0], true);
            level.setBlock(cabinetPos, Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(cabinetPos, TrafficBlocks.TRAFFIC_CONTROLLER.get().defaultBlockState(), 2);
            for (var lamp : lamps) lamp.tickSignal();
            helper.assertTrue(lamps[0].controller() == null, "黄闪中仍清理旧柜身份");
            overridden(helper, lamps[0], true);
            local(helper, player, lamps[0], false);
            helper.assertValueEqual(SignalPhase.RED, visible(lamps[0]), "失联后退出恢复红灯");
            helper.assertValueEqual(SignalPhase.OFF, visible(lamps[5]), "失联双数字屏熄灭");
            helper.succeed();
        });
    }
}
