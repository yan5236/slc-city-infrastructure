package top.nanhaiblog.slcatcityfacilities;
import java.util.*;
import top.nanhaiblog.slcatcityfacilities.control.TimingPlan;
/** 确定性长方案用于真实客户端和服务端字节、阶段身份与持久状态比较。 */
public final class NetworkFixture {
    /** 固定夹具没有运行时状态。 */
    private NetworkFixture() {}
    /** 生成超过两个传输块的合法方案，各阶段身份在两端完全一致。 */
    public static TimingPlan plan(UUID group) {
        var stages = new ArrayList<TimingPlan.Stage>();
        for (int i = 0; i < 384; i++) stages.add(new TimingPlan.Stage(new UUID(17, i), 21 + i % 3, i % 2 == 0 ? Set.of(group) : Set.of()));
        return new TimingPlan(stages, 3, 2);
    }
    /** 保存机器可判定结果，错误不能被正常客户端退出状态掩盖。 */
    public static void result(String side, String text) {
        try { java.nio.file.Files.writeString(java.nio.file.Path.of(side + "-network-result.txt"), text); }
        catch (java.io.IOException error) { throw new IllegalStateException(error); }
        System.out.println(text);
    }
}
