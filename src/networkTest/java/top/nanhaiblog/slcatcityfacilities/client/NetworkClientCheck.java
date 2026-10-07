package top.nanhaiblog.slcatcityfacilities.client;
import net.minecraft.client.Minecraft;
import top.nanhaiblog.slcatcityfacilities.NetworkFixture;
import top.nanhaiblog.slcatcityfacilities.control.TimingPlan;
import top.nanhaiblog.slcatcityfacilities.network.PlanTransfer;
/** 使用生产页面会话完成真实分块上传和服务端重开下载，不模拟收发回调。 */
public final class NetworkClientCheck {
    private static int phase, ticks;
    private static boolean readySent;
    private static TimingPlan uploaded;
    private static long editorOpened;
    /** 客户端事件入口无需实例。 */
    private NetworkClientCheck() {}
    /** 显式道路模式检查世界订阅；默认真实配置页静置七十秒后验证上传、下载与续期。 */
    public static void tick() {
        if(Boolean.getBoolean("roadNetworkTests")){RoadNetworkClient.tick();return;}
        if(Boolean.getBoolean("parkingNetworkObserver")){ParkingNetworkObserver.tick();return;}
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) return;
        if(phase==2){ParkingNetworkClient.tick();return;}
        try {
            // 等原生进世界页面关闭后再开始，避免加载页面覆盖服务端打开的配置页。
            if (!readySent) {
                if (minecraft.screen != null || minecraft.getOverlay() != null) return;
                minecraft.player.connection.sendCommand("signal_network_ready"); readySent = true;
            }
            if (++ticks > 4000) throw new AssertionError("Network editor round trip timed out");
            if (!(minecraft.screen instanceof ModernScreen screen)) return;
            if (!screen.session.error.isEmpty()) throw new AssertionError(screen.session.error);
            if (!(screen instanceof ControllerScreen)) return;
            var device = screen.session.device;
            if (phase == 0) {
                if (editorOpened == 0) editorOpened = System.nanoTime();
                if (System.nanoTime() - editorOpened < 70_000_000_000L) return;
                var group = java.util.UUID.fromString(device.getAsJsonArray("presetIds").get(0).getAsString());
                uploaded = NetworkFixture.plan(group);
                if (uploaded.encode().length() <= PlanTransfer.CHUNK_BYTES * 2) throw new AssertionError("Fixture does not exercise multiple chunks");
                phase = 1; screen.session.savePlan(uploaded, true, true, false);
            } else if (device.get("revision").getAsLong() > 0) {
                var bytes = uploaded.encode().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                if (device.get("bytes").getAsInt() != bytes.length || !device.get("hash").getAsString().equals(PlanTransfer.digest(bytes))
                        || !device.get("running").getAsBoolean() || !device.get("yellowFlash").getAsBoolean())
                    throw new AssertionError("Downloaded plan differs from uploaded bytes or flags");
                System.out.println("PASS signal editor: 70-second idle, multi-chunk upload and reopened download");
                phase = 2;
            }
        } catch (Throwable error) { phase = 2; error.printStackTrace(); NetworkFixture.result("client", "FAIL network: " + error); minecraft.stop(); }
    }
}
