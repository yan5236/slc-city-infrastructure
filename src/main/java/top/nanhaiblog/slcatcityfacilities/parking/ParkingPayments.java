package top.nanhaiblog.slcatcityfacilities.parking;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import top.nanhaiblog.slcatcityfacilities.barrier.GateTraffic;
import top.nanhaiblog.slcatcityfacilities.control.ControlAccess;
import top.nanhaiblog.slcatcityfacilities.control.InteractionRange;
import top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity;

/** 服务器主线程上的支付和提款；重入保护覆盖外部经济回调，不接收客户端金额。 */
public final class ParkingPayments {
    private static final Set<ParkingLot> BUSY = Collections.newSetFromMap(new IdentityHashMap<>());
    /** 工具类无实例，忙标记在每次同步交易 finally 中清理。 */
    private ParkingPayments() {}
    /** 管理员判断复用原生服务器 OP 列表及单机所有者规则，不能由客户端声明。 */
    public static boolean admin(ServerPlayer player) {
        //? if >=1.21.11 {
        return player.level().getServer().getPlayerList().isOp(new net.minecraft.server.players.NameAndId(player.getGameProfile()));
        //?} else {
        /*return player.level().getServer().getPlayerList().isOp(player.getGameProfile());
        *///?}
    }
    /** 检查玩家所有权，不混用设备认领 owner；距离、工具和领地由配置会话另行校验。 */
    public static void requireManager(ServerPlayer player, ParkingLot lot) {
        if (!admin(player) && !lot.proprietor.equals(player.getUUID().toString())) throw error("parking_owner");
    }
    /** 两个加载器的原生右键统一进入此处；只处理出口显示目标及正确付款手，不吞配置工具交互。 */
    public static boolean interact(Player player, Level world, InteractionHand hand, BlockPos hit) {
        BlockPos pos=ControlAccess.base(world,hit);
        if (!(world.getBlockEntity(pos) instanceof RecognizerEntity reader) || reader.cardReader() || !reader.parking.exit) return false;
        var stack=player.getItemInHand(hand);
        if (!stack.isEmpty() && !stack.is(Items.EMERALD)) return false;
        if (world.isClientSide() && reader.parking.currency.equals(ParkingCurrencies.EMERALD) && stack.isEmpty() && hand==InteractionHand.MAIN_HAND
                && player.getOffhandItem().is(Items.EMERALD)) return false;
        if (world.isClientSide()) return !reader.parking.plate.isEmpty();
        if (!(player instanceof ServerPlayer payer) || player.isSpectator() || !world.mayInteract(player,pos)
                || !InteractionRange.within(player,pos,1)) return false;
        var lot=GateTraffic.lot((ServerLevel)world,reader);
        if (lot==null || reader.status()==1 || reader.parking.target==null || reader.parking.plate.isEmpty()) return false;
        if (lot.currency.equals(ParkingCurrencies.EMERALD) && stack.isEmpty() && hand==InteractionHand.MAIN_HAND
                && player.getOffhandItem().is(Items.EMERALD)) return false;
        var vehicle=((ServerLevel)world).getEntity(reader.parking.target);
        var region=reader.parking.recognition;
        if (vehicle==null || !vehicle.isAlive() || vehicle.isSpectator() || region==null || !region.loaded((ServerLevel)world)
                || !region.bounds().intersects(vehicle.getBoundingBox()) || !VehiclePlates.read(vehicle).equals(reader.parking.plate)) return false;
        if (!BUSY.add(lot)) return true;
        try {
            long due=lot.due(reader.parking.plate);
            if (due==0) { message(payer,"payment_clear","0"); return true; }
            long amount;
            if (lot.currency.equals(ParkingCurrencies.EMERALD)) {
                if (!stack.is(Items.EMERALD)) { message(payer,"payment_item",ParkingCurrencies.format(lot.currency,due)); return true; }
                amount=Math.min(due,stack.getCount());
            } else {
                if (!stack.isEmpty()) { message(payer,"payment_empty",""); return true; }
                amount=due;
            }
            if (amount > ParkingRate.MAX_MONEY-lot.balance) throw error("parking_balance_full");
            if (lot.currency.equals(ParkingCurrencies.EMERALD)) stack.shrink((int)amount);
            else {
                var currency=ParkingCurrencies.find(lot.currency);
                if (currency==null || !currency.available(payer)) throw error("currency_unavailable");
                if (!currency.debit(payer,amount)) { message(payer,"payment_insufficient",ParkingCurrencies.format(lot.currency,due)); return true; }
            }
            lot.receive(reader.parking.plate,amount,payer.getUUID().toString());
            reader.display(2,reader.parking.plate,lot.reason(reader.parking.plate,true),lot);
            message(payer,"payment_received",ParkingCurrencies.format(lot.currency,lot.due(reader.parking.plate)));
        } catch (RuntimeException failure) {
            String key=failure.getMessage();
            payer.displayClientMessage(Component.translatable(key!=null && key.startsWith("error.slcatcityfacilities.")?key:"error.slcatcityfacilities.currency_unavailable"),true);
        } finally { BUSY.remove(lot); }
        return true;
    }
    /** 提取可实际发放的余额；物品逐栈装入主背包，装不下不丢地，接口失败保留余额。 */
    public static void withdraw(ServerPlayer player, ParkingLot lot) {
        requireManager(player,lot); if (lot.balance==0 || !BUSY.add(lot)) return;
        try {
            long amount=0;
            if (lot.currency.equals(ParkingCurrencies.EMERALD)) {
                for (int slot=0;slot<36 && amount<lot.balance;slot++) {
                    var stack=player.getInventory().getItem(slot);
                    //? if >=1.21.1 {
                    if (!stack.isEmpty() && !ItemStack.isSameItemSameComponents(stack,new ItemStack(Items.EMERALD))) continue;
                    //?} else {
                    /*if (!stack.isEmpty() && !ItemStack.isSameItemSameTags(stack,new ItemStack(Items.EMERALD))) continue;
                    *///?}
                    int count=(int)Math.min(lot.balance-amount,64-(stack.isEmpty()?0:stack.getCount()));
                    if (count<=0) continue;
                    if (stack.isEmpty()) player.getInventory().setItem(slot,new ItemStack(Items.EMERALD,count)); else stack.grow(count);
                    amount+=count;
                }
                player.getInventory().setChanged(); player.containerMenu.broadcastChanges();
            } else {
                var currency=ParkingCurrencies.find(lot.currency);
                if (currency==null || !currency.available(player)) throw error("currency_unavailable");
                if (currency.credit(player,lot.balance)) amount=lot.balance;
            }
            if (amount>0) lot.withdrawn(amount,player.getUUID().toString());
        } finally { BUSY.remove(lot); }
    }
    /** 使用可翻译消息反馈剩余金额，不将玩家输入作为翻译键。 */
    private static void message(ServerPlayer player,String key,String amount) { player.displayClientMessage(Component.translatable("parking.slcatcityfacilities."+key,amount),true); }
    /** 返回协议允许透传的错误键。 */
    private static IllegalArgumentException error(String key) { return new IllegalArgumentException("error.slcatcityfacilities."+key); }
}
