package top.nanhaiblog.slcatcityfacilities;

/** 为旧测试框架提供同一对象相等断言，不降低字段或状态检查精度。 */
public final class LegacyGameAssertions {
    /** 静态断言不创建实例。 */
    private LegacyGameAssertions() {}
    /** 完整比较两个值，失败时保留双方值和原业务说明。 */
    public static void equal(Object first, Object second, String message) {
        if (!java.util.Objects.equals(first, second))
            throw new net.minecraft.gametest.framework.GameTestAssertException(message + ": " + first + " != " + second);
    }
}
