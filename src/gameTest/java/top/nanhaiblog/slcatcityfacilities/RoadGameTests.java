package top.nanhaiblog.slcatcityfacilities;

import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import top.nanhaiblog.slcatcityfacilities.network.*;
import top.nanhaiblog.slcatcityfacilities.registry.RoadItems;
import top.nanhaiblog.slcatcityfacilities.roadmarking.*;

/** 在隔离真实服务器中验证半砖点位、即时连接、虚拟标记命中、强拆与生存权限。 */
@EventBusSubscriber(modid=SLCatCityFacilities.MODID)
public final class RoadGameTests {
    /** 静态注册测试无需实例。 */
    private RoadGameTests() {}
    /** 测试拥有独立稳定标识，支持现有过滤参数单独运行。 */
    private static Identifier id() { return Identifier.fromNamespaceAndPath(SLCatCityFacilities.MODID,"road_markings"); }
    /** 注册真实 GameTest 函数，正常发布构建不包含本测试源集。 */
    @SubscribeEvent public static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION,r->r.register(id(),RoadGameTests::verify));
    }
    /** 注册独立空结构测试，不打开或修改用户世界。 */
    @SubscribeEvent public static void registerTests(RegisterGameTestsEvent event) {
        var environment=event.registerEnvironment(id());
        ResourceKey<Consumer<GameTestHelper>> function=ResourceKey.create(Registries.TEST_FUNCTION,id());
        event.registerTest(id(),new FunctionGameTestInstance(function,new TestData<>(environment,Identifier.withDefaultNamespace("empty"),200,0,true)));
    }
    /** 在独立空中场地清理旧道路与方块夹具，避免失败残留遮挡射线；验证即时提交、横接停止线、去重、选取及保留路面的强拆。 */
    private static void verify(GameTestHelper helper) {
        var level=helper.getLevel();var player=GameTestPlayers.create(helper);player.setGameMode(GameType.CREATIVE);
        try {
        channels(player);
        var root=helper.absolutePos(new BlockPos(1,2,1)).offset(192,64,192);
        for(int x=-1;x<=2;x++)for(int z=-1;z<=2;z++)level.getChunk((root.getX()>>4)+x,(root.getZ()>>4)+z);
        var isolated=RoadStorage.get(level).graph();
        for(var old:isolated.snapshot().points())isolated.removePoint(old.id(),isolated.revisions(isolated.neighbours(old.id())),p->true);
        for(int x=-4;x<=24;x++)for(int z=-4;z<=24;z++)for(int y=-4;y<=20;y++)level.setBlock(root.offset(x,y,z),Blocks.AIR.defaultBlockState(),2);
        nudges(helper,player,root.offset(10,5,10));
        for(int x=0;x<7;x++)for(int z=0;z<4;z++)level.setBlockAndUpdate(root.offset(x,0,z),Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
        var graph=RoadStorage.get(level).graph();int original=graph.snapshot().points().size();
        click(player,root,.2,.3,"marker");click(player,root,.8,.7,"marker");click(player,root.offset(5,0,0),.2,.3,"marker");
        helper.assertTrue(graph.snapshot().points().size()==original+2,"不同点击位置必须吸附同一个格中心且不重复建点");
        var placed=graph.snapshot().points().get(original);
        helper.assertTrue(placed.position().x()==root.getX()+.5 && placed.position().z()==root.getZ()+.5,"新点必须位于格中心");
        // 模拟此前存档中的偏移点，继续验证兼容候选，不由新放置入口制造同格点。
        graph.addPoint(new RoadVector(root.getX()+.8,root.getY()+.5,root.getZ()+.7),root.asLong());
        helper.assertTrue(level.getBlockState(root).is(Blocks.SMOOTH_STONE_SLAB),"标记点不能替换支撑半砖");
        var a=graph.snapshot().points().get(original);var b=graph.snapshot().points().get(original+1);
        helper.assertTrue(Math.abs(a.position().y()-root.getY()-.5)<1e-6,"点必须位于下半砖实际顶面");
        click(player,root,.2,.3,"white_dashed");click(player,root.offset(5,0,0),.2,.3,"white_dashed");
        var session=ConfigSessions.get(player).road(player);helper.assertTrue(session!=null&&session.road.path.equals(java.util.List.of(b.id())),"第二点提交后成为下一段起点");
        var segment=graph.between(a.id(),b.id());helper.assertTrue(segment!=null,"第二点必须立即生成独立段");
        var c=graph.addPoint(new RoadVector(b.position().x(),b.position().y(),b.position().z()+3),root.offset(5,0,3).asLong());
        click(player,root.offset(5,0,3),.2,.3,"white_dashed");
        var following=graph.between(b.id(),c.id());
        helper.assertTrue(following!=null&&graph.between(a.id(),b.id()).equals(segment),"第三点立即生成后段，已生效前段形状不能变化");
        helper.assertTrue(Math.abs(following.phase()-segment.curve().length())<1e-8,"逐段选点仍须延续同规格虚线相位");
        var beforeFailure=graph.snapshot();click(player,root.offset(5,0,3),.2,.3,"white_dashed");
        helper.assertTrue(graph.snapshot().equals(beforeFailure),"重复末点失败不得改变任何已生效段");
        var request=new ConfigRequest(session.token,UUID.randomUUID(),"abort","{}");
        var response=ConfigNetworking.apply(player,request);helper.assertTrue(response.action().equals("ok"),"取消选择必须成功: "+response.data());
        helper.assertTrue(graph.between(a.id(),b.id()).equals(segment)&&session.road.path.isEmpty(),"取消不回滚已经生效的连接");
        long revision=graph.revision();ConfigNetworking.apply(player,request);
        helper.assertTrue(revision==graph.revision(),"重复网络请求不能重新生成对象");
        var encoded=RoadStorage.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,RoadStorage.get(level)).result().orElseThrow();
        var restored=RoadStorage.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE,encoded).result().orElseThrow();
        helper.assertTrue(restored.graph().snapshot().equals(graph.snapshot()),"真实 NBT Codec 必须保留完整点、控制点和相位");
        var refs=java.util.List.of(a.id(),b.id());
        var arrow=graph.addSymbol(a.id(),b.id(),RoadArrows.Kind.STRAIGHT,RoadArrows.Size.THREE,graph.revisions(refs),p->true);
        click(player,root,.2,.3,"remover");click(player,root.offset(5,0,0),.2,.3,"remover");
        var removal=ConfigSessions.get(player).road(player);long beforeRemoval=graph.revision();
        var ambiguous=ConfigNetworking.apply(player,new ConfigRequest(removal.token,UUID.randomUUID(),"road","{\"op\":\"commit\"}"));
        helper.assertTrue(ambiguous.action().equals("error")&&beforeRemoval==graph.revision(),"重叠段与箭头必须要求明确选择，不能按顺序误拆");
        var selected=ConfigNetworking.apply(player,new ConfigRequest(removal.token,UUID.randomUUID(),"road",
                "{\"op\":\"commit\",\"object\":\""+arrow.id()+"\"}"));
        helper.assertTrue(selected.action().equals("ok")&&graph.snapshot().symbols().isEmpty()&&graph.between(a.id(),b.id())!=null,
                "选定箭头应整体拆除且保留同点对连接段");
        // 瞄准盒上部边角，刻意远离旧 .3 米点选半径，走真实网络业务入口。
        player.setPos(b.position().x()+.45,b.position().y()+2,b.position().z()+.45);player.setXRot(90);
        var hits=RoadPicking.pick(player,graph.snapshot().points());
        helper.assertTrue(hits.size()==1&&hits.get(0).id().equals(b.id()),"完整一米选取盒必须可从边角命中");
        var attack=new ConfigRequest(new UUID(0,0),UUID.randomUUID(),"roadPick","{\"attack\":true}");
        var removed=ConfigNetworking.apply(player,attack);
        helper.assertTrue(removed.action().equals("roadDraft")&&graph.point(b.id())==null&&graph.point(a.id())!=null&&graph.between(a.id(),b.id())==null,"左键强拆仅删除目标点及直接关联段");
        helper.assertTrue(level.getBlockState(root.offset(5,0,0)).is(Blocks.SMOOTH_STONE_SLAB),"强拆必须保留路面");
        long afterAttack=graph.revision();ConfigNetworking.apply(player,attack);
        helper.assertTrue(graph.revision()==afterAttack,"重传左键请求不能重复拆其他点");
        player.setPos(a.position().x()+.4,a.position().y()+2,a.position().z()+.4);
        var overlapping=new ConfigRequest(new UUID(0,0),UUID.randomUUID(),"roadPick","{\"attack\":true}");
        var choices=ConfigNetworking.apply(player,overlapping);
        helper.assertTrue(choices.action().equals("open")&&graph.revision()==afterAttack,"重叠标记必须先展示候选且不误删");
        var choose=new ConfigRequest(choices.session(),UUID.randomUUID(),"road","{\"op\":\"choose\",\"point\":\""+a.id()+"\"}");
        var chosen=ConfigNetworking.apply(player,choose);
        helper.assertTrue(chosen.action().equals("ok")&&graph.point(a.id())==null&&graph.snapshot().points().size()==original+2,"候选选择只强拆指定标记，同格其他点保留");
        helper.assertTrue(level.getBlockState(root).is(Blocks.SMOOTH_STONE_SLAB),"重叠标记强拆也不能挖路面");
        // 原生方块遮挡应先于虚拟立方体命中，不接受穿墙拆点。
        var survivor=graph.snapshot().points().get(original);
        var wall=root.above(2);level.setBlockAndUpdate(wall,Blocks.STONE.defaultBlockState());
        player.setPos(survivor.position().x(),root.getY()+4,survivor.position().z());
        var occluded=ConfigNetworking.apply(player,new ConfigRequest(new UUID(0,0),UUID.randomUUID(),"roadPick","{\"attack\":true}"));
        helper.assertTrue(occluded.action().equals("error")&&graph.point(survivor.id())!=null,"遮挡的标记不能穿墙强拆");
        level.setBlockAndUpdate(wall,Blocks.AIR.defaultBlockState());
        var staleSelection=ConfigSessions.get(player).road(player);
        staleSelection.road.path.add(a.id());
        var refreshed=ConfigNetworking.apply(player,new ConfigRequest(staleSelection.token,UUID.randomUUID(),"refresh","{}"));
        helper.assertTrue(refreshed.action().equals("ok")&&com.google.gson.JsonParser.parseString(refreshed.data()).getAsJsonObject().getAsJsonArray("points").isEmpty(),
                "其他玩家已删除的旧选择不能在刷新中发送 null 点");
        RoadFeatureGameChecks.verify(helper,player,root.offset(0,0,5));
        transverseJoin(helper,player,root.offset(12,8,0));
        player.setGameMode(GameType.ADVENTURE);int count=graph.snapshot().points().size();click(player,root,.5,.5,"marker");
        helper.assertTrue(graph.snapshot().points().size()==count,"无建造权限不能增加点");
        helper.succeed();
        } finally { level.getServer().getPlayerList().remove(player); }
    }
    /** 在隔离平台通过真实工具点选先铺双黄线，再从其末端横接停止线；无需另放重叠点或推拉。
     * helper 断言服务端已保存直线且双黄线未变形；新增点与路面仅属于当前测试世界。
     */
    private static void transverseJoin(GameTestHelper helper,net.minecraft.server.level.ServerPlayer player,BlockPos root) {
        var level=helper.getLevel();var graph=RoadStorage.get(level).graph();
        for(int x=0;x<=5;x++)for(int z=0;z<=5;z++)level.setBlockAndUpdate(root.offset(x,0,z),Blocks.STONE.defaultBlockState());
        var a=root;var b=root.offset(0,0,5);var c=root.offset(5,0,5);
        click(player,a,.5,.5,"marker");click(player,b,.5,.5,"marker");click(player,c,.5,.5,"marker");
        var first=graph.pointsAt(a.asLong()).get(0);var shared=graph.pointsAt(b.asLong()).get(0);var end=graph.pointsAt(c.asLong()).get(0);
        click(player,a,.5,.5,"double_yellow");click(player,b,.5,.5,"double_yellow");
        var yellow=graph.between(first.id(),shared.id());helper.assertTrue(yellow!=null,"双黄线两次点选必须生成");
        click(player,b,.5,.5,"stop_300");click(player,c,.5,.5,"stop_300");
        var stop=graph.between(shared.id(),end.id());
        helper.assertTrue(stop!=null&&stop.curve().isLine()&&stop.style().id().equals("stop_300"),"停止线从双黄线共享端点横接必须保持直线");
        helper.assertTrue(yellow.equals(graph.between(first.id(),shared.id())),"横接停止线不得改变双黄线");
    }
    /** 六个面经真实服务端射线推拉；校验 1/16 格、反向恢复、请求去重、持久化与冒险模式拒绝。 */
    private static void nudges(GameTestHelper helper,net.minecraft.server.level.ServerPlayer player,BlockPos root) {
        var graph=RoadStorage.get(helper.getLevel()).graph();
        var point=graph.addPoint(new RoadVector(root.getX()+.5,root.getY(),root.getZ()+.5),root.below().asLong());
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(RoadItems.ALL.get("marker").get()));
        for(var face:net.minecraft.core.Direction.values()) {
            player.setShiftKeyDown(false);
            var origin=point.position(); double height=player.getEyePosition().y-player.getY();
            player.setPos(origin.x()+face.getStepX()*3,origin.y()+.5+face.getStepY()*3-height,origin.z()+face.getStepZ()*3);
            player.setXRot(face==net.minecraft.core.Direction.UP?90:face==net.minecraft.core.Direction.DOWN?-90:0);
            player.setYRot(switch(face){case NORTH->0;case SOUTH->180;case EAST->90;case WEST->-90;default->0;});
            player.setYHeadRot(player.getYRot());
            player.setShiftKeyDown(false);
            helper.assertTrue(RoadPicking.pick(player,graph.snapshot().points()).stream().anyMatch(p->p.id().equals(point.id())),
                    "六面夹具射线未命中: "+face+" eye="+player.getEyePosition()+" view="+player.getViewVector(1)+" block="+player.pick(5,1,false).getLocation());
            var request=new ConfigRequest(new UUID(0,0),UUID.randomUUID(),"roadPick","{\"attack\":false}");
            var response=ConfigNetworking.apply(player,request);
            helper.assertTrue(response.action().equals("roadDraft"),"六面推移失败: "+face+" "+response.data());
            var expected=origin.add(-face.getStepX()/16.0,-face.getStepY()/16.0,-face.getStepZ()/16.0);
            helper.assertTrue(graph.point(point.id()).position().equals(expected),"必须沿命中面向内移动 1/16 格: "+face);
            long revision=graph.revision(); ConfigNetworking.apply(player,request);
            helper.assertTrue(graph.revision()==revision,"重发推移不能再次移动");
            player.setShiftKeyDown(true);
            var pulled=ConfigNetworking.apply(player,new ConfigRequest(new UUID(0,0),UUID.randomUUID(),"roadPick","{\"attack\":false}"));
            helper.assertTrue(pulled.action().equals("roadDraft")&&graph.point(point.id()).position().equals(origin),"潜行必须反向恢复: "+face);
        }
        var duplicate=graph.addPoint(point.position(),point.support());
        player.setShiftKeyDown(false);double height=player.getEyePosition().y-player.getY();
        player.setPos(point.position().x(),point.position().y()+3-height,point.position().z());player.setXRot(90);
        player.setShiftKeyDown(true);
        var choices=ConfigNetworking.apply(player,new ConfigRequest(new UUID(0,0),UUID.randomUUID(),"roadPick","{\"attack\":false}"));
        helper.assertTrue(choices.action().equals("open"),"旧档重叠标记必须先选择候选");
        player.setShiftKeyDown(false);
        var chosen=ConfigNetworking.apply(player,new ConfigRequest(choices.session(),UUID.randomUUID(),"road",
                "{\"op\":\"choose\",\"point\":\""+point.id()+"\"}"));
        helper.assertTrue(chosen.action().equals("ok")&&graph.point(point.id()).position().equals(point.position().add(0,1.0/16,0)),
                "候选界面释放 Shift 后仍必须保留拉的方向");
        graph.removePoint(duplicate.id(),graph.revisions(graph.neighbours(duplicate.id())),p->true);
        player.setShiftKeyDown(false); player.setGameMode(GameType.ADVENTURE);
        var before=graph.snapshot();ConfigNetworking.apply(player,new ConfigRequest(new UUID(0,0),UUID.randomUUID(),"roadPick","{\"attack\":false}"));
        helper.assertTrue(graph.snapshot().equals(before),"冒险模式不能推拉");player.setGameMode(GameType.CREATIVE);
        graph.removePoint(point.id(),graph.revisions(graph.neighbours(point.id())),p->true);
    }
    /** 仅为 NeoForge 内存测试连接声明已协商通道；Fabric 无该类，沿用其原生测试连接。 */
    private static void channels(net.minecraft.server.level.ServerPlayer player) {
        try {
            var attributes=Class.forName("net.neoforged.neoforge.network.registration.ChannelAttributes");
            var connection=player.connection.getClass().getMethod("getConnection").invoke(player.connection);
            var method=attributes.getMethod("getOrCreateCommonChannels",net.minecraft.network.Connection.class,net.minecraft.network.ConnectionProtocol.class);
            @SuppressWarnings("unchecked") var channels=(java.util.Set<Object>)method.invoke(null,connection,net.minecraft.network.ConnectionProtocol.PLAY);
            channels.add(top.nanhaiblog.slcatcityfacilities.compat.Ids.of(SLCatCityFacilities.MODID,"config_response"));
        }catch(ClassNotFoundException fabric){/* Fabric 不使用 NeoForge 通道协商。 */}
        catch(ReflectiveOperationException failure){throw new AssertionError("Cannot configure test channel",failure);}
    }
    /** 移动真实测试玩家向下瞄准，用服务器射线构造原生 UseOnContext，经过正常工具校验。 */
    private static void click(net.minecraft.server.level.ServerPlayer player,BlockPos support,double x,double z,String tool) {
        player.setPos(support.getX()+x,support.getY()+2,support.getZ()+z);player.setXRot(90);player.setYRot(0);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(RoadItems.ALL.get(tool).get()));
        var hit=(BlockHitResult)player.pick(6,1,false);
        player.getMainHandItem().getItem().useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));
    }
}
