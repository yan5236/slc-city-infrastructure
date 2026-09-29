package top.nanhaiblog.slcatcityfacilities.parking;

import net.minecraft.server.MinecraftServer;

/** 原生服务器循环的计时采样；暂停循环同样采样，因此恢复时不会补算暂停间隔。 */
public final class ParkingClock {
    private long previousNanos;
    private long remainder;
    private boolean initialized;
    private boolean running;
    /** 为每个服务器实例创建独立采样器，不跨存档共享时钟。 */
    public ParkingClock() {}
    /** 每次服务器循环结束调用；低 TPS 使用实际纳秒差，首刻或暂停后的首刻不补时间。 */
    public void sample(MinecraftServer server, long before, long nanos) {
        boolean advanced = server.overworld().getGameTime() != before;
        long delta = elapsed(advanced,nanos);
        if (!advanced) return;
        var storage = ParkingStorage.get(server.overworld());
        storage.advance(delta, server);
    }
    /** 用单调纳秒计算运行增量；保留亚毫秒余数，暂停及首次采样不计入上一间隔，供确定性回归调用。 */
    public long elapsed(boolean advanced,long nanos) {
        long delta=initialized && running && advanced?Math.max(0,nanos-previousNanos):0;
        previousNanos=nanos;running=advanced;initialized=true;
        long total=Math.addExact(delta,remainder);remainder=total%1_000_000;return total/1_000_000;
    }
}
