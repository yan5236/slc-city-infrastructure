package top.nanhaiblog.slcatcityfacilities.client;
//? if fabric {
/*import top.nanhaiblog.slcatcityfacilities.platform.fabric.client.ClientTransport;
*///?} else {
import top.nanhaiblog.slcatcityfacilities.platform.neoforge.client.ClientTransport;
//?}


import com.google.gson.*;
import java.util.*;
import java.util.function.Consumer;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import top.nanhaiblog.slcatcityfacilities.control.TimingPlan;
import top.nanhaiblog.slcatcityfacilities.network.*;

/** 单次设备编辑的客户端传输状态，页面共享草稿但不共享全局业务数据。 */
public final class EditorSession {
    public final UUID token;
    public final BlockPos pos;
    public JsonObject device;
    public String error = "";
    public boolean busy;
    private int idleTicks;
    public final Map<UUID, net.minecraft.network.chat.Component> groupNames = new HashMap<>();
    private final Map<UUID, Consumer<JsonObject>> pending = new HashMap<>();
    /** 初始化服务端快照，令牌只用于本次设备会话。 */
    public EditorSession(UUID token, JsonObject data) { this.token = token; device = data; pos = BlockPos.of(data.get("pos").getAsLong()); }
    /** 道路世界输入先接收结果与快照；普通编辑响应只交给当前页面的相同会话，丢弃过期回调。 */
    public static void receive(ConfigResponse response) {
        RoadInput.receive(response);
        if (RoadClient.receive(response)) return;
        var minecraft = Minecraft.getInstance();
        if (response.action().equals("open")) {
            var session = new EditorSession(response.session(), JsonParser.parseString(response.data()).getAsJsonObject());
            minecraft.setScreen(new LoadingScreen(session)); session.load(); return;
        }
        if (minecraft.screen instanceof ModernScreen screen && screen.session.token.equals(response.session())) {
            if (response.action().equals("catalogChanged")) { screen.catalogChanged(); return; }
            screen.session.accept(response);
        }
        if (minecraft.screen instanceof ModelVariantScreen screen && screen.session.token.equals(response.session())) screen.session.accept(response);
    }
    /** 注册请求回调，失败时保留草稿并结束忙碌状态。 */
    public UUID request(String action, JsonObject data, Consumer<JsonObject> success) {
        UUID id = UUID.randomUUID(); pending.put(id, success); error = "";
        ClientTransport.send(new ConfigRequest(token, id, action, data.toString()));
        return id;
    }
    /** 取消过期页面回调，迟到错误也不能覆盖新查询状态。 */
    public void cancel(UUID request) { if (request != null) pending.remove(request); }
    /** 当前页面每刻调用；每十秒续期一次，不注册回调、清除错误或改动草稿及忙碌状态。 */
    public void keepAlive() {
        if (++idleTicks < 200) return;
        idleTicks = 0;
        if (Minecraft.getInstance().getConnection() != null)
            ClientTransport.send(new ConfigRequest(token, UUID.randomUUID(), "keepAlive", "{}"));
    }
    /** 已被更新搜索替代的回调仍可接收，但由查询代次决定是否使用数据。 */
    private void accept(ConfigResponse response) {
        var callback = pending.remove(response.request()); if (callback == null) return;
        JsonObject data = JsonParser.parseString(response.data()).getAsJsonObject();
        if (response.action().equals("error")) { error = data.get("error").getAsString(); busy = false; return; }
        callback.accept(data);
    }
    /** 根据设备种类打开信号或通用模型页面，长方案逐块读取且核对摘要。 */
    public void load() {
        switch(device.get("kind").getAsString()) {
            case "road_sign" -> {Minecraft.getInstance().setScreen(new SignScreen(this));return;}
            case "road" -> {RoadClient.draft(token,device);Minecraft.getInstance().setScreen(new RoadScreen(this));return;}
            case "recognizer" -> {Minecraft.getInstance().setScreen(new RecognizerScreen(this));return;}
            case "parking" -> {Minecraft.getInstance().setScreen(new ParkingServerScreen(this));return;}
            case "plate" -> {Minecraft.getInstance().setScreen(new PlateScreen(this));return;}
            default -> {}
        }
        if (device.get("kind").getAsString().equals("signal")) { Minecraft.getInstance().setScreen(new SignalScreen(this)); return; }
        if (device.get("kind").getAsString().equals("model")) { Minecraft.getInstance().setScreen(new ModelVariantScreen(this)); return; }
        busy = true; download(new ByteArrayOutputStream());
    }
    /** 每次仅请求一块，避免大方案把客户端消息队列一次填满。 */
    private void download(ByteArrayOutputStream bytes) {
        request("download", object("offset", bytes.size()), result -> {
            bytes.writeBytes(Base64.getDecoder().decode(result.get("chunk").getAsString()));
            if (!result.get("done").getAsBoolean()) { download(bytes); return; }
            byte[] value = bytes.toByteArray(); busy = false;
            if (value.length != device.get("bytes").getAsInt() || !PlanTransfer.digest(value).equals(device.get("hash").getAsString())) {
                error = "error.slcatcityfacilities.download_incomplete"; return;
            }
            try { Minecraft.getInstance().setScreen(new ControllerScreen(this, TimingPlan.decode(new String(value, StandardCharsets.UTF_8)))); }
            catch (IllegalArgumentException invalid) { error = "error.slcatcityfacilities.invalid_plan"; }
        });
    }
    /** 刷新仅在用户确认覆盖草稿后调用。 */
    public void refresh() {
        busy = true; request("refresh", new JsonObject(), data -> { device = data; load(); });
    }
    /** 上传草稿时先建立传输，再顺序发送块；最终成功响应才关闭页面。 */
    public void savePlan(TimingPlan plan, boolean running, boolean flash, boolean preset) {
        if (busy) return;
        byte[] bytes = plan.encode().getBytes(StandardCharsets.UTF_8); busy = true;
        request("begin", object("revision", device.get("revision").getAsLong()), ignored -> upload(bytes, 0, running, flash, preset));
    }
    /** 分块采用确认后发送下一块，失败不会继续提交。 */
    private void upload(byte[] bytes, int offset, boolean running, boolean flash, boolean preset) {
        if (offset < bytes.length) {
            int end = Math.min(offset + PlanTransfer.CHUNK_BYTES, bytes.length);
            request("chunk", object("sequence", offset / PlanTransfer.CHUNK_BYTES, "chunk", Base64.getEncoder().encodeToString(Arrays.copyOfRange(bytes, offset, end))),
                    ignored -> upload(bytes, end, running, flash, preset));
        } else request("commit", object("revision", device.get("revision").getAsLong(), "bytes", bytes.length,
                "hash", PlanTransfer.digest(bytes), "running", running, "yellowFlash", flash, "preset", preset), ignored -> Minecraft.getInstance().setScreen(null));
    }
    /** 构造小请求对象，不手工拼接需要转义的用户名称。 */
    public static JsonObject object(Object... pairs) {
        JsonObject value = new JsonObject();
        for (int i = 0; i < pairs.length; i += 2) {
            String key = (String) pairs[i]; Object item = pairs[i + 1];
            if (item instanceof Boolean b) value.addProperty(key, b);
            else if (item instanceof Number n) value.addProperty(key, n);
            else value.addProperty(key, item.toString());
        }
        return value;
    }
}
