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
public final class ParkingGameTests {
    /** 事件类无需创建实例。 */
    private ParkingGameTests() {}
    /** 测试身份不复用其他设施的回归入口。 */
    private static Identifier id() { return Identifier.fromNamespaceAndPath(SLCatCityFacilities.MODID, "parking"); }
    /** 将测试函数注册到原生测试表。 */
    @SubscribeEvent
    public static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, registry -> registry.register(id(), ParkingGameTests::verify));
    }
    /** 使用隔离空结构，测试结束后由测试服务器退出，不触碰玩家存档。 */
    @SubscribeEvent
    public static void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(id());
        ResourceKey<Consumer<GameTestHelper>> function = ResourceKey.create(Registries.TEST_FUNCTION, id());
        event.registerTest(id(), new FunctionGameTestInstance(function, new TestData<>(environment, Identifier.withDefaultNamespace("empty"), 400, 0, true)));
    }
    /** 在真实世界验证共闸排队、过杆即降、抬杆记账、落杆中防夹反向、对向抑制及身份持久化。 */
    private static void verify(GameTestHelper helper) {
        ParkingBillingGameChecks.run(helper);
        ParkingCardGameChecks.run(helper);
        var level=helper.getLevel();var root=helper.absolutePos(new BlockPos(4,3,6));
        var gateBlock=TrafficBlocks.STRAIGHT_BARRIER.get();level.setBlock(root,gateBlock.defaultBlockState(),3);
        var gate=(BarrierEntity)level.getBlockEntity(root);
        for(int i=1;i<=2;i++)level.setBlock(root.above().east(i),TrafficBlocks.BARRIER_ROD.get().defaultBlockState().setValue(FacilityBlock.FACING,Direction.NORTH),3);
        var serverPos=root.offset(-4,0,0);level.setBlock(serverPos.below(),Blocks.STONE.defaultBlockState(),3);
        level.setBlock(serverPos,TrafficBlocks.PARKING_SERVER.get().defaultBlockState(),3);
        TrafficBlocks.PARKING_SERVER.get().setPlacedBy(level,serverPos,level.getBlockState(serverPos),null,ItemStack.EMPTY);
        var server=(top.nanhaiblog.slcatcityfacilities.parking.ParkingServerEntity)level.getBlockEntity(serverPos);
        var lot=server.lot();lot.configure(1,"Asia/Shanghai","test");
        var entry=reader(helper,root.offset(-2,0,-4),false,root.offset(1,-1,-5),root.offset(2,-1,-3),root);
        var exit=reader(helper,root.offset(-2,0,4),true,root.offset(1,-1,3),root.offset(2,-1,5),root);
        top.nanhaiblog.slcatcityfacilities.parking.ParkingLinks.connect(entry,server);
        top.nanhaiblog.slcatcityfacilities.parking.ParkingLinks.connect(exit,server);
        verifyLinker(helper,entry,gate);
        top.nanhaiblog.slcatcityfacilities.parking.ParkingLinks.connect(exit,gate);
        var car=helper.spawn(net.minecraft.world.entity.EntityType.PIG,new BlockPos(5,3,2));car.setNoAi(true);car.setNoGravity(true);
        var other=helper.spawn(net.minecraft.world.entity.EntityType.PIG,new BlockPos(5,3,10));other.setNoAi(true);other.setNoGravity(true);
        top.nanhaiblog.slcatcityfacilities.parking.VehiclePlates.write(car,"A");top.nanhaiblog.slcatcityfacilities.parking.VehiclePlates.write(other,"B");
        verifyConfig(helper,server,entry,car);
        var debris=new net.minecraft.world.entity.item.ItemEntity(level,root.getX()+1.5,root.getY(),root.getZ()+.5,new ItemStack(net.minecraft.world.item.Items.STONE));
        debris.setNoGravity(true);level.addFreshEntity(debris);
        helper.assertTrue(!gate.traffic.blocksClosing(level),"掉落物不触发区域防夹");debris.discard();
        var unknown=root.offset(200000,0,200000);gate.traffic.readers.put(unknown,"unloaded");
        helper.assertTrue(gate.traffic.blocksClosing(level)&&!top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks.contains(level,unknown),"未知区块阻止落杆且不强制加载");gate.traffic.readers.remove(unknown);
        gate.traffic.tick(level,root,gate);
        helper.assertTrue(lot.present.containsKey("A") && lot.present.size()==1 && entry.status()==1 && exit.status()==3,"只有先到入口记账，出口等待");
        helper.assertTrue(!lot.admit("A",false,"same plate"),"同牌载具不得重复入场");
        var restored=new GateTraffic();restored.load(gate.traffic.encode());gate.traffic.load(restored.encode());
        gate.traffic.tick(level,root,gate);helper.assertTrue(lot.present.size()==1,"恢复通行锁不能重复记账");
        var player=GameTestPlayers.create(helper);player.setPos(root.getX(),root.getY(),root.getZ()-1);
        helper.assertTrue(gateBlock.toggle(level.getBlockState(root),level,root,player)==net.minecraft.world.InteractionResult.FAIL,"联动主机禁止手动升降");
        var copy=(top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity)net.minecraft.world.level.block.entity.BlockEntity.loadStatic(entry.getBlockPos(),entry.getBlockState(),entry.saveWithFullMetadata(level.registryAccess()),level.registryAccess());
        helper.assertTrue(copy.parking.gate.equals(root)&&copy.parking.recognition!=null,"识别器保存连接和选区");
        helper.runAfterDelay(60,()->{
            helper.assertTrue(level.getBlockState(root).getValue(BarrierBlock.OPEN),"车辆停在识别区不会超时落杆");
            car.setPos(root.getX()+1.5,root.getY(),root.getZ()+.5);
        });
        helper.runAfterDelay(120,()->{
            helper.assertTrue(level.getBlockState(root).getValue(BarrierBlock.OPEN)&&lot.present.containsKey("A"),"车辆停在防夹区持续抬杆");
            car.setPos(root.getX()+1.5,root.getY(),root.getZ()+4.5);
        });
        var safetyBody=new ArmorStand[1];
        helper.runAfterDelay(122,()->helper.assertTrue(!level.getBlockState(root).getValue(BarrierBlock.OPEN),"车辆驶入对向识别区立即落杆，不额外等待两秒"));
        helper.runAfterDelay(130,()->{
            safetyBody[0]=helper.spawn(net.minecraft.world.entity.EntityType.ARMOR_STAND,new BlockPos(5,3,6));safetyBody[0].setNoGravity(true);
            helper.assertTrue(gate.traffic.blocksClosing(level),"落杆过程中生物进入防夹区立即阻止下降");
        });
        helper.runAfterDelay(145,()->{helper.assertTrue(level.getBlockState(root).getValue(BarrierBlock.OPEN),"防夹区重新占用取消落杆并抬杆");safetyBody[0].discard();});
        helper.runAfterDelay(290,()->{
            helper.assertTrue(lot.present.containsKey("A"),"入口车辆进入对向识别区不立即出场");
            helper.assertTrue(exit.status()==1 && lot.present.size()==1,"落杆后允许无记录出口车辆通行且不释放他人车位");
            helper.assertTrue(lot.logs.stream().filter(log->log.get("result").getAsString().equals("entry")).count()==1,"持久锁恢复和重复扫描不刷入场日志");
            verifyArchive(helper,server);
            verifyReconnect(helper,root.offset(12,0,0));
            car.discard();other.discard();
            level.removeBlock(entry.getBlockPos(),false);
            helper.assertTrue(gate.traffic.blocksClosing(level),"抬杆后识别器拆除不能将未知防夹区当作安全");
        });
        helper.runAfterDelay(350,()->{helper.assertTrue(level.getBlockState(root).getValue(BarrierBlock.OPEN),"失去区域来源后保持抬杆");helper.succeed();});
    }
    /** 创建有完整检测及防夹区域的识别器，所有连接仍走生产双端校验规则。 */
    private static top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity reader(GameTestHelper helper,BlockPos pos,boolean exit,BlockPos first,BlockPos second,BlockPos gate) {
        var level=helper.getLevel();level.setBlock(pos.below(),Blocks.STONE.defaultBlockState(),3);level.setBlock(pos,TrafficBlocks.RECOGNIZER.get().defaultBlockState(),3);
        TrafficBlocks.RECOGNIZER.get().setPlacedBy(level,pos,level.getBlockState(pos),null,ItemStack.EMPTY);
        var reader=(top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity)level.getBlockEntity(pos);reader.parking.exit=exit;
        reader.parking.recognition=new top.nanhaiblog.slcatcityfacilities.parking.ParkingRegion(first,second,0,4);
        reader.parking.safety=new top.nanhaiblog.slcatcityfacilities.parking.ParkingRegion(gate.offset(1,-1,-1),gate.offset(2,-1,1),0,4);
        reader.parkingChanged();return reader;
    }
    /** 生产配置请求验证权限、修订、模板及工具会话隔离，拒绝路径保持原设置。 */
    private static void verifyConfig(GameTestHelper helper,top.nanhaiblog.slcatcityfacilities.parking.ParkingServerEntity server,
            top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity reader,net.minecraft.world.entity.Entity vehicle) {
        var player=GameTestPlayers.create(helper);var pos=server.getBlockPos();player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()-1);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(top.nanhaiblog.slcatcityfacilities.registry.TrafficItems.CONFIGURATION_WRENCH.get()));
        var session=top.nanhaiblog.slcatcityfacilities.network.ConfigSessions.get(player).open(player,pos,server.identity);session.mode="parking";
        server.lot().proprietor=player.getUUID().toString();
        long revision=server.lot().revision;
        var change=new com.google.gson.JsonObject();change.addProperty("op","resident_add");change.addProperty("plate","A");change.addProperty("revision",revision);
        helper.assertTrue(request(player,session,"parking",change).action().equals("ok") && server.lot().residents.contains("A"),"服务器常驻名单通过生产请求保存");
        helper.assertTrue(request(player,session,"parking",change).action().equals("error"),"旧修订不能覆盖名单");
        helper.assertTrue(request(player,session,"mutate",new com.google.gson.JsonObject()).action().equals("error"),"停车会话不能写信号目录");
        player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        helper.assertTrue(request(player,session,"refresh",new com.google.gson.JsonObject()).action().equals("error"),"放下扳手即拒绝配置");
        player.setPos(reader.getBlockPos().getX()+.5,reader.getBlockPos().getY(),reader.getBlockPos().getZ()-1);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(top.nanhaiblog.slcatcityfacilities.registry.TrafficItems.CONFIGURATION_WRENCH.get()));
        session=top.nanhaiblog.slcatcityfacilities.network.ConfigSessions.get(player).open(player,reader.getBlockPos(),reader.identity());session.mode="parking";
        var draft=reader.parking.encode();draft.addProperty("op","recognizer_save");draft.addProperty("recognitionOffset",0);draft.addProperty("recognitionHeight",4);draft.addProperty("safetyOffset",0);draft.addProperty("safetyHeight",4);
        draft.getAsJsonArray("templates").get(0).getAsJsonArray().get(0).getAsJsonObject().addProperty("text","{unknown}");
        long before=reader.parking.revision;helper.assertTrue(request(player,session,"parking",draft).action().equals("error")&&before==reader.parking.revision,"非法参数不部分保存");
        verifySelection(helper,player,reader);
        var tool=new ItemStack(top.nanhaiblog.slcatcityfacilities.registry.TrafficItems.PLATE_CONFIGURATOR.get());player.setItemInHand(InteractionHand.MAIN_HAND,tool);
        top.nanhaiblog.slcatcityfacilities.item.PlateConfiguratorItem.value(tool,"plateToolId","test-tool");
        player.setPos(vehicle.getX(),vehicle.getY(),vehicle.getZ()-1);
        session=top.nanhaiblog.slcatcityfacilities.network.ConfigSessions.get(player).open(player,player.blockPosition(),"test-tool");session.mode="plate";
        var plate=new com.google.gson.JsonObject();plate.addProperty("op","plate_save");plate.addProperty("plate","A2");
        helper.assertTrue(request(player,session,"parking",plate).action().equals("ok"),"车牌通过工具会话保存");
        session.target=vehicle.getUUID();plate.addProperty("op","bind");plate.addProperty("current","A");
        helper.assertTrue(request(player,session,"parking",plate).action().equals("ok")&&top.nanhaiblog.slcatcityfacilities.parking.VehiclePlates.read(vehicle).equals("A2"),"载具已有车牌通过确认请求替换");
        helper.assertTrue(request(player,session,"parking",plate).action().equals("error"),"旧牌快照不能覆盖并发修改");
        plate.addProperty("op","clear");plate.addProperty("current","A2");
        helper.assertTrue(request(player,session,"parking",plate).action().equals("ok")&&top.nanhaiblog.slcatcityfacilities.parking.VehiclePlates.read(vehicle).isEmpty(),"确认清除车牌标签");
        top.nanhaiblog.slcatcityfacilities.item.PlateConfiguratorItem.value(tool,"plate","A");plate.addProperty("op","bind");plate.addProperty("current","");
        helper.assertTrue(request(player,session,"parking",plate).action().equals("ok"),"空载具绑定车牌");
        var savedVehicle=net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING,helper.getLevel().registryAccess());
        vehicle.saveWithoutId(savedVehicle);top.nanhaiblog.slcatcityfacilities.parking.VehiclePlates.write(vehicle,"TRANSIENT");
        vehicle.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING,helper.getLevel().registryAccess(),savedVehicle.buildResult()));
        helper.assertTrue(top.nanhaiblog.slcatcityfacilities.parking.VehiclePlates.read(vehicle).equals("A"),"原生载具存储加载恢复车牌");
        player.setPos(pos.getX()-6,pos.getY(),pos.getZ()-6);
    }
    /** 两个识别器换新服务器及主机后可重新连接，失效身份不会永久锁死配置。 */
    private static void verifyReconnect(GameTestHelper helper,BlockPos root) {
        var level=helper.getLevel();var serverPos=root.west(4);var block=TrafficBlocks.PARKING_SERVER.get();
        level.setBlock(serverPos.below(),Blocks.STONE.defaultBlockState(),3);level.setBlock(serverPos,block.defaultBlockState(),3);
        block.setPlacedBy(level,serverPos,level.getBlockState(serverPos),null,ItemStack.EMPTY);
        var old=(top.nanhaiblog.slcatcityfacilities.parking.ParkingServerEntity)level.getBlockEntity(serverPos);
        level.setBlock(root,TrafficBlocks.STRAIGHT_BARRIER.get().defaultBlockState(),3);var gate=(BarrierEntity)level.getBlockEntity(root);
        var a=reader(helper,root.north(3),false,root.offset(0,-1,-3),root.offset(1,-1,-2),root);
        var b=reader(helper,root.south(3),true,root.offset(0,-1,2),root.offset(1,-1,3),root);
        top.nanhaiblog.slcatcityfacilities.parking.ParkingLinks.connect(a,old);top.nanhaiblog.slcatcityfacilities.parking.ParkingLinks.connect(b,old);
        top.nanhaiblog.slcatcityfacilities.parking.ParkingLinks.connect(a,gate);top.nanhaiblog.slcatcityfacilities.parking.ParkingLinks.connect(b,gate);
        level.removeBlock(serverPos,false);level.setBlock(serverPos,block.defaultBlockState(),3);block.setPlacedBy(level,serverPos,level.getBlockState(serverPos),null,ItemStack.EMPTY);
        var replacement=(top.nanhaiblog.slcatcityfacilities.parking.ParkingServerEntity)level.getBlockEntity(serverPos);
        helper.assertTrue(top.nanhaiblog.slcatcityfacilities.parking.ParkingLinks.connect(a,replacement)&&top.nanhaiblog.slcatcityfacilities.parking.ParkingLinks.connect(b,replacement),"共闸识别器可逐个连接替换服务器");
        level.removeBlock(root,false);level.setBlock(root,TrafficBlocks.STRAIGHT_BARRIER.get().defaultBlockState(),3);var newGate=(BarrierEntity)level.getBlockEntity(root);
        helper.assertTrue(top.nanhaiblog.slcatcityfacilities.parking.ParkingLinks.connect(a,newGate)&&top.nanhaiblog.slcatcityfacilities.parking.ParkingLinks.connect(b,newGate)&&newGate.traffic.readers.size()==2,"旧主机身份失效后可连接新主机");
        level.removeBlock(a.getBlockPos(),false);level.removeBlock(b.getBlockPos(),false);level.removeBlock(root,false);level.removeBlock(serverPos,false);
    }
    /** 实际调用扳手选点入口，核对两角预览、确认保存及修订变化取消。 */
    private static void verifySelection(GameTestHelper helper,net.minecraft.server.level.ServerPlayer player,top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity reader) {
        var area=reader.parking.recognition;var tool=player.getMainHandItem();var level=helper.getLevel();
        top.nanhaiblog.slcatcityfacilities.item.ParkingSelection.begin(player,reader,false);
        for(var corner:java.util.List.of(area.first(),area.second(),area.second())) {
            level.setBlock(corner,Blocks.STONE.defaultBlockState(),3);player.setPos(corner.getX()+.5,corner.getY()+1,corner.getZ()+.5);
            var hit=new BlockHitResult(Vec3.atCenterOf(corner),Direction.UP,corner,false);
            helper.assertTrue(tool.getItem().useOn(new UseOnContext(level,player,InteractionHand.MAIN_HAND,tool,hit))==net.minecraft.world.InteractionResult.SUCCESS,"选角及保存成功");
        }
        helper.assertTrue(reader.parking.recognition.equals(area)&&top.nanhaiblog.slcatcityfacilities.item.PlateConfiguratorItem.value(tool,"parkingSelection").isEmpty(),"确认后保存区域并退出选区");
        top.nanhaiblog.slcatcityfacilities.item.ParkingSelection.begin(player,reader,false);reader.parkingChanged();
        var hit=new BlockHitResult(Vec3.atCenterOf(area.second()),Direction.UP,area.second(),false);
        helper.assertTrue(tool.getItem().useOn(new UseOnContext(level,player,InteractionHand.MAIN_HAND,tool,hit))==net.minecraft.world.InteractionResult.FAIL,"设备修订变化使选区失效");
    }
    /** 检查真实 NBT 序列化的大日志及服务器拆装认领，拒绝重复物品劫持仍存在的档案。 */
    private static void verifyArchive(GameTestHelper helper,top.nanhaiblog.slcatcityfacilities.parking.ParkingServerEntity server) {
        var level=helper.getLevel();var storage=top.nanhaiblog.slcatcityfacilities.parking.ParkingStorage.get(level);var id=storage.create();var lot=storage.find(id);
        lot.resident("ARCHIVE",true,"test");for(int i=0;i<10010;i++)lot.log("ARCHIVE","entry","test");
        var encoded=top.nanhaiblog.slcatcityfacilities.parking.ParkingStorage.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,storage).result().orElseThrow();
        try {var bytes=new java.io.ByteArrayOutputStream();net.minecraft.nbt.NbtIo.write((net.minecraft.nbt.CompoundTag)encoded,new java.io.DataOutputStream(bytes));helper.assertTrue(bytes.size()>65535,"大日志实际写出超过单字符串限制");}
        catch(java.io.IOException error){throw new AssertionError(error);}
        var copy=top.nanhaiblog.slcatcityfacilities.parking.ParkingStorage.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE,encoded).result().orElseThrow();
        helper.assertTrue(copy.find(id).logs.size()==10000 && copy.find(id).logs.getFirst().get("resident").getAsBoolean(),"结构化日志保留一万条及车辆分类");
        var oldPos=server.getBlockPos();String archive=server.archive;var newPos=oldPos.offset(0,0,3);
        level.setBlock(newPos.below(),Blocks.STONE.defaultBlockState(),3);level.setBlock(newPos,TrafficBlocks.PARKING_SERVER.get().defaultBlockState(),3);
        var replacement=(top.nanhaiblog.slcatcityfacilities.parking.ParkingServerEntity)level.getBlockEntity(newPos);
        helper.assertTrue(!replacement.restore(archive),"原服务器仍存在时不能复制认领");
        var drops=Block.getDrops(server.getBlockState(),level,oldPos,server);
        helper.assertTrue(drops.size()==1 && top.nanhaiblog.slcatcityfacilities.item.PlateConfiguratorItem.value(drops.get(0),"parkingArchive").equals(archive),"真实掉落携带档案标识");
        level.removeBlock(oldPos,false);helper.assertTrue(replacement.restore(archive)&&replacement.lot().present.containsKey("A"),"拆除原服务器后恢复在场记录");
    }
    /** 原生玩家右键覆盖主机上下部、主副手与解除重连；无需潜行且不得启动闸杆。 */
    private static void verifyLinker(GameTestHelper helper,top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity reader,BarrierEntity gate) {
        var player=GameTestPlayers.create(helper);player.setGameMode(GameType.CREATIVE);
        var level=helper.getLevel();var root=gate.getBlockPos();
        ((BarrierBlock)gate.getBlockState().getBlock()).setPlacedBy(level,root,gate.getBlockState(),player,ItemStack.EMPTY);
        for(var hand:InteractionHand.values())for(var target:java.util.List.of(root,root.above())) {
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);player.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            var stack=new ItemStack(top.nanhaiblog.slcatcityfacilities.registry.TrafficItems.SIGNAL_LINKER.get());player.setItemInHand(hand,stack);
            for(var pos:java.util.List.of(reader.getBlockPos(),target)) {
                player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()-1);
                player.gameMode.useItemOn(player,level,stack,hand,new BlockHitResult(Vec3.atLowerCornerOf(pos).add(.5,.2,.25),Direction.NORTH,pos,false));
            }
            helper.assertTrue(!level.getBlockState(root).getValue(BarrierBlock.OPEN),"连接仪不能触发道闸升降");
            helper.assertTrue(reader.parking.gate!=null && reader.parking.gate.equals(root) && gate.traffic.readers.containsKey(reader.getBlockPos()),"上下机箱主副手正常连接");
            top.nanhaiblog.slcatcityfacilities.parking.ParkingLinks.connect(reader,gate);
        }
        top.nanhaiblog.slcatcityfacilities.parking.ParkingLinks.connect(reader,gate);
        player.discard();
    }

    /** 所有配置写入通过生产信封和会话校验，不直接调用被测修改方法。 */
    private static top.nanhaiblog.slcatcityfacilities.network.ConfigResponse request(net.minecraft.server.level.ServerPlayer player,
            top.nanhaiblog.slcatcityfacilities.network.ConfigSessions.Session session,String action,com.google.gson.JsonObject data) {
        return top.nanhaiblog.slcatcityfacilities.network.ConfigNetworking.apply(player,new top.nanhaiblog.slcatcityfacilities.network.ConfigRequest(session.token,java.util.UUID.randomUUID(),action,data.toString()));
    }

}
