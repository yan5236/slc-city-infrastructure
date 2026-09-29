package top.nanhaiblog.slcatcityfacilities.parking;

import com.google.gson.JsonObject;

/** 一次停车的锁定费率、入场时间及累计付款；无记录补票也共用同一账单。 */
public final class ParkingBill {
    public final ParkingRate rate;
    public final long started, fixed;
    public final boolean resident;
    public long paid, graceUntil = -1;

    /** 创建不可追溯改价的账单；fixed 为 -1 表示按时计费，否则表示固定补票金额。 */
    public ParkingBill(ParkingRate rate, long started, boolean resident, long fixed) {
        if (started < 0 || fixed < -1 || fixed > ParkingRate.MAX_MONEY) throw new IllegalArgumentException("Invalid parking bill");
        this.rate = rate; this.started = started; this.resident = resident; this.fixed = fixed;
    }
    /** 返回当前剩余应付；付清宽限内保持零，过期后只补累计费用与已付差额。 */
    public long due(long now, long runtime) {
        if (resident || graceUntil >= 0 && runtime <= graceUntil) return 0;
        long total = fixed >= 0 ? fixed : rate.total(Math.max(0, now - started));
        return Math.max(0, total - paid);
    }
    /** 确认实际到账并在付清时开始宽限；只接受正数且不超过剩余欠费的金额。 */
    public void receive(long amount, long now, long runtime) {
        long remaining = due(now, runtime);
        if (amount <= 0 || amount > remaining) throw new IllegalArgumentException("Invalid parking payment");
        paid = Math.addExact(paid, amount);
        if (amount == remaining) graceUntil = Math.addExact(runtime, rate.grace());
    }
    /** 持久保存部分付款和宽限截止时间，跨出口与重启共享同一账单。 */
    public JsonObject encode() {
        JsonObject o = new JsonObject(); o.add("rate", rate.encode()); o.addProperty("started", started);
        o.addProperty("resident", resident); o.addProperty("fixed", fixed); o.addProperty("paid", paid);
        o.addProperty("graceUntil", graceUntil); return o;
    }
    /** 严格恢复账单；异常金额拒绝加载，不静默丢失已收款。 */
    public static ParkingBill decode(JsonObject o) {
        var bill = new ParkingBill(ParkingRate.decode(o.getAsJsonObject("rate")), ParkingRate.number(o,"started"),
                o.get("resident").getAsBoolean(), ParkingRate.number(o,"fixed"));
        bill.paid = ParkingRate.number(o,"paid"); bill.graceUntil = ParkingRate.number(o,"graceUntil");
        if (bill.paid < 0 || bill.paid > ParkingRate.MAX_MONEY || bill.graceUntil < -1) throw new IllegalArgumentException("Invalid parking bill");
        return bill;
    }
}
