package top.nanhaiblog.slcatcityfacilities;

import top.nanhaiblog.slcatcityfacilities.parking.*;

/** 确定时钟下的计费与资金回归，不依赖玩家存档或网络。 */
public final class ParkingBillingChecks {
    /** 测试入口无需实例。 */
    private ParkingBillingChecks() {}
    /** 覆盖免费和续费边界、跨日、规则快照、分次付款、宽限、旧档与删除语义。 */
    public static void main(String[] args) {
        ParkingChecks.main(args);
        ParkingCardChecks.main(args);
        var text=new ParkingText();var values=java.util.Map.of("金额","10","货币","绿宝石");
        check(text.line(2,2,values).equals("10 绿宝石"),"Default denial shows amount and currency");
        var custom=text.encode();custom.get(2).getAsJsonArray().get(0).getAsJsonObject().addProperty("text","CUSTOM");
        check(ParkingText.decode(custom).line(2,2,values).equals("禁止通行"),"Custom denial template is not rewritten");
        var clock=new ParkingClock();check(clock.elapsed(true,0)==0,"First tick does not include stopped time");
        check(clock.elapsed(true,2_000_000_000L)==2000,"Low TPS retains actual two seconds");
        check(clock.elapsed(false,3_000_000_000L)==0 && clock.elapsed(false,30_000_000_000L)==0
                && clock.elapsed(true,31_000_000_000L)==0,"Pause and resume do not charge paused interval");
        check(clock.elapsed(true,31_000_500_000L)==0 && clock.elapsed(true,31_001_000_000L)==1,"Fractional milliseconds accumulate without drift");
        var rule=new ParkingRate(true,"runtime",1_800_000,false,7_200_000,6,3_600_000,2,38,600_000);
        check(rule.total(1_800_000)==0 && rule.total(1_800_001)==6,"Free threshold is inclusive");
        check(rule.total(7_200_000)==6 && rule.total(7_200_001)==8,"Initial boundary is inclusive");
        check(rule.total(10_800_000)==8 && rule.total(10_800_001)==10,"Renewal rounds upward only after boundary");
        check(rule.total(86_400_000)==38 && rule.total(86_400_001)==44,"Rolling day restarts first fee without free threshold");
        var deduct=new ParkingRate(true,"runtime",1_800_000,true,7_200_000,6,3_600_000,2,38,600_000);
        check(rule.total(7_800_000)==8 && deduct.total(7_800_000)==6,"Reference examples");
        check(deduct.total(86_400_001)==44,"Deduction does not move entry anchored cap cycle");
        check(rule.total(Long.MAX_VALUE)>0,"Extreme time never wraps to free");
        var uncapped=new ParkingRate(true,"runtime",0,false,7_200_000,6,3_600_000,2,0,0);
        check(uncapped.total(86_400_001)==52,"Disabled cap continues renewal instead of restarting initial fee");
        var lot=new ParkingLot();lot.capacity=4;lot.rate=rule;lot.clocks(0,0,1000);
        check(lot.admit("A",false,"entry"),"Entry accepted");
        lot.rate=ParkingRate.defaults();lot.resident("A",true,"manager");lot.clocks(7_800_000,0,1000);
        check(lot.due("A")==8 && !lot.residentAtEntry("A"),"Rule and residency locked at entry");
        lot.receive("A",3,"payer");check(lot.balance==3 && lot.due("A")==5,"Partial payment retained");
        var copy=ParkingLot.decode(lot.encode());copy.clocks(7_800_000,0,1000);
        check(copy.due("A")==5 && copy.balance==3,"Reload preserves paid amount");
        copy.receive("A",5,"payer");check(copy.due("A")==0 && copy.present.containsKey("A"),"Payment does not end parking");
        copy.clocks(8_400_000,0,1000);check(copy.due("A")==0,"Grace boundary included");
        copy.clocks(10_800_001,0,1000);check(copy.due("A")==2,"After grace charge only difference");
        copy.receive("A",2,"payer");check(copy.admit("A",true,"exit") && copy.balance==10 && copy.bills.isEmpty(),"Exit ends bill, keeps income");
        copy.withdrawn(4,"manager");check(copy.balance==6,"Partial withdrawal retains remainder");
        reject(()->copy.billing(rule,"test:coins","free",0,false,"manager"));
        copy.withdrawn(6,"manager");copy.billing(rule,"test:coins","free",0,false,"manager");check(copy.currency.equals("test:coins"),"Empty lot currency switch");
        var old=new ParkingLot();old.capacity=1;old.present.put("OLD",0L);var json=old.encode();
        for(String key:new String[]{"rate","bills","proprietor","currency","missing","missingPrice","balance","gameDisplay"})json.remove(key);
        old=ParkingLot.decode(json);old.rate=rule;old.clocks(100_000_000,0,0);check(old.due("OLD")==0 && old.proprietor.isEmpty(),"Old parked vehicles remain free and unclaimed");
        var unknown=new ParkingLot();unknown.billing(rule,unknown.currency,"fixed",100,false,"manager");
        unknown.receive("U",64,"payer");check(unknown.due("U")==36 && unknown.present.isEmpty(),"Supplement supports stacks without consuming capacity");
        unknown.capacity=1;check(!unknown.admit("U",false,"entry") && unknown.due("U")==36,"Re-entry cannot overwrite paid supplement");
        unknown.receive("U",36,"payer");check(unknown.balance==100 && unknown.reason("U",true).isEmpty(),"Supplement paid exactly");
        unknown.remove("U","manager");check(unknown.balance==100 && unknown.due("U")==100,"Manual deletion keeps receipts and resets missing policy");
        var free=new ParkingLot();free.capacity=1;free.rate=rule;free.residents.add("R");free.admit("R",false,"entry");free.residents.clear();free.clocks(100_000_000,0,0);
        check(free.due("R")==0 && free.residentAtEntry("R"),"Resident exemption retained");
        var real=new ParkingLot();real.capacity=1;real.rate=new ParkingRate(true,"real",0,false,1000,1,1000,1,0,0);
        real.clocks(0,0,1000);real.admit("T",false,"entry");real.clocks(0,0,3000);check(real.due("T")==2,"Wall time accrues across stopped runtime");
        System.out.println("Parking billing checks passed: fee boundaries, snapshots, payments, grace, persistence, migration, currency and withdrawals");
    }
    /** 非法操作必须拒绝，不吞掉断言失败。 */
    private static void reject(Runnable action) { try { action.run();throw new AssertionError("Invalid operation accepted"); } catch(IllegalArgumentException expected) {} }
    /** 独立断言始终启用，失败给出具体业务场景。 */
    private static void check(boolean value,String message) { if(!value)throw new AssertionError(message); }
}
