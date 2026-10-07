package top.nanhaiblog.slcatcityfacilities;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.phys.BlockHitResult;
import top.nanhaiblog.slcatcityfacilities.network.*;
import top.nanhaiblog.slcatcityfacilities.registry.*;
import top.nanhaiblog.slcatcityfacilities.roadmarking.*;

/** 道路剩余功能真实服务端回归；复用原玩家和测试世界，不增加独立测试框架。 */
final class RoadFeatureGameChecks {
    /** 固定夹具无业务状态。 */
    private RoadFeatureGameChecks() {}
    /** 验证原生楼梯、半砖替换、桥面缺口，实际插点、扳手编辑、V 型轴引用和 NBT 持久化。 */
    static void verify(GameTestHelper helper,ServerPlayer player,BlockPos root) {
        var level=helper.getLevel(); var graph=RoadStorage.get(level).graph();
        packets(helper,player,root);
        stairs(helper,root.offset(0,0,10));
        var original=new HashSet<>(graph.snapshot().points().stream().map(RoadGraph.Point::id).toList());
        for(int x=0;x<14;x++)for(int z=0;z<10;z++)level.setBlockAndUpdate(root.offset(x,0,z),Blocks.STONE.defaultBlockState());
        var sample=new RoadVector(root.getX()+.25,root.getY()+.5,root.getZ()+.25);
        level.setBlockAndUpdate(root,Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
        helper.assertTrue(Math.abs(RoadGround.height(level,sample)-root.getY()-.5)<1e-8,"下半砖顶面须使用原生碰撞");
        level.setBlockAndUpdate(root,Blocks.STONE.defaultBlockState());
        helper.assertTrue(Math.abs(RoadGround.height(level,sample)-root.getY()-1)<1e-8,"同支撑整砖替换须升半格");
        level.setBlockAndUpdate(root,Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.EAST));
        var west=new RoadVector(root.getX()+.25,root.getY()+.75,root.getZ()+.25);
        var east=new RoadVector(root.getX()+.75,root.getY()+.75,root.getZ()+.25);
        helper.assertTrue(Math.abs(RoadGround.height(level,west)-RoadGround.height(level,east))==.5,"真实楼梯两踏面须相差半格");
        var stripe=List.of(west.add(-.25,0,0),east.add(.25,0,0),east.add(.25,0,.15),west.add(-.25,0,.15));
        var mapped=RoadSurface.map(stripe,p->RoadGround.height(level,p));
        helper.assertTrue(mapped.stream().anyMatch(f->f.vertices().stream().mapToDouble(RoadVector::y).max().orElseThrow()
                -f.vertices().stream().mapToDouble(RoadVector::y).min().orElseThrow()>.49),"真实楼梯须生成独立立面网格");
        level.setBlockAndUpdate(root,Blocks.AIR.defaultBlockState());level.setBlockAndUpdate(root.below(2),Blocks.STONE.defaultBlockState());
        helper.assertTrue(Double.isNaN(RoadGround.height(level,sample)),"桥面缺口不能落到低层道路");
        level.setBlockAndUpdate(root,Blocks.STONE.defaultBlockState());
        var a=point(graph,root.offset(1,0,2));var b=point(graph,root.offset(7,0,2));var ids=List.of(a.id(),b.id());
        graph.connect(ids,RoadStyles.ALL.get("white_solid"),graph.revisions(ids),p->true);
        var old=graph.between(a.id(),b.id());
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(RoadItems.ALL.get("marker").get()));player.setShiftKeyDown(true);
        aim(player,a.position().lerp(b.position(),.5));var hit=(BlockHitResult)player.pick(6,1,false);
        player.getMainHandItem().getItem().useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));player.setShiftKeyDown(false);
        helper.assertTrue(graph.between(a.id(),b.id())==null&&graph.snapshot().segments().stream().filter(s->s.id().equals(old.id())).count()==1,"潜行路面点击必须精确拆分原段");
        var inserted=graph.snapshot().points().stream().filter(p->!original.contains(p.id())&&!p.id().equals(a.id())&&!p.id().equals(b.id())).findFirst().orElseThrow();
        var left=graph.between(a.id(),inserted.id());
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(TrafficItems.CONFIGURATION_WRENCH.get()));
        aim(player,a.position());var first=ConfigNetworking.apply(player,new ConfigRequest(new UUID(0,0),UUID.randomUUID(),"roadPick","{\"attack\":false}"));
        aim(player,inserted.position());var second=ConfigNetworking.apply(player,new ConfigRequest(new UUID(0,0),UUID.randomUUID(),"roadPick","{\"attack\":false}"));
        helper.assertTrue(first.action().equals("roadDraft")&&second.action().equals("open"),"扳手点对选择须打开明确对象列表");
        var session=ConfigSessions.get(player).road(player);
        var object=ConfigNetworking.apply(player,new ConfigRequest(session.token,UUID.randomUUID(),"road","{\"op\":\"object\",\"object\":\""+left.id()+"\"}"));
        helper.assertTrue(object.action().equals("ok"),"扳手必须选择已验证点对的实际对象");
        var styled=ConfigNetworking.apply(player,new ConfigRequest(session.token,UUID.randomUUID(),"road","{\"op\":\"style\",\"width\":200,\"dash\":0,\"gap\":0}"));
        helper.assertTrue(styled.action().equals("ok")&&graph.segment(left.id()).style().bands().get(0).width()==150,"参数预览不能提前写入对象");
        var committed=ConfigNetworking.apply(player,new ConfigRequest(session.token,UUID.randomUUID(),"road","{\"op\":\"commit\"}"));
        helper.assertTrue(committed.action().equals("ok")&&graph.segment(left.id()).style().bands().get(0).width()==200
                &&graph.segment(left.id()).curve().equals(left.curve()),"确认参数须改线宽且保留原曲线");
        var c=point(graph,root.offset(1,0,5));var d=point(graph,root.offset(7,0,5));var axisA=point(graph,root.offset(3,0,3));var axisB=point(graph,root.offset(3,0,4));
        var refs=List.of(a.id(),b.id(),d.id(),c.id(),axisA.id(),axisB.id());
        var region=graph.addRegion(RoadRegion.Kind.V_HATCH_WHITE,refs,graph.revisions(refs),p->true);
        helper.assertTrue(region.axis().equals(List.of(axisA.id(),axisB.id()))&&!RoadRegionGeometry.build(region,graph).isEmpty(),"V 型导流须按独立轴点展开并引用它们");
        contour(helper,player,graph,region,a,b,c);
        catalog(helper,player,graph,a,b);
        var encoded=RoadStorage.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,RoadStorage.get(level)).result().orElseThrow();
        var restored=RoadStorage.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE,encoded).result().orElseThrow();
        helper.assertTrue(restored.graph().snapshot().equals(graph.snapshot()),"区域参数的字节布尔及轴引用须通过真实 NBT 往返");
        graph.removePoint(axisA.id(),graph.revisions(graph.neighbours(axisA.id())),p->true);
        helper.assertTrue(graph.snapshot().regions().stream().noneMatch(r->r.id().equals(region.id()))&&graph.point(c.id())!=null,"强拆方向点应删除引用区域并保留轮廓点");
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(RoadItems.ALL.get("region_parking_open").get()));
        for(var selected:List.of(a,b,c)) {
            aim(player,selected.position());var pick=ConfigNetworking.apply(player,new ConfigRequest(new UUID(0,0),UUID.randomUUID(),"roadPick","{\"attack\":false}"));
            helper.assertTrue(pick.action().equals("roadDraft"),"车位三点应由实际工具和射线记录: "+pick.data());
        }
        var parkingSession=ConfigSessions.get(player).road(player);
        var configured=ConfigNetworking.apply(player,new ConfigRequest(parkingSession.token,UUID.randomUUID(),"road","{\"op\":\"parking\",\"parking\":{\"width\":2500,\"length\":5000,\"angle\":90,\"count\":3}}"));
        helper.assertTrue(configured.action().equals("ok"),"成排车位预览参数必须通过服务端校验");
        var parked=ConfigNetworking.apply(player,new ConfigRequest(parkingSession.token,UUID.randomUUID(),"road","{\"op\":\"commit\"}"));
        helper.assertTrue(parked.action().equals("ok")&&graph.snapshot().regions().stream().filter(r->r.kind().parking()).count()==3,"实际连接器须原子生成三格独立车位: "+parked.data());
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(RoadItems.ALL.get("text_stop").get()));
        for(var selected:List.of(a,b)) {
            aim(player,selected.position());var pick=ConfigNetworking.apply(player,new ConfigRequest(new UUID(0,0),UUID.randomUUID(),"roadPick","{\"attack\":false}"));
            helper.assertTrue(pick.action().equals("roadDraft"),"文字两点须经过实际射线和主手验证");
        }
        var textSession=ConfigSessions.get(player).road(player);
        var written=ConfigNetworking.apply(player,new ConfigRequest(textSession.token,UUID.randomUUID(),"road","{\"op\":\"commit\"}"));
        helper.assertTrue(written.action().equals("ok")&&graph.snapshot().texts().size()==1&&graph.snapshot().texts().get(0).content().equals("停"),"实际停字物品应保存独立文字对象");
        var withText=RoadStorage.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,RoadStorage.get(level)).result().orElseThrow();
        helper.assertTrue(RoadStorage.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE,withText).result().orElseThrow().graph().snapshot().equals(graph.snapshot()),"文字及车位实际 NBT 往返必须保留布局、字串和字体");
        var binding=root.offset(9,0,0);var bound=point(graph,binding);
        graph.movePoint(bound.id(),bound.position().add(0,1.0/16,0),binding.asLong(),graph.revisions(graph.neighbours(bound.id())),p->true);
        var manual=graph.point(bound.id()).display();
        level.setBlockAndUpdate(binding,Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
        helper.assertTrue(Math.abs(graph.point(bound.id()).display().y()-manual.y()+.5)<1e-8&&graph.point(bound.id()).offsetY()==1.0/16,
                "原生整砖替换下半砖须让标记降低半格并保留手动高度偏移");
        level.setBlockAndUpdate(binding,Blocks.AIR.defaultBlockState());level.setBlockAndUpdate(binding.below(2),Blocks.STONE.defaultBlockState());
        helper.assertTrue(Double.isNaN(RoadGround.height(level,graph.point(bound.id()).position()))&&graph.point(bound.id()).surfaceHeight()==binding.getY()+.5,
                "挖空须保留最后真实高度，不重新依附桥下道路");
        var gapArchive=RoadStorage.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,RoadStorage.get(level)).result().orElseThrow();
        helper.assertTrue(RoadStorage.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE,gapArchive).result().orElseThrow().graph().point(bound.id()).equals(graph.point(bound.id())),
                "缺口中的依附高度与手动偏移必须持久化");
        level.setBlockAndUpdate(binding,Blocks.STONE.defaultBlockState());
        helper.assertTrue(graph.point(bound.id()).display().equals(manual),"同层补回整砖须恢复标记高度及手动偏移");
        long beforeColor=graph.revision();level.setBlockAndUpdate(binding,Blocks.GRAY_CONCRETE.defaultBlockState());
        helper.assertTrue(graph.revision()==beforeColor,"同高度换材质无需重写业务对象修订");
        for(var point:graph.snapshot().points())if(!original.contains(point.id()))graph.removePoint(point.id(),graph.revisions(graph.neighbours(point.id())),p->true);
    }
    /** 真实编辑快照的最大平滑轮廓仍须完整落在 24 KiB；缺失必需字段不得被当作零值存档。 */
    private static void packets(GameTestHelper helper,ServerPlayer player,BlockPos root) {
        var graph=new RoadGraph();var refs=new ArrayList<UUID>();
        for(int i=0;i<128;i++){double angle=i*Math.PI/64;refs.add(graph.addPoint(new RoadVector(root.getX()+Math.cos(angle)*5,root.getY()+1,root.getZ()+Math.sin(angle)*5),root.asLong()).id());}
        var region=graph.addRegion(RoadRegion.Kind.HATCH_WHITE,refs,graph.revisions(refs),p->true);
        graph.editRegion(region.id(),refs,List.of(),region.parameters(),Set.copyOf(refs),graph.revisions(refs),p->true);
        var session=new ConfigSessions.Session(player,root,"road",0);session.road=new RoadDraft("editor");session.road.path.addAll(refs.subList(0,2));
        session.road.object=region.id();session.road.contour=refs;session.road.smooth=Set.copyOf(refs);session.road.regionParameters=region.parameters();
        try {
            var snapshot=RoadNetworking.class.getDeclaredMethod("snapshot",ConfigSessions.Session.class,RoadGraph.class);snapshot.setAccessible(true);
            String encoded=(String)snapshot.invoke(null,session,graph);
            helper.assertTrue(encoded.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=24*1024,"128 点平滑编辑必须完整编码而非截断");
            var data=com.google.gson.JsonParser.parseString(encoded).getAsJsonObject();
            helper.assertTrue(RoadWireCodec.points(data.get("objectPointsPacked").getAsString()).size()==128,"最大轮廓必须保留所有真实坐标");
            var broken=RoadGraphCodec.encode(graph);broken.getAsJsonArray("points").get(0).getAsJsonObject().remove("support");
            boolean rejected=false;try{RoadGraphCodec.decode(broken);}catch(IllegalArgumentException invalid){rejected=true;}helper.assertTrue(rejected,"缺失支撑字段必须拒绝");
        }catch(ReflectiveOperationException failure){throw new AssertionError("Native road snapshot failed",failure);}
    }
    /** 通过真实扳手、射线和请求完成圆滑、移出及再次插入，取消与预览不提前修改区域。 */
    private static void contour(GameTestHelper helper,ServerPlayer player,RoadGraph graph,RoadRegion region,RoadGraph.Point a,RoadGraph.Point b,RoadGraph.Point c) {
        var session=edit(helper,player,a,b,region.id());long revision=graph.revision();
        var smooth=ConfigNetworking.apply(player,new ConfigRequest(session.token,UUID.randomUUID(),"road","{\"op\":\"contour\",\"index\":0,\"change\":\"smooth\"}"));
        var remove=ConfigNetworking.apply(player,new ConfigRequest(session.token,UUID.randomUUID(),"road","{\"op\":\"contour\",\"index\":3,\"change\":\"remove\"}"));
        helper.assertTrue(smooth.action().equals("ok")&&remove.action().equals("ok")&&graph.revision()==revision,"轮廓参数必须只改草稿");
        var committed=ConfigNetworking.apply(player,new ConfigRequest(session.token,UUID.randomUUID(),"road","{\"op\":\"commit\"}"));
        var changed=graph.snapshot().regions().stream().filter(r->r.id().equals(region.id())).findFirst().orElseThrow();
        helper.assertTrue(committed.action().equals("ok")&&changed.smooth().contains(a.id())&&changed.points().size()==3&&graph.point(c.id())!=null,"确认轮廓移出须保留世界点及圆滑数据");
        session=edit(helper,player,a,b,region.id());
        var insertion=ConfigNetworking.apply(player,new ConfigRequest(session.token,UUID.randomUUID(),"road","{\"op\":\"contour_pick\",\"index\":2}"));
        aim(player,c.position());var picked=ConfigNetworking.apply(player,new ConfigRequest(new UUID(0,0),UUID.randomUUID(),"roadPick","{\"attack\":false}"));
        var inserted=ConfigNetworking.apply(player,new ConfigRequest(session.token,UUID.randomUUID(),"road","{\"op\":\"commit\"}"));
        helper.assertTrue(insertion.action().equals("ok")&&picked.action().equals("open")&&inserted.action().equals("ok")&&graph.snapshot().regions().stream().filter(r->r.id().equals(region.id())).findFirst().orElseThrow().points().contains(c.id()),"轮廓新增引用必须由真实世界点选确认");
    }
    /** 新图形实际工具生成与拆除沿用明确对象选择，重复放置整组提交后生成五个独立小三角。 */
    private static void catalog(GameTestHelper helper,ServerPlayer player,RoadGraph graph,RoadGraph.Point a,RoadGraph.Point b) {
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(RoadItems.ALL.get("graphic_bicycle").get()));
        for(var point:List.of(a,b)){aim(player,point.position());ConfigNetworking.apply(player,new ConfigRequest(new UUID(0,0),UUID.randomUUID(),"roadPick","{\"attack\":false}"));}
        var session=ConfigSessions.get(player).road(player);var created=ConfigNetworking.apply(player,new ConfigRequest(session.token,UUID.randomUUID(),"road","{\"op\":\"commit\"}"));
        var bicycle=graph.snapshot().symbols().stream().filter(s->s.graphic()==RoadGraphics.Kind.BICYCLE).findFirst().orElseThrow();
        helper.assertTrue(created.action().equals("ok")&&!bicycle.paints(graph).isEmpty(),"独立自行车工具必须产生有孔实画图案");
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(RoadItems.ALL.get("remover").get()));
        for(var point:List.of(a,b)){aim(player,point.position());ConfigNetworking.apply(player,new ConfigRequest(new UUID(0,0),UUID.randomUUID(),"roadPick","{\"attack\":false}"));}
        session=ConfigSessions.get(player).road(player);var removed=ConfigNetworking.apply(player,new ConfigRequest(session.token,UUID.randomUUID(),"road","{\"op\":\"commit\",\"object\":\""+bicycle.id()+"\"}"));
        helper.assertTrue(removed.action().equals("ok")&&graph.snapshot().symbols().stream().noneMatch(s->s.id().equals(bicycle.id()))&&graph.point(a.id())!=null,"图形拆除不能误走区域分派或删除公共点");
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(RoadItems.ALL.get("repeat_small_bump").get()));
        for(var point:List.of(a,b)){aim(player,point.position());ConfigNetworking.apply(player,new ConfigRequest(new UUID(0,0),UUID.randomUUID(),"roadPick","{\"attack\":false}"));}
        session=ConfigSessions.get(player).road(player);var repeated=ConfigNetworking.apply(player,new ConfigRequest(session.token,UUID.randomUUID(),"road","{\"op\":\"commit\"}"));
        helper.assertTrue(repeated.action().equals("ok")&&graph.snapshot().symbols().stream().filter(s->s.graphic()==RoadGraphics.Kind.BUMP_SMALL).count()==5,"重复物品须真实生成五个独立对象: "+repeated.data());
    }
    /** 通过实际扳手选中已验证点对内的给定对象；测试仍经过原请求与会话修订边界。 */
    private static ConfigSessions.Session edit(GameTestHelper helper,ServerPlayer player,RoadGraph.Point a,RoadGraph.Point b,UUID object) {
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(TrafficItems.CONFIGURATION_WRENCH.get()));
        for(var point:List.of(a,b)){aim(player,point.position());ConfigNetworking.apply(player,new ConfigRequest(new UUID(0,0),UUID.randomUUID(),"roadPick","{\"attack\":false}"));}
        var session=ConfigSessions.get(player).road(player);var result=ConfigNetworking.apply(player,new ConfigRequest(session.token,UUID.randomUUID(),"road","{\"op\":\"object\",\"object\":\""+object+"\"}"));
        helper.assertTrue(result.action().equals("ok"),"扳手必须选中实际引用对象: "+result.data());return session;
    }
    /** 八级楼梯及平台逐级包覆，四朝向内外角读取原生碰撞；两端未加载仍须保留道路层和桥缺口。 */
    private static void stairs(GameTestHelper helper,BlockPos root) {
        var level=helper.getLevel();
        for(int i=0;i<8;i++)level.setBlock(root.offset(i,i,0),Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.EAST),2);
        var a=new RoadVector(root.getX(),root.getY()+.5,root.getZ()+.2);var b=a.add(8,8,0);
        var faces=RoadSurface.map(List.of(a,b,b.add(0,0,.2),a.add(0,0,.2)),p->RoadGround.height(level,p));
        long treads=faces.stream().filter(f->f.vertices().stream().mapToDouble(RoadVector::y).max().orElseThrow()-f.vertices().stream().mapToDouble(RoadVector::y).min().orElseThrow()<1e-8).count();
        helper.assertTrue(treads==16,"八级连续阶梯必须有全部十六个踏面，不受总高差半格限制: "+treads);
        for(var facing:List.of(Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST))for(var shape:net.minecraft.world.level.block.state.properties.StairsShape.values()) {
            var state=Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,facing).setValue(StairBlock.SHAPE,shape);
            level.setBlock(root,state,2);
            for(double x:new double[]{.25,.75})for(double z:new double[]{.25,.75}) {
                var reference=new RoadVector(root.getX()+x,root.getY()+.75,root.getZ()+z);
                double expected=RoadGround.top(state,level,root,reference);
                helper.assertTrue(Math.abs(expected-RoadGround.height(level,reference))<1e-8,"原生内外角楼梯列采样必须正确: "+facing+"/"+shape);
            }
        }
        for(int i=0;i<8;i++)level.setBlock(root.offset(i,i,0),Blocks.AIR.defaultBlockState(),2);
        for(int i=0;i<8;i++)level.setBlock(root.offset(i,i,0),Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.EAST),2);
        for(int i=8;i<13;i++)level.setBlock(root.offset(i,8,0),Blocks.SMOOTH_STONE_SLAB.defaultBlockState(),2);
        var start=new RoadVector(root.getX(),root.getY()+.5,root.getZ()+.2);var end=new RoadVector(root.getX()+13,root.getY()+8.5,root.getZ()+.2);
        var follow=RoadGround.follow(level,List.of(start,end.add(-.25,0,0)),p->{});
        var landing=RoadSurface.map(List.of(start,end,end.add(0,0,.2),start.add(0,0,.2)),follow,(upper,lower)->RoadGround.canWrap(level,upper,lower));
        helper.assertTrue(landing.stream().filter(f->f.vertices().stream().mapToDouble(RoadVector::y).max().orElseThrow()-f.vertices().stream().mapToDouble(RoadVector::y).min().orElseThrow()<1e-8).count()==26,
                "楼梯接平台必须通过局部连续面追踪保留全部踏面，不能只依赖两点线性高度");
        var bridge=root.offset(0,11,2);level.setBlock(bridge,Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE,net.minecraft.world.level.block.state.properties.SlabType.TOP),2);
        level.setBlock(bridge.below(),Blocks.STONE.defaultBlockState(),2);level.setBlock(bridge.east().below(),Blocks.STONE.defaultBlockState(),2);
        var anchor=new RoadVector(bridge.getX()+.25,bridge.getY()+1,bridge.getZ()+.25);var bridgeFollow=RoadGround.follow(level,List.of(anchor),p->{});
        helper.assertTrue(Double.isNaN(bridgeFollow.applyAsDouble(anchor.add(1,0,0))),"顶部半砖桥面缺口不能沿一米高度差跳到桥下道路");
        helper.assertTrue(!RoadGround.canWrap(level,anchor,bridge.getY()),"悬空半砖的空气区间不能生成涂料立面");
        level.setBlock(bridge,Blocks.AIR.defaultBlockState(),2);level.setBlock(bridge.below(),Blocks.AIR.defaultBlockState(),2);level.setBlock(bridge.east().below(),Blocks.AIR.defaultBlockState(),2);
        var probe=root.offset(0,0,2);var states=new ArrayList<net.minecraft.world.level.block.state.BlockState>();
        for(int y=0;y<10;y++){states.add(level.getBlockState(probe.above(y)));level.setBlock(probe.above(y),Blocks.AIR.defaultBlockState(),2);}
        level.setBlock(probe.above(3),Blocks.SMOOTH_STONE_SLAB.defaultBlockState(),2);
        var unloadedRefs=List.of(new RoadVector(probe.getX()-5000,probe.getY()+.5,probe.getZ()+.25),new RoadVector(probe.getX()+5000,probe.getY()+8.5,probe.getZ()+.25));
        var unloaded=RoadGround.follow(level,unloadedRefs,p->{});
        helper.assertTrue(Double.isNaN(unloaded.applyAsDouble(new RoadVector(probe.getX()+.25,probe.getY()+6.5,probe.getZ()+.25))),"两端未加载且高度不同，桥面缺口仍不能投射到唯一桥下表面");
        var flatRefs=unloadedRefs.stream().map(p->new RoadVector(p.x(),probe.getY()+3.5,p.z())).toList();
        helper.assertTrue(Math.abs(RoadGround.follow(level,flatRefs,p->{}).applyAsDouble(new RoadVector(probe.getX()+.25,probe.getY()+3.5,probe.getZ()+.25))-probe.getY()-3.5)<1e-8,"两端未加载的同层平路中段仍须可见");
        for(int y=0;y<10;y++)level.setBlock(probe.above(y),states.get(y),2);
        for(int i=0;i<8;i++)level.setBlock(root.offset(i,i,0),Blocks.AIR.defaultBlockState(),2);for(int i=8;i<13;i++)level.setBlock(root.offset(i,8,0),Blocks.AIR.defaultBlockState(),2);
    }
    /** 生成既有整砖实际顶面的点，供网络编辑回归使用。 */
    private static RoadGraph.Point point(RoadGraph graph,BlockPos support) {return graph.addPoint(new RoadVector(support.getX()+.5,support.getY()+1,support.getZ()+.5),support.asLong());}
    /** 设置真实玩家身体及头部朝向，之后仍使用原生射线求目标而不向服务器代报点。 */
    private static void aim(ServerPlayer player,RoadVector point) {player.setPos(point.x(),point.y()+2,point.z());player.setXRot(90);player.setYRot(0);player.setYHeadRot(0);}
}
