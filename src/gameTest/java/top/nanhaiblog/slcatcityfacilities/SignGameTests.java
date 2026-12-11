package top.nanhaiblog.slcatcityfacilities;

import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.network.*;
import top.nanhaiblog.slcatcityfacilities.registry.*;
import top.nanhaiblog.slcatcityfacilities.roadsign.*;

/** 独立世界验证真实方块实体、拼板、配置权限、修订冲突和原生 NBT 往返。 */
@EventBusSubscriber(modid=SLCatCityFacilities.MODID)
public final class SignGameTests {
    /** 静态测试注册不创建实例。 */
    private SignGameTests(){}
    /** 稳定测试标识供现有过滤任务使用。 */
    private static Identifier id(){return Identifier.fromNamespaceAndPath(SLCatCityFacilities.MODID,"road_signs");}
    /** 注册业务函数，正常发布构建不包含测试源。 */
    @SubscribeEvent public static void registerFunctions(RegisterEvent event){event.register(Registries.TEST_FUNCTION,r->r.register(id(),SignGameTests::verify));}
    /** 空结构在独立测试服务器执行，不打开用户存档。 */
    @SubscribeEvent public static void registerTests(RegisterGameTestsEvent event){var environment=event.registerEnvironment(id());ResourceKey<Consumer<GameTestHelper>> function=ResourceKey.create(Registries.TEST_FUNCTION,id());event.registerTest(id(),new FunctionGameTestInstance(function,new TestData<>(environment,Identifier.withDefaultNamespace("empty"),200,0,true)));}
    /** 覆盖拼板保存与权限、白牌组合和高度，并验证一格杆段、跨格命中、原生贴杆放置、蓝黄实体小牌及出口模板存档。 */
    private static void verify(GameTestHelper helper){
        var level=helper.getLevel();var player=GameTestPlayers.create(helper);player.setGameMode(GameType.CREATIVE);
        try{
            var root=helper.absolutePos(new BlockPos(1,3,1)).offset(192,64,192);level.getChunk(root);level.getChunk(root.west(4));
            for(int x=-5;x<=5;x++)for(int y=0;y<=4;y++)for(int z=-4;z<=4;z++)level.setBlock(root.offset(x,y,z),Blocks.AIR.defaultBlockState(),2);
            player.setPos(root.getX()+.5,root.getY(),root.getZ()-2);player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(TrafficItems.CONFIGURATION_WRENCH.get()));
            var first=place(level,root,"board_blue_top_left");var second=place(level,root.west(),"board_blue_top_center");
            first.scene.getAsJsonArray("layers").add(SignScene.layer("text","跨接缝",450,240,300,80));first.changed();
            SignAssembly.place(second,player);helper.assertTrue(first.assembly.equals(second.assembly)&&first.revision==second.revision,"相容板块共用身份与修订");
            helper.assertTrue(first.scene.get("width").getAsInt()==1024&&first.scene.equals(second.scene),"扩宽画布且所有成员持有相同版面");
            helper.assertTrue(first.scene.getAsJsonArray("layers").get(0).getAsJsonObject().get("width").getAsInt()==300,"扩板不拉伸已有文字");
            var session=ConfigSessions.get(player).open(player,root,first.identity);session.mode="road_sign";
            var data=new com.google.gson.JsonObject();data.addProperty("revision",first.revision);data.addProperty("yaw",15);data.addProperty("pitch",0);data.add("scene",first.scene.deepCopy());
            data.getAsJsonObject("scene").getAsJsonArray("layers").get(0).getAsJsonObject().addProperty("text","保存后");
            var request=new ConfigRequest(session.token,UUID.randomUUID(),"sign",data.toString());var response=ConfigNetworking.apply(player,request);
            helper.assertTrue(response.action().equals("ok"),"合法编辑保存: "+response.data());long revision=first.revision;
            var collision=first.getBlockState().getCollisionShape(level,root).bounds().move(root.getX(),root.getY(),root.getZ());
            var rotated=first.bounds(first.yaw,first.pitch);helper.assertTrue(Math.abs(collision.maxZ-rotated.maxZ)<.0001&&Math.abs(collision.minX-rotated.minX)<.0001,"原生碰撞随安装角更新，不复用未旋转缓存");
            ConfigNetworking.apply(player,request);helper.assertTrue(first.revision==revision,"重复请求不增加修订");
            var stale=ConfigNetworking.apply(player,new ConfigRequest(session.token,UUID.randomUUID(),"sign",data.toString()));helper.assertTrue(stale.action().equals("error")&&second.revision==revision,"旧版本提交不得覆盖新内容");
            var restored=(SignEntity)net.minecraft.world.level.block.entity.BlockEntity.loadStatic(root,first.getBlockState(),first.saveWithFullMetadata(level.registryAccess()),level.registryAccess());
            helper.assertTrue(restored.scene.equals(first.scene)&&restored.assembly.equals(first.assembly)&&restored.yaw==15,"真实 NBT 往返保留内容和安装角度");
            level.setBlock(root,Blocks.AIR.defaultBlockState(),3);helper.assertTrue(second.scene.getAsJsonArray("layers").get(0).getAsJsonObject().get("text").getAsString().equals("保存后"),"拆除原点块不丢剩余成员设计");
            session=ConfigSessions.get(player).open(player,second.getBlockPos(),second.identity);session.mode="road_sign";player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            data.addProperty("revision",second.revision);response=ConfigNetworking.apply(player,new ConfigRequest(session.token,UUID.randomUUID(),"sign",data.toString()));helper.assertTrue(response.action().equals("error")&&second.revision==revision,"放下扳手后禁止继续写入");
            var base=place(level,root.east(3),"base_89_silver");var post=place(level,root.east(3).above(),"post_89_silver");SignAssembly.place(post,player);
            helper.assertTrue(base.assembly.equals(post.assembly)&&Math.abs(post.shiftY)<.0001,"一格底座与一米杆直接接合，不向下越格");
            var extension=place(level,root.east(3).above(2),"post_89_silver");SignAssembly.place(extension,player);
            helper.assertTrue(extension.assembly.equals(base.assembly)&&Math.abs(extension.shiftY-post.shiftY)<.0001,"连续加高保持一米步长且不改变杆径");
            post.shiftY=-.78;
            var savedPost=post.saveWithFullMetadata(level.registryAccess());
            var currentPost=(SignEntity)net.minecraft.world.level.block.entity.BlockEntity.loadStatic(post.getBlockPos(),post.getBlockState(),savedPost,level.registryAccess());helper.assertTrue(currentPost.shiftY==-.78,"新架高产生的合法负偏移不可按旧法兰错误修复");
            var legacyData=com.google.gson.JsonParser.parseString(savedPost.getStringOr("sign","")).getAsJsonObject();legacyData.remove("supportHeight");savedPost.putString("sign",legacyData.toString());
            var oldPost=(SignEntity)net.minecraft.world.level.block.entity.BlockEntity.loadStatic(post.getBlockPos(),post.getBlockState(),savedPost,level.registryAccess());
            helper.assertTrue(oldPost.shiftY==0&&oldPost.identity.equals(post.identity),"旧存档竖杆恢复整格接合并保留身份");post.shiftY=0;
            verifyMounts(helper,player,root.above(6));
            verifyComposition(helper,player,root.south(5).above(4));
            verifyCantilever(helper,player,root.south(10).above(6));
            verifyBoardExtensions(helper,player,root.east(32).above(10));
            verifyAngledBoard(helper,player,root.east(104).above(10));
            SignGantryChecks.verify(helper,player,root.north(32).above(10));
            verifySmallBoards(helper,player,root.south(40).above(10));
            SignMountingChecks.verify(helper,player,root.south(64).above(10));
            helper.succeed();
        }finally{level.getServer().getPlayerList().remove(player);}
    }
    /** 用原生物品贴杆放置蓝黄实体小牌，核对扣物品、相邻大牌不合组、可编辑版面 NBT 与拆除掉落；场地位于专用世界独占区域。 */
    private static void verifySmallBoards(GameTestHelper helper,net.minecraft.server.level.ServerPlayer player,BlockPos root){
        var level=helper.getLevel();int index=0;
        for(String color:new String[]{"blue","yellow"}){
            var pos=root.east(index++*5);level.getChunk(pos);var post=place(level,pos,"post_89_silver");var target=pos.north();String model="board_"+color+"_rectangle";
            player.setGameMode(GameType.SURVIVAL);player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()-3);player.setYRot(0);player.setXRot(0);
            var stack=new ItemStack(SignBlocks.ALL.get(model).get(),2);player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            var click=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),Direction.NORTH,pos,false);stack.useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,click));
            helper.assertTrue(level.getBlockEntity(target) instanceof SignEntity&&stack.getCount()==1,"蓝黄小牌由原生物品放入世界并扣一物品: "+color);var sign=(SignEntity)level.getBlockEntity(target);
            helper.assertTrue(sign.model().equals(model)&&sign.bounds(0,0).getYsize()<.5&&sign.shiftZ>.5,"小牌使用独立型号、半格以内高度并贴合杆体: "+color);
            var tile=place(level,target.west(),"board_blue_middle_center");SignAssembly.place(tile,player);helper.assertTrue(!tile.assembly.equals(sign.assembly),"蓝色小牌不与相邻蓝大牌拼装");
            sign.scene=SignScene.fit(SignScene.template(SignCatalog.read("templates/expressway_exit_number.json")),sign.scene.get("width").getAsDouble(),sign.scene.get("height").getAsDouble());
            var restored=(SignEntity)net.minecraft.world.level.block.entity.BlockEntity.loadStatic(target,sign.getBlockState(),sign.saveWithFullMetadata(level.registryAccess()),level.registryAccess());helper.assertTrue(restored.scene.equals(sign.scene),"带可编辑椭圆的出口模板经实体 NBT 往返保留");
            helper.assertTrue(net.minecraft.world.level.block.Block.getDrops(sign.getBlockState(),level,target,sign).stream().anyMatch(item->item.is(stack.getItem())),"小牌掉落表返回对应物品: "+color);
            player.setGameMode(GameType.CREATIVE);helper.assertTrue(player.gameMode.destroyBlock(target)&&level.getBlockState(target).isAir(),"小牌可通过原生挖掘拆除: "+color);
        }
    }
    /** 三种通用板在四个朝向从正面四边续接，检查无背板拼装、占用拒绝、中心独立放置和横移存档及非法输入。 */
    private static void verifyBoardExtensions(GameTestHelper helper,net.minecraft.server.level.ServerPlayer player,BlockPos root){
        var level=helper.getLevel();int index=0;
        for(String color:new String[]{"blue","green","white"})for(var face:new Direction[]{Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST}){
            var pos=root.east(index++*5);for(var nearby:new BlockPos[]{pos,pos.east(2),pos.west(2),pos.north(2),pos.south(2)})level.getChunk(nearby);String model="board_"+color+"_middle_center";
            var source=place(level,pos,model);level.setBlock(pos,source.getBlockState().setValue(FacilityBlock.FACING,face),2);source=(SignEntity)level.getBlockEntity(pos);var right=face.getCounterClockWise();
            source.shiftX=face.getStepX()*.3+right.getStepX()*.4;source.shiftZ=face.getStepZ()*.3+right.getStepZ()*.4;source.shiftY=.2;
            player.setGameMode(GameType.SURVIVAL);var stack=new ItemStack(SignBlocks.ALL.get(model).get(),16);player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            var targets=new BlockPos[]{pos.relative(face.getCounterClockWise()),pos.relative(face.getClockWise()),pos.below(),pos.above()};
            double[][] clicks={{.05,.5},{.95,.5},{.5,.05},{.5,.95}};
            for(int i=0;i<4;i++){
                var hit=boardRay(helper,player,source,clicks[i][0],clicks[i][1]);int count=stack.getCount();stack.useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,hit));
                helper.assertTrue(level.getBlockEntity(targets[i]) instanceof SignEntity joined&&joined.assembly.equals(source.assembly)&&joined.getBlockState().getValue(FacilityBlock.FACING)==face&&joined.shiftX==source.shiftX&&joined.shiftZ==source.shiftZ&&joined.shiftY==source.shiftY&&stack.getCount()==count-1,"正面四边续板继承完整安装姿态且扣一物品: "+model+" / "+face+" / "+i);
                count=stack.getCount();long revision=source.revision;stack.useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,hit));helper.assertTrue(stack.getCount()==count&&source.revision==revision,"边缘目标占用时不能叠板或扣物品");
            }
            helper.assertTrue(source.scene.get("width").getAsInt()==1536&&source.scene.get("height").getAsInt()==1536,"跨镂空区域形成三格画布边界");
            var center=boardRay(helper,player,source,.5,.5);int count=stack.getCount();stack.useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,center));helper.assertTrue(level.getBlockEntity(pos.relative(face)) instanceof SignEntity separate&&!separate.assembly.equals(source.assembly)&&stack.getCount()==count-1,"正面中心保留原生独立放置，不误扩展牌组");level.setBlock(pos.relative(face),Blocks.AIR.defaultBlockState(),2);
            var before=source.scene.deepCopy();player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(TrafficItems.CONFIGURATION_WRENCH.get()));var session=ConfigSessions.get(player).open(player,pos,source.identity);session.mode="road_sign";
            var data=new com.google.gson.JsonObject();data.addProperty("revision",source.revision);data.addProperty("yaw",source.yaw);data.addProperty("pitch",source.pitch);data.addProperty("shiftU",.9);data.add("scene",before.deepCopy());
            var response=ConfigNetworking.apply(player,new ConfigRequest(session.token,UUID.randomUUID(),"sign",data.toString()));helper.assertTrue(response.action().equals("ok"),"整牌横移协议保存通过: "+response.data());
            for(var member:SignAssembly.members(source,player))helper.assertTrue(Math.abs(member.slide()-.9)<.000001&&member.scene.equals(before),"横移移动所有牌块但不改版面图层");
            var saved=source.saveWithFullMetadata(level.registryAccess());helper.assertTrue(!com.google.gson.JsonParser.parseString(saved.getStringOr("sign","")).getAsJsonObject().has("shiftU"),"横移派生字段不重复保存坐标");var restored=(SignEntity)net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pos,source.getBlockState(),saved,level.registryAccess());helper.assertTrue(Math.abs(restored.slide()-.9)<.000001,"横移沿用原安装坐标经 NBT 往返");
            data.addProperty("revision",source.revision);data.addProperty("shiftU",3);long revision=source.revision;response=ConfigNetworking.apply(player,new ConfigRequest(session.token,UUID.randomUUID(),"sign",data.toString()));helper.assertTrue(response.action().equals("error")&&source.revision==revision&&source.scene.equals(before),"超范围横移拒绝且不部分修改");
        }
    }
    /** 斜放牌面的 AABB 命中先投影回真实牌面：中心仍独立放置，上边缘续接保持整牌偏航和俯仰。 */
    private static void verifyAngledBoard(GameTestHelper helper,net.minecraft.server.level.ServerPlayer player,BlockPos pos){
        var level=helper.getLevel();level.getChunk(pos);var source=place(level,pos,"board_blue_middle_center");source.yaw=30;source.pitch=12;
        player.setGameMode(GameType.CREATIVE);player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SignBlocks.ALL.get(source.model()).get()));
        var hit=boardRay(helper,player,source,.5,.5);player.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,hit));var target=pos.relative(hit.getDirection());helper.assertTrue(level.getBlockEntity(target) instanceof SignEntity separate&&!separate.assembly.equals(source.assembly)&&level.getBlockEntity(pos.above())==null,"斜放牌面中心不会因 AABB 命中位置偏移误续板");level.setBlock(target,Blocks.AIR.defaultBlockState(),2);
        hit=boardRay(helper,player,source,.5,.95);player.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,hit));helper.assertTrue(level.getBlockEntity(pos.above()) instanceof SignEntity joined&&joined.assembly.equals(source.assembly)&&joined.yaw==30&&joined.pitch==12&&joined.origin.equals(source.origin),"斜放牌面上边缘仍在同一旋转平面内续接");
    }
    /** 从实际牌面局部位置发射原生射线，观察点应用完整偏移、偏航及俯仰，不伪造点击包或命中。 */
    private static net.minecraft.world.phys.BlockHitResult boardRay(GameTestHelper helper,net.minecraft.server.level.ServerPlayer player,SignEntity source,double x,double y){
        var face=source.getBlockState().getValue(FacilityBlock.FACING);var pos=source.getBlockPos();var offset=source.offset(source.yaw);double a=Math.toRadians(180-face.toYRot()-source.yaw),p=Math.toRadians(source.pitch),yy=y*Math.cos(p)+.006*Math.sin(p),zz=y*Math.sin(p)-.006*Math.cos(p),nx=-Math.sin(a)*Math.cos(p),ny=Math.sin(p),nz=-Math.cos(a)*Math.cos(p);
        player.setPos(pos.getX()+.5+offset.x+(x-.5)*Math.cos(a)+zz*Math.sin(a)+nx*3,pos.getY()+offset.y+yy+ny*3-player.getEyeHeight(),pos.getZ()+.5+offset.z-(x-.5)*Math.sin(a)+zz*Math.cos(a)+nz*3);float yaw=(float)Math.toDegrees(Math.atan2(nx,-nz));player.setYRot(yaw);player.setYHeadRot(yaw);player.setXRot((float)Math.toDegrees(Math.asin(ny)));
        var hit=(net.minecraft.world.phys.BlockHitResult)player.pick(5,1,false);helper.assertTrue(hit.getBlockPos().equals(pos),"续板射线须命中原牌实际位置: "+source.model()+" / "+face+" / "+x+","+y+" / "+pos+" / "+hit.getBlockPos()+" / "+hit.getType()+" / "+source.bounds(0,0));return hit;
    }
    /** 用实际侧面视线连接上下横杆，随后验证 1/3/8 米架高、接口续接、NBT、回缩及非法高度拒绝，全程无临时支撑方块。 */
    private static void verifyCantilever(GameTestHelper helper,net.minecraft.server.level.ServerPlayer player,BlockPos root){
        var level=helper.getLevel();level.getChunk(root);player.setGameMode(GameType.CREATIVE);player.setPos(root.getX()+.5,root.getY(),root.getZ()-3);player.setYRot(0);
        var base=place(level,root,"base_273_silver");
        for(int i=1;i<=3;i++){
            var support=root.above(i-1);String model=i==3?"cantilever_silver":"post_273_silver";
            var stack=new ItemStack(SignBlocks.ALL.get(model).get());player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            stack.useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(support).add(0,.5,0),Direction.UP,support,false)));
            helper.assertTrue(level.getBlockEntity(root.above(i)) instanceof SignEntity part&&part.model().equals(model)&&part.assembly.equals(base.assembly),"悬臂支架原生向上接合: "+model);
        }
        var corner=root.above(3);var lower=corner.east();
        for(int i=0;i<2;i++){
            var support=corner;var face=Direction.EAST;
            var eye=new net.minecraft.world.phys.Vec3(corner.getX()+3,corner.getY()+(i==0?.2:.8),corner.getZ()+.5);
            player.setPos(eye.x,eye.y-player.getEyeHeight(),eye.z);player.setYRot(90);player.setYHeadRot(90);player.setXRot(0);
            var hit=(net.minecraft.world.phys.BlockHitResult)player.pick(5,1,false);
            helper.assertTrue(hit.getBlockPos().equals(support)&&hit.getDirection()==face,"真实侧面/顶部射线命中原连接件: "+i+" / "+hit.getBlockPos()+" / "+hit.getDirection()+" expected "+support+" / "+face);
            var stack=new ItemStack(SignBlocks.ALL.get("arm_159_silver").get());player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            if(i==0)verifySupportHit(helper,player,hit,corner);
            stack.useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,hit));
            var target=i==0?lower:lower.above();helper.assertTrue(level.getBlockEntity(target) instanceof SignEntity part&&part.assembly.equals(base.assembly),"上下横杆原生放置并加入支架: "+i);
            var part=(SignEntity)level.getBlockEntity(target);helper.assertTrue(part.getBlockState().getValue(FacilityBlock.FACING)==Direction.NORTH&&part.bounds(0,0).deflate(.02,0,.02).minX>=corner.getX()+1.499,"侧放继承架子朝向且延伸到原横杆外侧，不与原横杆重叠: "+i);
        }
        var bottom=(SignEntity)level.getBlockEntity(lower);var top=(SignEntity)level.getBlockEntity(lower.above());
        helper.assertTrue(Math.abs(bottom.bounds(0,0).getCenter().y-corner.getY()-.2)<.0001&&Math.abs(top.bounds(0,0).getCenter().y-corner.getY()-.8)<.0001,"上下横杆分别吸附至连接件的 0.2 米和 0.8 米端点");
        var connector=(SignEntity)level.getBlockEntity(corner);changeFrame(helper,player,connector,3,true);
        helper.assertTrue(Math.abs(top.bounds(0,0).getCenter().y-corner.getY()-2.8)<.0001&&Math.abs(bottom.bounds(0,0).getCenter().y-corner.getY()-.2)<.0001,"调到三米时上横杆整体上移，下横杆不动");
        var restored=(SignEntity)net.minecraft.world.level.block.entity.BlockEntity.loadStatic(corner,connector.getBlockState(),connector.saveWithFullMetadata(level.registryAccess()),level.registryAccess());
        helper.assertTrue(restored.supportHeight==3&&Math.abs(restored.bounds(0,0).maxY-corner.getY()-3)<.0001,"架高、选择和碰撞边界经 NBT 保留");
        var eye=new net.minecraft.world.phys.Vec3(corner.getX()+4,corner.getY()+2.8,corner.getZ()+.5);player.setPos(eye.x,eye.y-player.getEyeHeight(),eye.z);player.setYRot(90);player.setYHeadRot(90);player.setXRot(0);
        var hit=(net.minecraft.world.phys.BlockHitResult)player.pick(5,1,false);helper.assertTrue(hit.getBlockPos().equals(top.getBlockPos()),"实际视线命中升高后的横杆原归属格");
        var stack=new ItemStack(SignBlocks.ALL.get("arm_159_silver").get(),2);player.setGameMode(GameType.SURVIVAL);player.setItemInHand(InteractionHand.MAIN_HAND,stack);var extensionPos=corner.east(2).above(3);
        level.setBlock(extensionPos,Blocks.STONE.defaultBlockState(),2);long before=connector.revision;stack.useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,hit));helper.assertTrue(stack.getCount()==2&&level.getBlockState(extensionPos).is(Blocks.STONE)&&connector.revision==before,"跨格目标被占用时拒绝且不扣物品、不改原组");
        level.setBlock(extensionPos,Blocks.AIR.defaultBlockState(),2);stack.useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,hit));
        helper.assertTrue(level.getBlockEntity(extensionPos) instanceof SignEntity&&stack.getCount()==1,"升高后的端头可直接侧接并准确消耗一个物品，无需背后垫块");var extension=(SignEntity)level.getBlockEntity(extensionPos);
        helper.assertTrue(extension.assembly.equals(base.assembly)&&Math.abs(extension.bounds(0,0).getCenter().y-corner.getY()-2.8)<.0001,"新横杆与升高端头连续且归属同架");
        changeFrame(helper,player,connector,1,true);helper.assertTrue(Math.abs(top.bounds(0,0).getCenter().y-extension.bounds(0,0).getCenter().y)<.0001&&extension.shiftY< -2,"缩回一米时多节上横杆一起回落，允许有界跨格归属偏移");
        changeFrame(helper,player,connector,8,true);helper.assertTrue(Math.abs(extension.bounds(0,0).getCenter().y-corner.getY()-7.8)<.0001,"八米上限下整条上横杆保持连接");
        double highShift=top.shiftY;changeFrame(helper,player,top,1,true);helper.assertTrue(top.shiftY==highShift&&connector.supportHeight==8,"从跨格高位横杆保存未改高度时通过，保留连接件架高和所有位移");
        long revision=connector.revision;double oldShift=extension.shiftY;changeFrame(helper,player,connector,9,false);helper.assertTrue(connector.revision==revision&&extension.shiftY==oldShift&&connector.supportHeight==8,"非法架高不改变成员位置、架高或修订");
        changeFrame(helper,player,connector,3,true);
        player.setGameMode(GameType.CREATIVE);player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SignBlocks.ALL.get("board_blue_middle_center").get()));player.setPos(corner.getX()+1.8,corner.getY()+.2-player.getEyeHeight(),corner.getZ()-3);player.setYRot(0);player.setYHeadRot(0);player.setXRot(0);
        var boardHit=(net.minecraft.world.phys.BlockHitResult)player.pick(5,1,false);helper.assertTrue(boardHit.getBlockPos().equals(lower),"首块大牌从实际下横杆安装");player.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,boardHit));
        var panel=(SignEntity)level.getBlockEntity(lower.north());helper.assertTrue(panel!=null&&Math.abs(connector.bounds(0,0).minZ+.02-(panel.bounds(0,0).maxZ-.02)-.002)<.00001,"贴细横杆的牌面仍在较粗立柱前方，保持两毫米安装间隙");
    }
    /** 跨格适配拒绝伪造点、普通物品、遮挡及远距；整组含未加载成员时真实放置安全失败且不扣物品。 */
    private static void verifySupportHit(GameTestHelper helper,net.minecraft.server.level.ServerPlayer player,net.minecraft.world.phys.BlockHitResult hit,BlockPos corner){
        var hand=InteractionHand.MAIN_HAND;var stack=player.getMainHandItem();var level=helper.getLevel();var eye=player.getEyePosition();
        helper.assertTrue(SignInteractions.valid(player,hand,hit),"合法跨格端头命中通过服务端重新射线校验");
        var source=(SignEntity)level.getBlockEntity(corner);var roster=source.members.deepCopy();int count=stack.getCount();long revision=source.revision;
        source.members.add(new BlockPos(999999,64,999999).asLong());
        try{stack.useOn(new net.minecraft.world.item.context.UseOnContext(player,hand,hit));helper.assertTrue(level.getBlockEntity(corner.east())==null&&stack.getCount()==count&&source.revision==revision,"未加载成员使续接安全拒绝，不放置、不扣物品、不改原组");}
        finally{source.members=roster;}
        var fake=new net.minecraft.world.phys.BlockHitResult(hit.getLocation().add(0,1,0),hit.getDirection(),hit.getBlockPos(),false);helper.assertTrue(!SignInteractions.valid(player,hand,fake),"伪造跨格点击坐标拒绝");
        player.setItemInHand(hand,new ItemStack(Blocks.STONE));helper.assertTrue(!SignInteractions.valid(player,hand,hit),"普通方块不获得标牌跨格专用适配");player.setItemInHand(hand,stack);
        var obstruction=corner.east(2);level.setBlock(obstruction,Blocks.STONE.defaultBlockState(),2);helper.assertTrue(!SignInteractions.valid(player,hand,hit),"实心方块遮挡不能穿透交互");level.setBlock(obstruction,Blocks.AIR.defaultBlockState(),2);
        player.setPos(eye.x+10,eye.y-player.getEyeHeight(),eye.z);helper.assertTrue(!SignInteractions.valid(player,hand,hit),"离开实际触及距离的跨格点击拒绝");player.setPos(eye.x,eye.y-player.getEyeHeight(),eye.z);
    }
    /** 在实际部件旁打开扳手会话并提交界面同款高度字段，断言成功或拒绝，覆盖远离归属格的高位横杆。 */
    private static void changeFrame(GameTestHelper helper,net.minecraft.server.level.ServerPlayer player,SignEntity source,double height,boolean success){
        var center=source.bounds(source.yaw,source.pitch).getCenter();player.setPos(center.x,center.y-player.getEyeHeight(),center.z-2);player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(TrafficItems.CONFIGURATION_WRENCH.get()));
        var session=ConfigSessions.get(player).open(player,source.getBlockPos(),source.identity);session.mode="road_sign";
        var data=new com.google.gson.JsonObject();data.addProperty("revision",source.revision);data.addProperty("yaw",source.yaw);data.addProperty("pitch",source.pitch);data.addProperty("shiftY",source.shiftY);data.addProperty("supportHeight",height);data.add("scene",source.scene.deepCopy());
        var response=ConfigNetworking.apply(player,new ConfigRequest(session.token,UUID.randomUUID(),"sign",data.toString()));helper.assertTrue(response.action().equals(success?"ok":"error"),"架高保存结果: "+height+" / "+response.data());
    }
    /** 白色通用板自动拼接，彩色组合和高度经真实协议保存及 NBT 重载；辅助牌点击杆上半段立即升高。 */
    private static void verifyComposition(GameTestHelper helper,net.minecraft.server.level.ServerPlayer player,BlockPos root){
        var level=helper.getLevel();level.getChunk(root);player.setGameMode(GameType.CREATIVE);player.setPos(root.getX()+.5,root.getY(),root.getZ()-2);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(TrafficItems.CONFIGURATION_WRENCH.get()));
        var first=place(level,root,"board_white_middle_center");var second=place(level,root.west(),"board_white_middle_center");SignAssembly.place(second,player);
        helper.assertTrue(first.assembly.equals(second.assembly)&&first.scene.get("width").getAsInt()==1024,"白色通用板无需边角物品即可自动拼接");
        var draft=new SignDraft(first.scene);draft.insert(SignScene.template(SignCatalog.read("templates/no_stopping.json")));
        draft.add(SignScene.shape("rectangle_outline",200,200,180,100));draft.add(SignScene.shape("dash_vertical",800,256,100,300));
        var session=ConfigSessions.get(player).open(player,root,first.identity);session.mode="road_sign";
        var data=new com.google.gson.JsonObject();data.addProperty("revision",first.revision);data.addProperty("yaw",0);data.addProperty("pitch",0);data.addProperty("shiftY",.45);data.add("scene",draft.scene);
        var response=ConfigNetworking.apply(player,new ConfigRequest(session.token,UUID.randomUUID(),"sign",data.toString()));
        helper.assertTrue(response.action().equals("ok")&&first.shiftY==.45&&second.shiftY==.45&&second.scene.equals(draft.scene),"组合和整组安装高度通过真实保存协议同步");
        var restored=(SignEntity)net.minecraft.world.level.block.entity.BlockEntity.loadStatic(root,first.getBlockState(),first.saveWithFullMetadata(level.registryAccess()),level.registryAccess());
        helper.assertTrue(restored.shiftY==.45&&restored.scene.equals(first.scene),"安装高度与彩色组合经 NBT 重载保留");
        data.addProperty("revision",first.revision);data.addProperty("shiftY",2.1);long revision=first.revision;
        response=ConfigNetworking.apply(player,new ConfigRequest(session.token,UUID.randomUUID(),"sign",data.toString()));
        helper.assertTrue(response.action().equals("error")&&first.shiftY==.45&&second.shiftY==.45&&first.revision==revision,"非法高度不移动任何成员或增加修订");
        for(int i=0;i<2;i++){
            var postPos=root.east(3+i*3);place(level,postPos,"post_89_silver");place(level,postPos.above(),"post_89_silver");
            var target=postPos.north();double hitY=postPos.getY()+(i==0?.2:.85);
            var stack=new ItemStack(SignBlocks.ALL.get("board_auxiliary_rectangle").get(),2);player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            stack.useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(postPos.getX()+.5,hitY,postPos.getZ()+.45),Direction.NORTH,postPos,false)));
            helper.assertTrue(level.getBlockEntity(target) instanceof SignEntity,"辅助牌原生贴杆放置成功");
            var board=(SignEntity)level.getBlockEntity(target);helper.assertTrue(Math.abs(board.bounds(0,0).getCenter().y-hitY)<.0001,"辅助牌中心精确匹配杆的点击高度: "+i);
            double original=board.shiftY;
            stack.useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(postPos.getX()+.5,postPos.getY()+.5,postPos.getZ()+.45),Direction.NORTH,postPos,false)));
            helper.assertTrue(board.shiftY==original,"占用拒绝不能移动已存在的辅助牌");
        }
    }
    /** 用真实物品右键四个杆面；检查贴合、命中归属、遮挡、扣物品及禁止覆盖实心格。 */
    private static void verifyMounts(GameTestHelper helper,net.minecraft.server.level.ServerPlayer player,BlockPos root){
        var level=helper.getLevel();int index=0;
        for(var face:new Direction[]{Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST}){
            var pos=root.east(index++*4);var post=place(level,pos,"post_89_silver");var target=pos.relative(face);
            var standing=pos.relative(face,3);player.setPos(standing.getX()+.5,standing.getY(),standing.getZ()+.5);player.setYRot(face.getOpposite().toYRot());player.setYHeadRot(face.getOpposite().toYRot());player.setXRot(0);
            player.setGameMode(GameType.SURVIVAL);var stack=new ItemStack(SignBlocks.ALL.get("board_mandatory_circle").get(),2);player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            var click=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),face,pos,false);
            stack.useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,click));
            helper.assertTrue(level.getBlockEntity(target) instanceof SignEntity,"右键杆面成功放置牌板: "+face);
            var board=(SignEntity)level.getBlockEntity(target);helper.assertTrue(board.getBlockState().getValue(FacilityBlock.FACING)==face&&stack.getCount()==1,"牌面朝外且只消耗一个物品: "+face);
            var bounds=board.bounds(0,0);var geometry=bounds.deflate(.02,0,.02);var surface=post.bounds(0,0).deflate(.02,0,.02);double gap=face.getAxisDirection()==Direction.AxisDirection.POSITIVE?geometry.min(face.getAxis())-surface.max(face.getAxis()):surface.min(face.getAxis())-geometry.max(face.getAxis());
            helper.assertTrue(Math.abs(gap-.002)<.0001,"牌背贴合杆面: "+face);
            helper.assertTrue(bounds.maxY>surface.maxY+.05,"杆顶藏在牌面内，不露出牌顶: "+face);
            var center=bounds.getCenter();var eye=center.add(face.getStepX()*2,0,face.getStepZ()*2);var end=center.add(-face.getStepX(),0,-face.getStepZ());
            var miss=net.minecraft.world.phys.BlockHitResult.miss(end,face,BlockPos.containing(end));
            var hit=SignPicking.pick(level,eye,end,miss);helper.assertTrue(hit.getBlockPos().equals(target),"贴杆后跨格部分返回牌板归属格: "+face);
            player.setPos(eye.x,center.y-player.getEyeHeight(),eye.z);
            var nativeHit=player.pick(4,1,false);
            helper.assertTrue(nativeHit instanceof net.minecraft.world.phys.BlockHitResult picked&&picked.getBlockPos().equals(target),"原生视线已接入标牌射线: "+face+" / "+nativeHit+" / "+player.getViewVector(1));
            var blocker=pos.relative(face,2);level.setBlock(blocker,Blocks.STONE.defaultBlockState(),3);
            helper.assertTrue(player.pick(4,1,false) instanceof net.minecraft.world.phys.BlockHitResult picked&&picked.getBlockPos().equals(blocker),"实心方块遮挡标牌: "+face);
            level.setBlock(blocker,Blocks.AIR.defaultBlockState(),3);
            level.setBlock(target,Blocks.STONE.defaultBlockState(),3);int count=stack.getCount();stack.useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,click));
            helper.assertTrue(level.getBlockState(target).is(Blocks.STONE)&&stack.getCount()==count,"占用格不覆盖也不扣物品: "+face);
            // 复现旧存档中向下吸附的杆段，下半截依然必须指向真正的杆格。
            post.shiftY=-.78;var bottom=net.minecraft.world.phys.Vec3.atCenterOf(pos).add(0,-.6,0);eye=bottom.add(face.getStepX()*2,0,face.getStepZ()*2);end=bottom;
            hit=SignPicking.pick(level,eye,end,net.minecraft.world.phys.BlockHitResult.miss(end,face,BlockPos.containing(end)));
            helper.assertTrue(hit.getBlockPos().equals(pos),"旧杆下半截可选中真实归属格: "+face);
            helper.assertTrue(player.gameMode.destroyBlock(hit.getBlockPos())&&level.getBlockState(pos).isAir(),"命中下半截后原生拆除真实杆体: "+face);
        }
        player.setGameMode(GameType.CREATIVE);
        var pole=root.south(5);level.setBlock(pole,TrafficBlocks.POLE_SEGMENT.get().defaultBlockState(),3);
        player.setPos(pole.getX()+.5,pole.getY(),pole.getZ()-3);player.setYRot(0);
        var stack=new ItemStack(SignBlocks.ALL.get("board_blue_top_center").get());player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var click=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pole),Direction.NORTH,pole,false);
        stack.useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,click));
        var mounted=(SignEntity)level.getBlockEntity(pole.north());helper.assertTrue(mounted!=null&&mounted.shiftZ>.5,"牌板也能贴合原红绿灯杆");
        var tile=place(level,pole.north().west(),"board_blue_top_center");SignAssembly.place(tile,player);
        helper.assertTrue(tile.assembly.equals(mounted.assembly)&&tile.shiftZ==mounted.shiftZ,"扩板继承贴杆偏移，保持同一平面");
        var freePos=pole.east(5);place(level,freePos,"post_89_silver");player.setShiftKeyDown(true);
        stack=new ItemStack(SignBlocks.ALL.get("board_mandatory_circle").get());player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        click=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(freePos),Direction.NORTH,freePos,false);
        stack.useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,click));player.setShiftKeyDown(false);
        helper.assertTrue(level.getBlockEntity(freePos.north()) instanceof SignEntity free&&free.shiftX==0&&free.shiftY==0&&free.shiftZ==0,"潜行保留自由放置");
    }
    /** 使用真实注册方块和实体，场地由测试独占。 */
    private static SignEntity place(net.minecraft.server.level.ServerLevel level,BlockPos pos,String model){var block=SignBlocks.ALL.get(model).get();level.setBlock(pos,block.defaultBlockState().setValue(FacilityBlock.FACING,Direction.NORTH),3);return (SignEntity)level.getBlockEntity(pos);}
}
