package top.nanhaiblog.slcatcityfacilities.parking;

import com.google.gson.JsonObject;

/** 不可变入场费率；时间为所选时钟的毫秒，金额为货币最小整数单位。 */
public record ParkingRate(boolean enabled, String clock, long free, boolean deductFree,
        long first, long firstPrice, long interval, long price, long cap, long grace) {
    public static final long DAY = 86_400_000L;
    public static final long MAX_MONEY = 1_000_000_000_000L;

    /** 验证所有配置边界；非法时间、枚举或金额抛出可翻译错误，禁止负数和溢出。 */
    public ParkingRate {
        if (!java.util.List.of("runtime", "real", "game").contains(clock)
                || free < 0 || free > DAY || first <= 0 || first > DAY || interval <= 0 || interval > DAY
                || grace < 0 || grace > DAY || firstPrice < 0 || firstPrice > MAX_MONEY
                || price < 0 || price > MAX_MONEY || cap < 0 || cap > MAX_MONEY) throw invalid();
    }

    /** 返回默认关闭、三十分钟免费、首两小时六元、续时两元、每天三十八元的预填费率。 */
    public static ParkingRate defaults() {
        return new ParkingRate(false, "runtime", 1_800_000, false, 7_200_000, 6, 3_600_000, 2, 38, 600_000);
    }

    /** 计算累计费用；封顶周期锚定入场，免费仅享一次，边界不提前续费，超长停车饱和到安全上限。 */
    public long total(long elapsed) {
        if (!enabled || elapsed <= free) return 0;
        if (cap == 0) return segment(deductFree ? elapsed - free : elapsed);
        long cycles = elapsed / DAY, rest = elapsed % DAY;
        if (cycles == 0) return segment(deductFree ? elapsed - free : elapsed);
        long initial = segment(DAY - (deductFree ? free : 0));
        return add(add(initial, multiply(cycles - 1, segment(DAY))), segment(rest));
    }

    /** 计算一个封顶周期内的首段和向上取整续费，零时长不另收首段。 */
    private long segment(long duration) {
        if (duration <= 0) return 0;
        long units = duration <= first ? 0 : 1 + (duration - first - 1) / interval;
        long result = add(firstPrice, multiply(units, price));
        return cap == 0 ? result : Math.min(cap, result);
    }

    /** 非负金额相加时饱和，避免多年账单溢出成负数或免费。 */
    public static long add(long a, long b) { return a >= MAX_MONEY - b ? MAX_MONEY : a + b; }
    /** 非负金额相乘时饱和，避免极端费率或长停车造成整数溢出。 */
    private static long multiply(long a, long b) { return b != 0 && a > MAX_MONEY / b ? MAX_MONEY : a * b; }

    /** 编码完整快照，修改停车场配置不会改变已入场记录中的值。 */
    public JsonObject encode() {
        JsonObject o = new JsonObject(); o.addProperty("enabled", enabled); o.addProperty("clock", clock);
        o.addProperty("free", free); o.addProperty("deductFree", deductFree); o.addProperty("first", first);
        o.addProperty("firstPrice", firstPrice); o.addProperty("interval", interval); o.addProperty("price", price);
        o.addProperty("cap", cap); o.addProperty("grace", grace); return o;
    }

    /** 严格读取整数配置；小数、缺字段和越界配置拒绝，调用方应在应用前完成此验证。 */
    public static ParkingRate decode(JsonObject o) {
        return new ParkingRate(o.get("enabled").getAsBoolean(), o.get("clock").getAsString(), number(o,"free"),
                o.get("deductFree").getAsBoolean(), number(o,"first"), number(o,"firstPrice"), number(o,"interval"),
                number(o,"price"), number(o,"cap"), number(o,"grace"));
    }
    /** 读取精确长整数，拒绝客户端小数截断。 */
    public static long number(JsonObject o, String key) { return o.get(key).getAsBigDecimal().longValueExact(); }
    /** 返回统一配置错误，不把解析器细节发送给玩家。 */
    private static IllegalArgumentException invalid() { return new IllegalArgumentException("error.slcatcityfacilities.invalid_config"); }
}
