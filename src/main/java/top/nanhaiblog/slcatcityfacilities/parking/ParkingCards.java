package top.nanhaiblog.slcatcityfacilities.parking;

import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** 停车场独立卡号登记册；负一表示场外，非负值为入场时间，不产生收费账单。 */
public final class ParkingCards {
    public final Map<String, Long> entries = new LinkedHashMap<>();

    /** 返回刷卡占用的车位数，与车牌占位共同扣减停车场容量。 */
    // ponytail: 当前按登记卡数线性统计；大规模发卡场景测出瓶颈后再维护随入出场更新的计数。
    public int present() { return (int) entries.values().stream().filter(time -> time >= 0).count(); }

    /** 服务端生成不可预测的独立卡号；客户端不能指定卡号，初始状态为场外。 */
    public String issue() {
        String id = UUID.randomUUID().toString();
        entries.put(id, -1L);
        return id;
    }

    /** 校验有效卡及严格一进一出；只读返回拒绝原因，空字符串表示可通行。 */
    public String reason(String id, boolean exit, int remaining) {
        Long time = entries.get(id);
        if (time == null) return "card_invalid";
        if (exit) return time < 0 ? "missing_entry" : "";
        return time >= 0 ? "duplicate" : remaining <= 0 ? "full" : "";
    }

    /** 仅在道闸启动成功后调用；再次检查状态和容量，失败不改入场时间。 */
    public boolean admit(String id, boolean exit, int remaining, long now) {
        if (now < 0 || !reason(id, exit, remaining).isEmpty()) return false;
        entries.put(id, exit ? -1L : now);
        return true;
    }

    /** 注销有效卡并一并释放其占位；重复或未知卡号不会成功。 */
    public boolean revoke(String id) { return entries.remove(id) != null; }

    /** 结构化保存全部卡号与状态，页面必须分页读取而不能传输整个登记册。 */
    public JsonObject encode() {
        JsonObject data = new JsonObject(); entries.forEach(data::addProperty); return data;
    }

    /** 严格验证卡号与入场时间；坏档抛错交由原存储层保护，不静默丢弃。 */
    public void load(JsonObject data) {
        Map<String, Long> restored = new LinkedHashMap<>();
        data.entrySet().forEach(entry -> {
            String id = UUID.fromString(entry.getKey()).toString();
            long time = entry.getValue().getAsBigDecimal().longValueExact();
            if (!id.equals(entry.getKey()) || time < -1) throw new IllegalArgumentException("Invalid parking card");
            restored.put(id, time);
        });
        entries.clear(); entries.putAll(restored);
    }
}
