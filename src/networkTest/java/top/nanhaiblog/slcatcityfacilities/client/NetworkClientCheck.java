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
    /** 客户端事件入口无需实例。 */
    private NetworkClientCheck() {}
    /** 验证协议打开页面、上传确认、完整下载摘要以及设备状态一致。 */
    public static void tick() {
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
            if (++ticks > 1000) throw new AssertionError("Network editor round trip timed out");
            if (!(minecraft.screen instanceof ModernScreen screen)) return;
            if (!screen.session.error.isEmpty()) throw new AssertionError(screen.session.error);
            if (!(screen instanceof ControllerScreen)) return;
            var device = screen.session.device;
            if (phase == 0) {
                var group = java.util.UUID.fromString(device.getAsJsonArray("presetIds").get(0).getAsString());
                uploaded = NetworkFixture.plan(group);
                if (uploaded.encode().length() <= PlanTransfer.CHUNK_BYTES * 2) throw new AssertionError("Fixture does not exercise multiple chunks");
                phase = 1; screen.session.savePlan(uploaded, true, true, false);
            } else if (device.get("revision").getAsLong() > 0) {
                var bytes = uploaded.encode().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                if (device.get("bytes").getAsInt() != bytes.length || !device.get("hash").getAsString().equals(PlanTransfer.digest(bytes))
                        || !device.get("running").getAsBoolean() || !device.get("yellowFlash").getAsBoolean())
                    throw new AssertionError("Downloaded plan differs from uploaded bytes or flags");
                System.out.println("PASS signal editor: multi-chunk upload and reopened download");
                phase = 2;
            }
        } catch (Throwable error) { phase = 2; error.printStackTrace(); NetworkFixture.result("client", "FAIL network: " + error); minecraft.stop(); }
    }
}
