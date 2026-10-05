package top.nanhaiblog.slcatcityfacilities;

import com.google.gson.JsonObject;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import top.nanhaiblog.slcatcityfacilities.barrier.*;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.item.ParkingCardItem;
import top.nanhaiblog.slcatcityfacilities.network.*;
import top.nanhaiblog.slcatcityfacilities.parking.*;
import top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity;
import top.nanhaiblog.slcatcityfacilities.registry.*;

/** 原生物品交互与生产配置协议验证发卡、授权、双手刷卡、防夹和注销。 */
public final class ParkingCardGameChecks {
    /** 测试类不保存跨世界状态。 */
    private ParkingCardGameChecks() {}

    /** 在隔离设施验证发卡与原生刷卡；用刻循环检查双向过杆立即下降、后方等待不续闸及杆下防夹，最后核对注销存档。 */
    public static void run(GameTestHelper helper) {
        var world=helper.getLevel();var pos=helper.absolutePos(new BlockPos(4,12,6));
        var owner=GameTestPlayers.create(helper);owner.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);owner.setNoGravity(true);
        world.setBlock(pos.below(),Blocks.STONE.defaultBlockState(),3);world.setBlock(pos,TrafficBlocks.PARKING_SERVER.get().defaultBlockState(),3);
        TrafficBlocks.PARKING_SERVER.get().setPlacedBy(world,pos,world.getBlockState(pos),owner,ItemStack.EMPTY);
        var server=(ParkingServerEntity)world.getBlockEntity(pos);var lot=server.lot();lot.configure(1,"UTC","test");
        owner.setPos(pos.getX()+.5,pos.getY(),pos.getZ()-1);
        owner.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(TrafficItems.CONFIGURATION_WRENCH.get()));
        var session=ConfigSessions.get(owner).open(owner,pos,server.identity);session.mode="parking";
        var issue=new JsonObject();issue.addProperty("op","card_issue");issue.addProperty("revision",lot.revision);
        helper.assertTrue(!request(owner,session,issue,UUID.randomUUID()).action().equals("ok") && lot.cards.entries.isEmpty(),"无空卡不能凭空发卡");
        var existing=new ItemStack(TrafficItems.PARKING_CARD.get());
        top.nanhaiblog.slcatcityfacilities.item.PlateConfiguratorItem.value(existing,"parkingCard","existing-card");
        owner.getInventory().setItem(1,existing);
        var card=new ItemStack(TrafficItems.PARKING_CARD.get());owner.getInventory().setItem(12,card);
        var spare=new ItemStack(TrafficItems.PARKING_CARD.get());owner.getInventory().setItem(13,spare);
        var originalName=card.getHoverName().getString();
        UUID requestId=UUID.randomUUID();
        helper.assertTrue(request(owner,session,issue,requestId).action().equals("ok"),"副手为空时通过管理协议绑定背包空卡");
        String id=ParkingCardItem.id(card);
        helper.assertTrue(!id.isEmpty() && card.getCount()==1 && lot.cards.entries.size()==1,"只绑定背包中一张实际卡");
        helper.assertTrue(card.getHoverName().getString().equals(originalName),"绑定不改变物品名称或添加 UUID");
        var tooltip=new java.util.ArrayList<net.minecraft.network.chat.Component>();
        ParkingCardItem.appendTooltip(spare,tooltip);
        ParkingCardItem.appendTooltip(new ItemStack(net.minecraft.world.item.Items.STONE),tooltip);
        helper.assertTrue(tooltip.isEmpty(),"空白卡及其他物品不追加绑定提示");
        ParkingCardItem.appendTooltip(card,tooltip);
        helper.assertTrue(tooltip.size()==1 && tooltip.getFirst().equals(net.minecraft.network.chat.Component.translatable("parking.slcatcityfacilities.card_bound")),"悬浮说明仅标注已绑定");
        helper.assertTrue(ParkingCardItem.id(existing).equals("existing-card") && ParkingCardItem.id(spare).isEmpty(),"跳过已有卡且不批量绑定其他空卡");
        request(owner,session,issue,requestId);
        helper.assertTrue(lot.cards.entries.size()==1 && ParkingCardItem.id(card).equals(id),"同请求重发不重复制卡");
        owner.getInventory().setItem(13,ItemStack.EMPTY);
        issue.addProperty("revision",lot.revision);
        helper.assertTrue(request(owner,session,issue,UUID.randomUUID()).action().equals("error") && lot.cards.entries.size()==1,"背包只有绑定卡时拒绝再次发卡");
        var visitor=GameTestPlayers.create(helper);visitor.setNoGravity(true);
        visitor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()-1);visitor.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(TrafficItems.CONFIGURATION_WRENCH.get()));
        visitor.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(TrafficItems.PARKING_CARD.get()));
        var forbidden=ConfigSessions.get(visitor).open(visitor,pos,server.identity);forbidden.mode="parking";issue.addProperty("revision",lot.revision);
        helper.assertTrue(request(visitor,forbidden,issue,UUID.randomUUID()).action().equals("error") && lot.cards.entries.size()==1,"有效会话仍拒绝非经营者制卡");
        var entry=reader(helper,pos.east(3),false);var exit=reader(helper,pos.east(3).south(6),true);
        var gatePos=pos.east(6).south(3);world.setBlock(gatePos,TrafficBlocks.STRAIGHT_BARRIER.get().defaultBlockState(),3);
        var gate=(BarrierEntity)world.getBlockEntity(gatePos);
        for(int i=1;i<=2;i++)world.setBlock(gatePos.above().east(i),TrafficBlocks.BARRIER_ROD.get().defaultBlockState().setValue(FacilityBlock.FACING,Direction.NORTH),3);
        for(var reader:new RecognizerEntity[]{entry,exit}){
            reader.parking.safety=new ParkingRegion(gatePos.east().below(),gatePos.east(2).below(),0,4);
            ParkingLinks.connect(reader,server);ParkingLinks.connect(reader,gate);
        }
        var autoPos=pos.west(3);world.setBlock(autoPos.below(),Blocks.STONE.defaultBlockState(),3);world.setBlock(autoPos,TrafficBlocks.RECOGNIZER.get().defaultBlockState(),3);
        var auto=(RecognizerEntity)world.getBlockEntity(autoPos);boolean refused=false;
        try{ParkingLinks.connect(auto,gate);}catch(IllegalArgumentException expected){refused=true;}
        helper.assertTrue(refused && gate.traffic.readers.size()==2,"同闸不能混接自动识别器");
        entry.selectModel(2);
        var restored=(RecognizerEntity)net.minecraft.world.level.block.entity.BlockEntity.loadStatic(entry.getBlockPos(),entry.getBlockState(),entry.saveWithFullMetadata(world.registryAccess()),world.registryAccess());
        helper.assertTrue(restored.cardReader() && restored.modelIndex()==2 && restored.parking.gate.equals(gatePos),"模型切换与存档保留读卡器类型及连接");
        owner.getInventory().setItem(12,ItemStack.EMPTY);visitor.setItemInHand(InteractionHand.MAIN_HAND,card);visitor.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
        move(visitor,exit);click(visitor,exit.getBlockPos().above(),InteractionHand.MAIN_HAND);
        helper.assertTrue(lot.remaining()==1 && !world.getBlockState(gatePos).getValue(BarrierBlock.OPEN),"无入场卡刷出口拒绝");
        var forged=card.copy();top.nanhaiblog.slcatcityfacilities.item.PlateConfiguratorItem.value(forged,"parkingCard","unregistered-card");
        visitor.setItemInHand(InteractionHand.MAIN_HAND,forged);move(visitor,entry);click(visitor,entry.getBlockPos(),InteractionHand.MAIN_HAND);
        helper.assertTrue(lot.remaining()==1 && entry.parking.plate.isEmpty(),"未登记标签不能开闸且不作为可信卡号同步");
        visitor.setItemInHand(InteractionHand.MAIN_HAND,card);
        move(visitor,entry);click(visitor,entry.getBlockPos(),InteractionHand.MAIN_HAND);
        helper.assertTrue(lot.remaining()==0 && lot.cards.entries.get(id)>=0 && entry.status()==1 && lot.bills.isEmpty(),"转交卡步行刷入口成功且免费占位");
        long entered=lot.cards.entries.get(id);click(visitor,entry.getBlockPos().above(),InteractionHand.MAIN_HAND);
        helper.assertTrue(lot.cards.entries.get(id)==entered && lot.remaining()==0,"上下半部重复刷不重复占位");
        gate.traffic.load(gate.traffic.encode());
        helper.runAfterDelay(60,()->{
            helper.assertTrue(world.getBlockState(gatePos).getValue(BarrierBlock.OPEN),"重载通行锁后持卡者仍在通行区则保持抬杆");
            move(owner,entry);
            visitor.setPos(gatePos.getX()+1.5,gatePos.getY(),gatePos.getZ()+.5);
        });
        helper.runAfterDelay(70,()->{
            helper.assertTrue(world.getBlockState(gatePos).getValue(BarrierBlock.OPEN),"持卡者仍在杆下防夹区时保持抬杆");
            move(visitor,exit);
        });
        helper.runAfterDelay(72,()->{
            helper.assertTrue(!world.getBlockState(gatePos).getValue(BarrierBlock.OPEN)
                    && world.getBlockState(gatePos).getValue(BarrierBlock.STEP)<40,
                    "前人到达对面通行区即开始落杆，原侧后人等待不能续闸");
            gate.traffic.load(gate.traffic.encode());
        });
        helper.runAfterDelay(120,()->{
            helper.assertTrue(world.getBlockState(gatePos).getValue(BarrierBlock.STEP)==0
                    && !world.getBlockState(gatePos).getValue(BarrierBlock.OPEN),"双方仍在红框等待时完成落杆，恢复落杆锁不重新放行");
        });
        helper.runAfterDelay(150,()->{
            helper.assertTrue(!world.getBlockState(gatePos).getValue(BarrierBlock.OPEN) && world.getBlockState(gatePos).getValue(BarrierBlock.STEP)==0,
                    "已过杆但仍在对侧通行区不妨碍落杆");
            visitor.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);visitor.setItemInHand(InteractionHand.OFF_HAND,card);move(visitor,exit);
            click(visitor,exit.getBlockPos().above(),InteractionHand.OFF_HAND);
            helper.assertTrue(lot.remaining()==1 && lot.cards.entries.get(id)==-1,"副手刷出口释放且只释放本卡车位");
            var revoke=new JsonObject();revoke.addProperty("op","card_revoke");revoke.addProperty("card",id);revoke.addProperty("confirmed",true);revoke.addProperty("revision",lot.revision);
            helper.assertTrue(request(owner,session,revoke,UUID.randomUUID()).action().equals("ok") && !lot.cards.entries.containsKey(id),"管理协议注销实际发出的卡");
            click(visitor,exit.getBlockPos(),InteractionHand.OFF_HAND);
            helper.assertTrue(lot.remaining()==1 && !lot.cards.entries.containsKey(id),"注销卡不能重新建记录");
            var encoded=ParkingStorage.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE,ParkingStorage.get(world)).result().orElseThrow();
            var copy=ParkingStorage.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,encoded).result().orElseThrow();
            helper.assertTrue(copy.find(server.archive).cards.entries.isEmpty(),"注销结果通过真实存档 Codec 保留");
        });
        helper.runAfterDelay(210,()->{
            helper.assertTrue(world.getBlockState(gatePos).getValue(BarrierBlock.OPEN),"出口放行后在出口通行区等待仍保持开闸");
            move(visitor,entry);
        });
        helper.runAfterDelay(212,()->helper.assertTrue(!world.getBlockState(gatePos).getValue(BarrierBlock.OPEN),"反向通行到入口红框同样立即落杆"));
        helper.runAfterDelay(260,()->{
            helper.assertTrue(world.getBlockState(gatePos).getValue(BarrierBlock.STEP)==0,"反向通行后完成落杆");
            visitor.discard();owner.discard();
            System.out.println("PASS parking card gameplay: bind, permissions, retry, transferable card, entry/exit, safety, models, revoke, archive");
        });
    }

    /** 建立上下完整读卡器，通行区覆盖玩家刷卡站位，防夹区由调用方指定。 */
    private static RecognizerEntity reader(GameTestHelper helper,BlockPos pos,boolean exit){
        var world=helper.getLevel();world.setBlock(pos.below(),Blocks.STONE.defaultBlockState(),3);world.setBlock(pos,TrafficBlocks.CARD_READER.get().defaultBlockState(),3);
        TrafficBlocks.CARD_READER.get().setPlacedBy(world,pos,world.getBlockState(pos),null,ItemStack.EMPTY);
        var reader=(RecognizerEntity)world.getBlockEntity(pos);reader.parking.exit=exit;
        reader.parking.recognition=new ParkingRegion(pos.north(2).below(),pos.north().below(),0,4);return reader;
    }

    /** 站到设备前方可交互范围，保留步行实体参与原生区域检测。 */
    private static void move(ServerPlayer player,RecognizerEntity reader){var pos=reader.getBlockPos();player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()-1);}

    /** 使用生产五载荷路由与会话缓存，不直接调用发卡或注销业务函数。 */
    private static ConfigResponse request(ServerPlayer player,ConfigSessions.Session session,JsonObject data,UUID id){return ConfigNetworking.apply(player,new ConfigRequest(session.token,id,"parking",data.toString()));}

    /** 原生玩家右键覆盖两种手与上下半方块，不直接调用刷卡处理函数。 */
    private static void click(ServerPlayer player,BlockPos pos,InteractionHand hand){player.gameMode.useItemOn(player,player.level(),player.getItemInHand(hand),hand,new BlockHitResult(Vec3.atCenterOf(pos),Direction.NORTH,pos,false));}
}
