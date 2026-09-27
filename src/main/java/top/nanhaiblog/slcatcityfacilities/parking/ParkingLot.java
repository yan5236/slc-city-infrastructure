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
    public final Set<String> residents = new TreeSet<>();
    public final Map<String, Long> present = new LinkedHashMap<>();
    public final Deque<JsonObject> logs = new ArrayDeque<>();

    /** 返回非负余位，降低容量不会删除已有车辆。 */
    public int remaining() { return Math.max(0, capacity - present.size()); }
    /** 返回拒绝原因键；出口不要求入场记录，空字符串表示可通行。 */
    public String reason(String plate, boolean exit) {
        if (exit) return "";
        return present.containsKey(plate) ? "duplicate" : remaining() == 0 ? "full" : "";
    }
    /** 抬杆启动成功后再次校验并记账；不允许同刻多个入口超卖最后一个车位。 */
    public boolean admit(String plate, boolean exit, String source) {
        if (!reason(plate, exit).isEmpty()) return false;
        boolean known = present.containsKey(plate);
        if (exit) present.remove(plate); else present.put(plate, System.currentTimeMillis());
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
        if (present.remove(plate) != null) log(plate, "manual_remove", actor);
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
        JsonArray names = new JsonArray(); residents.forEach(names::add); data.add("residents", names);
        JsonObject cars = new JsonObject(); present.forEach(cars::addProperty); data.add("present", cars);
        JsonArray history = new JsonArray(); logs.forEach(history::add); data.add("logs", history); return data;
    }
    /** 严格读取档案；损坏数据抛错，由存储层保留原文件而非静默清空。 */
    public static ParkingLot decode(JsonObject data) {
        ParkingLot lot = new ParkingLot(); lot.capacity = data.get("capacity").getAsInt();
        lot.zone = ZoneId.of(data.get("zone").getAsString()).getId(); lot.revision = data.get("revision").getAsLong();
        lot.owner = data.get("owner").getAsString();
        if (lot.capacity < 0 || lot.capacity > 1000000) throw invalid();
        data.getAsJsonArray("residents").forEach(v -> lot.residents.add(PlateText.validate(v.getAsString())));
        data.getAsJsonObject("present").entrySet().forEach(e -> lot.present.put(PlateText.validate(e.getKey()), e.getValue().getAsLong()));
        data.getAsJsonArray("logs").forEach(v -> lot.logs.addLast(v.getAsJsonObject()));
        while (lot.logs.size() > 10000) lot.logs.removeFirst(); return lot;
    }
    /** 返回可安全翻译的统一配置错误，不泄露解析细节。 */
    private static IllegalArgumentException invalid() { return new IllegalArgumentException("error.slcatcityfacilities.invalid_config"); }
}
