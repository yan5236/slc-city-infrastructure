package top.nanhaiblog.slcatcityfacilities.parking;

import com.google.gson.*;
import java.time.*;
import java.util.*;

/** 单停车场的记账规则；由服务端主线程串行调用，界面只取得分页副本。 */
public final class ParkingLot {
    public int capacity;
    public String zone = "Asia/Shanghai";
    public long revision;
    public String owner = "";
    public String proprietor = "", currency = "slcatcityfacilities:emerald", missing = "free";
    public boolean gameDisplay;
    public long missingPrice, balance;
    public ParkingRate rate = ParkingRate.defaults();
    public final Map<String, ParkingBill> bills = new LinkedHashMap<>();
    private long runtime, gameTime, realTime = System.currentTimeMillis();

    /** 由存储层刷新三个时钟的只读快照；测试可传入确定时间，不修改账目修订。 */
    public void clocks(long running, long game, long real) { runtime = running; gameTime = game; realTime = real; }
    /** 根据入场快照选择时钟，不受后续场级配置修改影响。 */
    private long now(ParkingRate rule) { return switch(rule.clock()) { case "real" -> realTime; case "game" -> gameTime; default -> runtime; }; }
    /** 返回锁定常驻资格；旧无账单记录按当前名单显示但本次不追收。 */
    public boolean residentAtEntry(String plate) { var bill = bills.get(plate); return bill == null ? residents.contains(plate) : bill.resident; }
    /** 查询剩余费用而不创建记录；旧车免费，无记录固定补票仅在首次付款时建账。 */
    public long due(String plate) {
        if (plate.isEmpty()) return 0;
        var bill = bills.get(plate);
        if (bill != null) return bill.due(now(bill.rate), runtime);
        return !present.containsKey(plate) && rate.enabled() && missing.equals("fixed") ? missingPrice : 0;
    }
    /** 完整验证收费设置与切币限制后一次应用，保留已有账单快照；金额单位由支付方定义。 */
    public void billing(ParkingRate rule, String money, String policy, long supplement, boolean display, String actor) {
        if (!money.matches("[a-z0-9_.-]+:[a-z0-9_./-]+") || money.length() > 128
                || !List.of("free", "fixed", "deny").contains(policy) || supplement < 0 || supplement > ParkingRate.MAX_MONEY) throw invalid();
        if (!currency.equals(money) && (!present.isEmpty() || cards.present() > 0 || !bills.isEmpty() || balance != 0))
            throw new IllegalArgumentException("error.slcatcityfacilities.currency_busy");
        rate = rule; currency = money; missing = policy; missingPrice = supplement; gameDisplay = display;
        log("", "billing_settings", actor);
    }
    /** 确认实际付款并入账；余额容量必须在外部扣款前检查，失败不接受部分业务更新。 */
    public void receive(String plate, long amount, String actor) {
        if (amount <= 0 || amount > due(plate) || amount > ParkingRate.MAX_MONEY - balance) throw invalid();
        var bill = bills.get(plate);
        if (bill == null) { bill = new ParkingBill(rate, now(rate), false, missingPrice); bills.put(plate, bill); }
        bill.receive(amount, now(bill.rate), runtime); balance += amount;
        log(plate, "payment", actor + " +" + amount + " " + currency);
    }
    /** 发放成功后扣除实际提款额并记录操作者；不允许透支。 */
    public void withdrawn(long amount, String actor) {
        if (amount <= 0 || amount > balance) throw invalid();
        balance -= amount; log("", "withdrawal", actor + " -" + amount + " " + currency);
    }
    public final Set<String> residents = new TreeSet<>();
    public final ParkingCards cards = new ParkingCards();
    public final Map<String, Long> present = new LinkedHashMap<>();
    public final Deque<JsonObject> logs = new ArrayDeque<>();

