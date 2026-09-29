package top.nanhaiblog.slcatcityfacilities.parking;

import java.math.BigDecimal;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;

/** 公开同步支付 API；第三方在初始化时注册，在服务端线程原子扣款或到账，不允许异步完成。 */
public final class ParkingCurrencies {
    public static final String EMERALD = "slcatcityfacilities:emerald";
    private static final Map<String, Currency> VALUES = new LinkedHashMap<>();
    /** 注册表不保存玩家或服务器，只保存接入实现。 */
    private ParkingCurrencies() {}
    /** 货币说明及交易契约；失败返回 false 且账户必须保持不变，异常也必须无副作用。 */
    public interface Currency {
        /** 返回稳定的命名空间标识，禁止覆盖内置绿宝石。 */
        String id();
        /** 返回用户可读货币名称，最多六十四字符。 */
        String name();
        /** 返回显示符号，最多十六字符。 */
        String symbol();
        /** 返回小数位数零至九；所有金额参数均为最小整数单位。 */
        int decimals();
        /** 检查当前玩家所在服务器的支付服务是否可用，不修改账户。 */
        boolean available(ServerPlayer player);
        /** 原子扣除指定正数；余额不足返回 false，禁止部分扣款或重入停车支付。 */
        boolean debit(ServerPlayer player, long amount);
        /** 原子发放指定正数；失败返回 false 且不得发钱，禁止异步或重入。 */
        boolean credit(ServerPlayer player, long amount);
    }
    /** 注册第三方货币；重复标识或不合法元数据立即拒绝，已保存币种不会自动替换。 */
    public static synchronized void register(Currency currency) {
        Objects.requireNonNull(currency);
        if (!currency.id().matches("[a-z0-9_.-]+:[a-z0-9_./-]+") || currency.id().length()>128
                || currency.id().equals(EMERALD) || currency.name().isBlank() || currency.name().length()>64
                || currency.symbol().length()>16 || currency.decimals()<0 || currency.decimals()>9
                || VALUES.containsKey(currency.id())) throw new IllegalArgumentException("Invalid or duplicate parking currency");
        VALUES.put(currency.id(), currency);
    }
    /** 查询已注册接入方；缺失返回 null，调用方必须保留原币种账目并停止支付。 */
    public static Currency find(String id) { return VALUES.get(id); }
    /** 返回供管理界面选择的不可变列表，不允许界面修改注册表。 */
    public static List<Currency> all() { return List.copyOf(VALUES.values()); }
    /** 按声明小数位精确格式化最小单位金额，不经过浮点数。 */
    public static String format(String id, long amount) {
        var currency=find(id); return BigDecimal.valueOf(amount,currency==null?0:currency.decimals()).toPlainString();
    }
}
