package top.nanhaiblog.slcatcityfacilities.network;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import top.nanhaiblog.slcatcityfacilities.SLCatCityFacilities;

/** 服务端结果有限信封；正文按实际编码字节限制，长方案另行分块。 */
public record ConfigResponse(UUID session, UUID request, String action, String data) implements CustomPacketPayload {
    public static final Type<ConfigResponse> TYPE = new Type<>(top.nanhaiblog.slcatcityfacilities.compat.Ids.of(SLCatCityFacilities.MODID, "config_response"));
    public static final StreamCodec<FriendlyByteBuf, ConfigResponse> STREAM_CODEC = CustomPacketPayload.codec(ConfigResponse::write, ConfigResponse::read);
    /** 解码前限制字节数组，防止恶意声明长度触发无界分配。 */
    private static ConfigResponse read(FriendlyByteBuf buffer) {
        return new ConfigResponse(buffer.readUUID(), buffer.readUUID(), buffer.readUtf(32), new String(buffer.readByteArray(24 * 1024), StandardCharsets.UTF_8));
    }
    /** 编码小信封，给平台包头留出余量。 */
    private void write(FriendlyByteBuf buffer) {
        byte[] content = data.getBytes(StandardCharsets.UTF_8);
        if (content.length > 24 * 1024) throw new IllegalArgumentException("Configuration packet too large");
        buffer.writeUUID(session); buffer.writeUUID(request); buffer.writeUtf(action, 32); buffer.writeByteArray(content);
    }
    /** 返回注册类型。 */
    @Override public Type<ConfigResponse> type() { return TYPE; }
}
