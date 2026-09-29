package top.nanhaiblog.slcatcityfacilities;

import top.nanhaiblog.slcatcityfacilities.parking.ParkingLot;

/** 独立卡号规则回归；使用真实停车场数据覆盖共享容量、免费、状态与旧档兼容。 */
public final class ParkingCardChecks {
    /** 测试工具不持有实例状态。 */
    private ParkingCardChecks() {}

    /** 验证卡号与同名车牌互不覆盖，重复通行不改账，注销及序列化保持准确车位。 */
    public static void main(String[] args) {
        var lot=new ParkingLot();lot.configure(2,"UTC","test");
        String id=lot.cards.issue();String other=lot.cards.issue();
        check(!id.equals(other),"Cards have independent identities");
        check(lot.cards.reason(id,true,lot.remaining()).equals("missing_entry"),"Unknown entry cannot exit");
        check(lot.cards.admit(id,false,lot.remaining(),100),"Card enters");
        check(lot.remaining()==1 && lot.bills.isEmpty(),"Card occupies capacity without a bill");
        boolean busy=false;
        try{lot.billing(lot.rate,"test:coins","free",0,false,"test");}catch(IllegalArgumentException expected){busy=true;}
        check(busy && lot.currency.equals("slcatcityfacilities:emerald"),"Occupied card keeps the empty-lot currency switch rule");
        check(!lot.cards.admit(id,false,lot.remaining(),200) && lot.cards.entries.get(id)==100,"Duplicate entry preserves timestamp");
        check(lot.admit("CARD",false,"test") && lot.remaining()==0,"Plate and card share capacity");
        check(!lot.cards.admit(other,false,lot.remaining(),300),"Full lot rejects another card");
        var restored=ParkingLot.decode(lot.encode());
        check(restored.cards.entries.equals(lot.cards.entries) && restored.remaining()==0,"Persistence retains cards and occupancy");
        check(restored.cards.admit(id,true,0,400) && restored.remaining()==1,"Exit allowed at full capacity");
        check(!restored.cards.admit(id,true,1,401),"Duplicate exit cannot create a space");
        check(lot.cards.revoke(id) && lot.remaining()==1,"Revoking an inside card releases one space");
        check(!lot.cards.revoke(id) && lot.cards.reason(id,false,1).equals("card_invalid"),"Revoked and unknown cards fail");
        check(!new ParkingLot().cards.reason(other,false,10).isEmpty(),"Card cannot be used in another archive");
        var legacy=lot.encode();legacy.remove("cards");
        check(ParkingLot.decode(legacy).cards.entries.isEmpty(),"Old archive loads without cards");
        var corrupt=lot.cards.encode();corrupt.addProperty(other,-2);boolean rejected=false;
        try{lot.cards.load(corrupt);}catch(IllegalArgumentException expected){rejected=true;}
        check(rejected && lot.cards.entries.get(other)==-1,"Bad data does not partially replace card registry");
        System.out.println("PASS parking cards: identity, capacity, free passage, strict state, revoke, persistence");
    }

    /** 不依赖 JVM 断言开关；失败立即终止构建并保留具体业务说明。 */
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
}
