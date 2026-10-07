package top.nanhaiblog.slcatcityfacilities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import top.nanhaiblog.slcatcityfacilities.parking.*;
import top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks;

/** 真实服务端交互验证收费、权限、库存和公开经济 API；仅显式 GameTest 构建包含。 */
public final class ParkingBillingGameChecks {
    /** 测试工具不保存游戏实例。 */
    private ParkingBillingGameChecks() {}
    /** 在独立位置建立出口，验证右键交互实际扣栈、共享账单、余额及失效目标拒绝。 */
    public static void run(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(24,3,24));
        level.setBlock(pos.below(),Blocks.STONE.defaultBlockState(),3);level.setBlock(pos,TrafficBlocks.PARKING_SERVER.get().defaultBlockState(),3);
        var player=GameTestPlayers.create(helper);player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        TrafficBlocks.PARKING_SERVER.get().setPlacedBy(level,pos,level.getBlockState(pos),player,ItemStack.EMPTY);
        var server=(ParkingServerEntity)level.getBlockEntity(pos);var lot=server.lot();
        helper.assertTrue(lot.proprietor.equals(player.getUUID().toString()),"新停车场绑定实际放置者");
        var readerPos=pos.east(3);level.setBlock(readerPos.below(),Blocks.STONE.defaultBlockState(),3);
        level.setBlock(readerPos,TrafficBlocks.RECOGNIZER.get().defaultBlockState(),3);
        TrafficBlocks.RECOGNIZER.get().setPlacedBy(level,readerPos,level.getBlockState(readerPos),player,ItemStack.EMPTY);
        var reader=(RecognizerEntity)level.getBlockEntity(readerPos);reader.parking.exit=true;
        reader.parking.recognition=new ParkingRegion(readerPos.south().below(),readerPos.south(2).below(),0,4);
        ParkingLinks.connect(reader,server);
        var vehicle=helper.spawn(net.minecraft.world.entity.EntityType.PIG,new BlockPos(27,3,25));vehicle.setNoAi(true);vehicle.setNoGravity(true);
        VehiclePlates.write(vehicle,"PAY");reader.parking.target=vehicle.getUUID();
        var rule=new ParkingRate(true,"runtime",0,false,1,100,1000,0,0,600000);
        lot.billing(rule,ParkingCurrencies.EMERALD,"fixed",100,false,"test");reader.display(2,"PAY","payment_due",lot);
        player.setPos(readerPos.getX()+.5,readerPos.getY(),readerPos.getZ()-1);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.EMERALD,64));
        click(player,readerPos,InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getMainHandItem().isEmpty() && lot.balance==64 && lot.due("PAY")==36,"原生右键首栈部分缴费且继续欠费");
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.EMERALD,40));click(player,readerPos.above(),InteractionHand.OFF_HAND);
        helper.assertTrue(player.getOffhandItem().getCount()==4 && lot.balance==100 && lot.due("PAY")==0,"副手与上半部准确扣剩余金额");
        click(player,readerPos,InteractionHand.OFF_HAND);helper.assertTrue(player.getOffhandItem().getCount()==4 && lot.balance==100,"重复右键不重复收费");
        lot.remove("PAY","test");vehicle.setPos(readerPos.getX()+20,readerPos.getY(),readerPos.getZ());click(player,readerPos,InteractionHand.OFF_HAND);
        helper.assertTrue(lot.balance==100 && player.getOffhandItem().getCount()==4,"显示目标离区后不能误扣款");
        for(int i=0;i<36;i++)player.getInventory().setItem(i,new ItemStack(Items.STONE,64));
        player.getInventory().setItem(1,new ItemStack(Items.EMERALD,60));ParkingPayments.withdraw(player,lot);
        helper.assertTrue(lot.balance==96 && player.getInventory().getItem(1).getCount()==64,"只取背包能容纳的四个，不掉落余额");
        ParkingPayments.withdraw(player,lot);helper.assertTrue(lot.balance==96,"满背包重复取款无副作用");
        var stranger=GameTestPlayers.create(helper);boolean refused=false;
        try { ParkingPayments.withdraw(stranger,lot); } catch(IllegalArgumentException expected) { refused=true; }
        helper.assertTrue(refused && lot.balance==96,"非所有者拒绝取款");
        stranger.setPos(pos.getX()+.5,pos.getY(),pos.getZ()-1);
        stranger.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(top.nanhaiblog.slcatcityfacilities.registry.TrafficItems.CONFIGURATION_WRENCH.get()));
        var session=top.nanhaiblog.slcatcityfacilities.network.ConfigSessions.get(stranger).open(stranger,pos,server.identity);session.mode="parking";
        var request=new com.google.gson.JsonObject();request.addProperty("op","resident_add");request.addProperty("plate","FORGED");request.addProperty("revision",lot.revision);
        var response=top.nanhaiblog.slcatcityfacilities.network.ConfigNetworking.apply(stranger,new top.nanhaiblog.slcatcityfacilities.network.ConfigRequest(session.token,java.util.UUID.randomUUID(),"parking",request.toString()));
        helper.assertTrue(response.action().equals("error") && !lot.residents.contains("FORGED"),"有效工具会话也不能越权维护停车场");
        lot.balance=0;lot.bills.clear();lot.billing(rule,"test:parking_coins","fixed",25,false,"test");
        if(ParkingCurrencies.find("test:parking_coins")==null)ParkingCurrencies.register(new TestCurrency());
        TestCurrency.funds=10;TestCurrency.online=true;
        vehicle.setPos(readerPos.getX()+.5,readerPos.getY(),readerPos.getZ()+1.5);player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        click(player,readerPos,InteractionHand.MAIN_HAND);helper.assertTrue(TestCurrency.funds==10 && lot.balance==0,"经济账户不足不部分扣款");
        TestCurrency.funds=100;click(player,readerPos,InteractionHand.MAIN_HAND);
        helper.assertTrue(TestCurrency.funds==75 && lot.balance==25 && lot.due("PAY")==0,"公开 API 按最小单位整笔扣款");
        TestCurrency.online=false;refused=false;
        try { ParkingPayments.withdraw(player,lot); } catch(IllegalArgumentException expected) { refused=true; }
        helper.assertTrue(refused && lot.balance==25 && TestCurrency.funds==75,"服务不可用时保留收入");
        TestCurrency.online=true;ParkingPayments.withdraw(player,lot);ParkingPayments.withdraw(player,lot);
        helper.assertTrue(lot.balance==0 && TestCurrency.funds==100,"经济提现发给操作人且不重复发放");
        helper.assertTrue(ParkingLot.decode(lot.encode()).bills.get("PAY").paid==25,"游戏中的已付款存档恢复");
        lot.remove("PAY","test");lot.billing(rule,ParkingCurrencies.EMERALD,"fixed",2,false,"test");
        var gatePos=readerPos.east(4);level.setBlock(gatePos,TrafficBlocks.STRAIGHT_BARRIER.get().defaultBlockState(),3);
        var gate=(top.nanhaiblog.slcatcityfacilities.barrier.BarrierEntity)level.getBlockEntity(gatePos);
        for(int i=1;i<=2;i++)level.setBlock(gatePos.above().east(i),TrafficBlocks.BARRIER_ROD.get().defaultBlockState()
                .setValue(top.nanhaiblog.slcatcityfacilities.block.FacilityBlock.FACING,Direction.NORTH),3);
        reader.parking.safety=new ParkingRegion(gatePos.below(),gatePos.east(2).below(),0,4);ParkingLinks.connect(reader,gate);
        gate.traffic.tick(level,gatePos,gate);
        helper.assertTrue(reader.status()==2 && lot.due("PAY")==2 && !level.getBlockState(gatePos).getValue(top.nanhaiblog.slcatcityfacilities.barrier.BarrierBlock.OPEN),"欠费通过统一道闸流程拦截");
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.EMERALD,2));click(player,readerPos,InteractionHand.MAIN_HAND);
        helper.assertTrue(lot.bills.containsKey("PAY"),"缴费后抬杆前保留账单");gate.traffic.tick(level,gatePos,gate);
        helper.assertTrue(reader.status()==1 && !lot.bills.containsKey("PAY") && lot.balance==2,"付清后成功抬杆才结束账单");
        var encoded=ParkingStorage.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE,ParkingStorage.get(level)).result().orElseThrow();
        var decoded=ParkingStorage.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,encoded).result().orElseThrow();
        helper.assertTrue(decoded.find(server.archive).balance==2 && decoded.find(server.archive).proprietor.equals(player.getUUID().toString()),"原生档案 Codec 保留收入与所有者");
        clock(helper);
        vehicle.discard();System.out.println("PASS parking billing gameplay: real clicks, partial payment, inventory, ownership, economic API, gate admission");
    }
    /** 临时启用原生日时循环并在五刻后恢复；首次循环前 Codec 省略的零值按默认恢复，时间跳转不能增加自然刻计费。 */
    private static void clock(GameTestHelper helper) {
        var level=helper.getLevel();var storage=ParkingStorage.get(level);String dimension=level.dimension().identifier().toString();
        boolean daylight;String rule;
        try {
            var rules=level.getGameRules();boolean modern=rules.getClass().getPackageName().endsWith("gamerules");
            var key=rules.getClass().getField(modern?"ADVANCE_TIME":"RULE_DAYLIGHT").get(null);
            var getter=java.util.Arrays.stream(rules.getClass().getMethods()).filter(m->m.getName().equals(modern?"get":"getBoolean")&&m.getParameterCount()==1&&m.getParameterTypes()[0].isInstance(key)).findFirst().orElseThrow();
            daylight=(Boolean)getter.invoke(rules,key);rule=modern?"minecraft:advance_time":"doDaylightCycle";
        }catch(ReflectiveOperationException failure){throw new AssertionError("Native daylight rule unavailable",failure);}
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack(),"gamerule "+rule+" true");
        var before=ParkingStorage.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE,storage).result().orElseThrow().getAsJsonObject();
        long running=before.has("runtime")?before.get("runtime").getAsLong():0;
        long game=before.has("gameClocks")&&before.getAsJsonObject("gameClocks").has(dimension)?before.getAsJsonObject("gameClocks").get(dimension).getAsLong():0;
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack(),"time add 24000");
        helper.runAfterDelay(5,()->{
            try {
            var after=ParkingStorage.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE,storage).result().orElseThrow().getAsJsonObject();
            long elapsed=after.getAsJsonObject("gameClocks").get(dimension).getAsLong()-game;
            helper.assertTrue(after.get("runtime").getAsLong()>running,"真实服务器循环累计实际运行时间");
            helper.assertTrue(elapsed>0 && elapsed<=6*3600,"time 跳转不增加游戏计费时长");
            System.out.println("PASS parking native clocks: uptime and natural ticks ignore time command jumps");
            }finally{level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack(),"gamerule "+rule+" "+daylight);}
        });
    }
    /** 经过原生服务端玩家物品交互入口，覆盖加载器事件、手和上下半部归一。 */
    private static void click(ServerPlayer player,BlockPos pos,InteractionHand hand) {
        player.gameMode.useItemOn(player,player.level(),player.getItemInHand(hand),hand,new BlockHitResult(Vec3.atCenterOf(pos),Direction.NORTH,pos,false));
    }
    /** 可运行的最小经济适配器；只存在于测试构建，模拟精确小数货币及服务故障。 */
    public static final class TestCurrency implements ParkingCurrencies.Currency {
        private static long funds;
        private static boolean online;
        /** 返回测试专属标识，避免覆盖真实模组。 */
        public String id() { return "test:parking_coins"; }
        /** 返回用户可读测试货币名称。 */
        public String name() { return "Test coins"; }
        /** 返回显示符号，不参与金额计算。 */
        public String symbol() { return "T"; }
        /** 声明两位小数，二十五最小单位等于零点二五。 */
        public int decimals() { return 2; }
        /** 模拟支付服务上下线，不改变余额。 */
        public boolean available(ServerPlayer player) { return online; }
        /** 原子扣款；不足额不扣任何金额。 */
        public boolean debit(ServerPlayer player,long amount) { if(funds<amount)return false;funds-=amount;return true; }
        /** 原子入账，测试金额受停车余额上限约束。 */
        public boolean credit(ServerPlayer player,long amount) { funds+=amount;return true; }
    }
}
