package top.nanhaiblog.slcatcityfacilities;

import top.nanhaiblog.slcatcityfacilities.parking.*;
import java.util.Map;

/** 无游戏世界的停车规则回归，覆盖记账、模板、日志与损坏输入。 */
public final class ParkingChecks {
    /** 测试类不持有公共状态。 */
    private ParkingChecks() {}
    /** 对具体记录及余位断言，确保多入口抢位和无记录出场不会增加虚假容量。 */
    public static void main(String[] args) {
        var lot=new ParkingLot();lot.configure(1,"Asia/Shanghai","admin");lot.resident("粤B16888",true,"admin");
        check(lot.admit("粤B16888",false,"entry-a"),"First entry allowed");
        check(lot.remaining()==0 && lot.present.size()==1,"Entry consumes slot immediately");
        check(!lot.admit("粤B16888",false,"entry-b") && lot.reason("粤B16888",false).equals("duplicate"),"Duplicate plate denied");
        check(!lot.admit("B",false,"entry-b"),"Concurrent final slot cannot oversell");
        check(lot.admit("UNKNOWN",true,"exit") && lot.remaining()==0,"Unknown exit does not add capacity");
        lot.configure(0,"UTC","admin");check(lot.present.size()==1 && lot.remaining()==0,"Capacity reduction preserves records");
        lot.configure(1,"Asia/Shanghai","admin");check(lot.admit("粤B16888",true,"exit") && lot.remaining()==1,"Known exit releases slot");
        check(lot.admit("B",false,"entry-b"),"Space release enables retry");lot.remove("B","admin");check(lot.remaining()==1,"Manual removal releases slot");
        var snapshot=ParkingLot.decode(lot.encode());check(snapshot.residents.contains("粤B16888") && snapshot.remaining()==1,"Archive round trip");
        long revision=lot.revision;reject(()->lot.configure(6,"Invalid/Zone","admin"));check(lot.capacity==1 && lot.revision==revision,"Invalid timezone is atomic");
        for(int i=0;i<10020;i++)lot.log("B","denied_full","entry");check(lot.logs.size()==10000,"Log retention bounded");
        check(PlateText.validate("  粤B16888  ").equals("粤B16888"),"Trim plate edges");
        for(String bad:new String[]{"","abc\ndef","12345678901234567","A\u200BB","A B","A\u0000B"})reject(()->PlateText.validate(bad));
        var text=new ParkingText();var data=text.encode();data.get(1).getAsJsonArray().get(0).getAsJsonObject().addProperty("text","{车牌} {车辆类型} {余位}");
        text=ParkingText.decode(data);check(text.line(1,0,Map.of("车牌","粤B16888","车辆类型","常驻车","余位","2")).equals("粤B16888 常驻车 2"),"Template expansion");
        data.get(0).getAsJsonArray().get(0).getAsJsonObject().addProperty("text","{未知}");reject(()->ParkingText.decode(data));
        System.out.println("Parking checks passed: admission, capacity, persistence, retention, plate validation, templates");
    }
    /** 校验预期拒绝而不吞掉断言失败。 */
    private static void reject(Runnable action){try{action.run();throw new AssertionError("Invalid input accepted");}catch(IllegalArgumentException expected){}}
    /** 独立断言不依赖 JVM 是否开启 -ea。 */
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
}