    /** 返回车牌与卡号共同占位后的非负余位，降低容量不会删除已有记录。 */
    public int remaining() { return Math.max(0, capacity - present.size() - cards.present()); }
    /** 返回入口容量或出口欠费原因；空字符串表示允许抬杆，付款本身不结束停车。 */
    public String reason(String plate, boolean exit) {
        if (exit) return due(plate) > 0 ? "payment_due" : !present.containsKey(plate) && !bills.containsKey(plate)
                && rate.enabled() && missing.equals("deny") ? "missing_entry" : "";
        return present.containsKey(plate) || bills.containsKey(plate) ? "duplicate" : remaining() == 0 ? "full" : "";
    }
    /** 抬杆启动成功后再次校验并记账；不允许同刻多个入口超卖最后一个车位。 */
    public boolean admit(String plate, boolean exit, String source) {
        if (!reason(plate, exit).isEmpty()) return false;
        boolean known = present.containsKey(plate);
        if (exit) { present.remove(plate); bills.remove(plate); }
        else { present.put(plate, realTime); bills.put(plate, new ParkingBill(rate, now(rate), residents.contains(plate), -1)); }
        log(plate, exit ? (known ? "exit" : "exit_unknown") : "entry", source);
        return true;
    }
    /** 完整验证设置后原子应用；无效容量或时区不会部分保存。 */
    public void configure(int value, String timezone, String actor) {
        if (value < 0 || value > 1000000) throw invalid();
        try { ZoneId.of(timezone); } catch (DateTimeException invalid) { throw invalid(); }
        capacity = value; zone = timezone; log("", "settings", actor);
    }
    /** 增删常驻名单，不改变既有入场记录。 */
    public void resident(String plate, boolean add, String actor) {
        plate = PlateText.validate(plate);
        if (add) residents.add(plate); else residents.remove(plate);
        log(plate, add ? "resident_add" : "resident_remove", actor);
    }
    /** 管理员删除在场记录并释放车位；不存在的记录不产生虚构余位。 */
    public void remove(String plate, String actor) {
        boolean known = present.remove(plate) != null; known |= bills.remove(plate) != null;
        if (known) log(plate, "manual_remove", actor);
    }
    /** 写入一次业务事件并淘汰最旧记录；日志不会影响在场集合。 */
    public void log(String plate, String result, String source) {
        JsonObject row = new JsonObject();
        row.addProperty("time", System.currentTimeMillis()); row.addProperty("plate", plate);
        row.addProperty("resident", Boolean.toString(residents.contains(plate))); row.addProperty("result", result); row.addProperty("source", source);
        logs.addLast(row); while (logs.size() > 10000) logs.removeFirst(); revision++;
    }
    /** 将完整档案编码到持久化数据，绝不作为普通界面快照发送。 */
    public JsonObject encode() {
        JsonObject data = new JsonObject(); data.addProperty("capacity", capacity); data.addProperty("zone", zone);
        data.addProperty("revision", revision); data.addProperty("owner", owner);
        data.addProperty("proprietor", proprietor); data.addProperty("currency", currency); data.addProperty("missing", missing);
        data.addProperty("missingPrice", missingPrice); data.addProperty("balance", balance); data.addProperty("gameDisplay", gameDisplay);
        data.add("rate", rate.encode()); JsonObject billing = new JsonObject(); bills.forEach((plate,bill) -> billing.add(plate,bill.encode())); data.add("bills", billing);
        JsonArray names = new JsonArray(); residents.forEach(names::add); data.add("residents", names);
        JsonObject cars = new JsonObject(); present.forEach(cars::addProperty); data.add("present", cars);
        data.add("cards", cards.encode());
        JsonArray history = new JsonArray(); logs.forEach(history::add); data.add("logs", history); return data;
    }
    /** 严格读取档案；损坏数据抛错，由存储层保留原文件而非静默清空。 */
    public static ParkingLot decode(JsonObject data) {
        ParkingLot lot = new ParkingLot(); lot.capacity = data.get("capacity").getAsInt();
        if (data.has("cards")) lot.cards.load(data.getAsJsonObject("cards"));
        lot.zone = ZoneId.of(data.get("zone").getAsString()).getId(); lot.revision = data.get("revision").getAsLong();
        lot.owner = data.get("owner").getAsString();
        if (data.has("rate")) {
            lot.rate = ParkingRate.decode(data.getAsJsonObject("rate"));
            lot.currency = data.get("currency").getAsString(); lot.missing = data.get("missing").getAsString();
            lot.missingPrice = ParkingRate.number(data,"missingPrice"); lot.balance = ParkingRate.number(data,"balance");
            lot.proprietor = data.get("proprietor").getAsString(); lot.gameDisplay = data.get("gameDisplay").getAsBoolean();
            if (!lot.proprietor.isEmpty()) UUID.fromString(lot.proprietor);
            if (lot.balance < 0 || lot.balance > ParkingRate.MAX_MONEY || lot.missingPrice < 0 || lot.missingPrice > ParkingRate.MAX_MONEY
                    || !List.of("free","fixed","deny").contains(lot.missing) || !lot.currency.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) throw invalid();
            data.getAsJsonObject("bills").entrySet().forEach(e -> lot.bills.put(PlateText.validate(e.getKey()), ParkingBill.decode(e.getValue().getAsJsonObject())));
        }
        if (lot.capacity < 0 || lot.capacity > 1000000) throw invalid();
        data.getAsJsonArray("residents").forEach(v -> lot.residents.add(PlateText.validate(v.getAsString())));
        data.getAsJsonObject("present").entrySet().forEach(e -> lot.present.put(PlateText.validate(e.getKey()), e.getValue().getAsLong()));
        data.getAsJsonArray("logs").forEach(v -> lot.logs.addLast(v.getAsJsonObject()));
        while (lot.logs.size() > 10000) lot.logs.removeFirst(); return lot;
    }
    /** 返回可安全翻译的统一配置错误，不泄露解析细节。 */
    private static IllegalArgumentException invalid() { return new IllegalArgumentException("error.slcatcityfacilities.invalid_config"); }
}
