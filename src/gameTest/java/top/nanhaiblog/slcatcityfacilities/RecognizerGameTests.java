package top.nanhaiblog.slcatcityfacilities;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import top.nanhaiblog.slcatcityfacilities.barrier.*;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks;

/** 真实游戏世界验证识别器物品交互、保存、通用模型会话与权限。 */
@EventBusSubscriber(modid = SLCatCityFacilities.MODID)
public final class RecognizerGameTests {
    /** 事件类无需创建实例。 */
    private RecognizerGameTests() {}
    /** 测试身份不复用其他设施的回归入口。 */
    private static Identifier id() { return Identifier.fromNamespaceAndPath(SLCatCityFacilities.MODID, "recognizer"); }
    /** 将测试函数注册到原生测试表。 */
    @SubscribeEvent
    public static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, registry -> registry.register(id(), RecognizerGameTests::verify));
    }
    /** 使用隔离空结构，测试结束后由测试服务器退出，不触碰玩家存档。 */
    @SubscribeEvent
    public static void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(id());
        ResourceKey<Consumer<GameTestHelper>> function = ResourceKey.create(Registries.TEST_FUNCTION, id());
        event.registerTest(id(), new FunctionGameTestInstance(function, new TestData<>(environment, Identifier.withDefaultNamespace("empty"), 200, 0, true)));
    }
    /** 用真实物品入口覆盖上下半部、旋转回环、状态、型号、存档以及失效请求。 */
    private static void verify(GameTestHelper helper) {
        var level = helper.getLevel(); var player = GameTestPlayers.create(helper);
        var root = helper.absolutePos(new BlockPos(2, 3, 2));
        player.setGameMode(GameType.SURVIVAL); player.setPos(root.getX()+.5, root.getY(), root.getZ()-2);
        level.setBlock(root.below(), Blocks.STONE.defaultBlockState(), 3);
        var stack = new ItemStack(TrafficBlocks.RECOGNIZER.get(), 2);
        var hit = new BlockHitResult(Vec3.atCenterOf(root.below()).add(0,.5,0), Direction.UP, root.below(), false);
        ((BlockItem)stack.getItem()).useOn(new UseOnContext(level,player,InteractionHand.MAIN_HAND,stack,hit));
        helper.assertTrue(stack.getCount()==1 && level.getBlockEntity(root) instanceof top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity,
                "真实放置只扣一件并创建主实体");
        var device = (top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity)level.getBlockEntity(root);
        helper.assertTrue(level.getBlockEntity(root.above())==null && device.angleDegrees()==0, "上半部无重复实体，默认正放");
        var upper = new BlockHitResult(Vec3.atCenterOf(root.above()), Direction.NORTH, root.above(), false);
        var rotator = new ItemStack(top.nanhaiblog.slcatcityfacilities.registry.TrafficItems.ANGLE_ROTATOR.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, rotator);
        for (int i=0;i<72;i++) {
            rotator.getItem().useOn(new UseOnContext(level,player,InteractionHand.MAIN_HAND,rotator,upper));
            helper.assertTrue(device.angleDegrees()==((i+1)*5)%360, "每次顺转精确五度");
        }
        helper.assertTrue(device.angleDegrees()==0, "七十二次顺转回到零度");
        player.setShiftKeyDown(true);
        rotator.getItem().useOn(new UseOnContext(level,player,InteractionHand.MAIN_HAND,rotator,upper));
        helper.assertTrue(device.angleDegrees()==355 && device.status()==0, "潜行右键逆转五度且不改变显示状态");
        player.setShiftKeyDown(false); player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        level.getBlockState(root.above()).useWithoutItem(level,player,upper);
        helper.assertTrue(device.status()==0, "上半部普通右键不再改变业务状态");
        var transformer = new ItemStack(top.nanhaiblog.slcatcityfacilities.registry.TrafficItems.MODEL_TRANSFORMER.get());
        player.setItemInHand(InteractionHand.MAIN_HAND,transformer);
        // 内存测试玩家未完成网络握手；与既有配置测试一样直接建立会话，随后全部走生产请求校验。
        var session = top.nanhaiblog.slcatcityfacilities.network.ConfigSessions.get(player).open(player,root,device.identity());
        var first = request(player,session.token,"model", "{\"model\":1,\"revision\":0}");
        helper.assertTrue(com.google.gson.JsonParser.parseString(first.data()).getAsJsonObject().getAsJsonArray("previews").size()==3,
                "服务端提供三款预览纹理，页面不硬编码型号");
        helper.assertTrue(first.action().equals("ok") && device.modelIndex()==1 && device.angleDegrees()==355 && device.status()==0,
                "通用网络选择型号保留状态和角度");
        helper.assertTrue(request(player,session.token,"model","{\"model\":2,\"revision\":0}").action().equals("error") && device.modelIndex()==1, "过期修订不能覆盖型号");
        helper.assertTrue(request(player,session.token,"model","{\"model\":3,\"revision\":1}").action().equals("error"), "非法型号无副作用");
        helper.assertTrue(request(player,session.token,"model","{\"model\":1.5,\"revision\":1}").action().equals("error"), "非整数型号拒绝");
        helper.assertTrue(request(player,session.token,"mutate","{}").action().equals("error"), "模型会话不能编辑信号目录");
        helper.assertTrue(request(player,session.token,"model","{\"model\":2,\"revision\":1}").action().equals("ok"), "第三款型号可选");
        var copy = (top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity)net.minecraft.world.level.block.entity.BlockEntity.loadStatic(root, device.getBlockState(), device.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        helper.assertTrue(copy.modelIndex()==2 && copy.angleDegrees()==355 && copy.status()==0 && copy.identity().equals(device.identity()), "存档往返保留完整外观与身份");
        player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        helper.assertTrue(request(player,session.token,"model","{\"model\":0,\"revision\":2}").action().equals("error"), "放下工具后会话拒绝写入");
        player.setItemInHand(InteractionHand.MAIN_HAND,transformer);
        session = top.nanhaiblog.slcatcityfacilities.network.ConfigSessions.get(player).open(player,root,device.identity());
        level.removeBlock(root,false);
        level.setBlock(root,TrafficBlocks.RECOGNIZER.get().defaultBlockState(),3);
        helper.assertTrue(request(player,session.token,"model","{\"model\":0,\"revision\":0}").action().equals("error"), "同位置新设备不能复用旧身份");
        level.removeBlock(root,false);
        helper.assertTrue(level.isEmptyBlock(root.above()), "拆除下半部同步清理上半部");
        helper.succeed();
    }
    /** 经过生产协议验证请求，不直接调用型号写入方法掩盖权限缺陷。 */
    private static top.nanhaiblog.slcatcityfacilities.network.ConfigResponse request(net.minecraft.server.level.ServerPlayer player, java.util.UUID token, String action, String data) {
        return top.nanhaiblog.slcatcityfacilities.network.ConfigNetworking.apply(player,
                new top.nanhaiblog.slcatcityfacilities.network.ConfigRequest(token,java.util.UUID.randomUUID(),action,data));
    }
}
