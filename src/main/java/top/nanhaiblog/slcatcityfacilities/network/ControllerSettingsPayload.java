package top.nanhaiblog.slcatcityfacilities.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import top.nanhaiblog.slcatcityfacilities.SLCatCityFacilities;

/** 阶段表配置消息；长度上限在解码时限制，业务边界由服务端配时解析器验证。 */
public record ControllerSettingsPayload(BlockPos pos, String plan, int yellow, int clearance, boolean running, boolean yellowFlash) implements CustomPacketPayload {
    public static final Type<ControllerSettingsPayload> TYPE = new Type<>(top.nanhaiblog.slcatcityfacilities.compat.Ids.of(SLCatCityFacilities.MODID, "controller_settings"));
    public static final StreamCodec<FriendlyByteBuf, ControllerSettingsPayload> STREAM_CODEC = CustomPacketPayload.codec(ControllerSettingsPayload::write, ControllerSettingsPayload::read);
    /** 普通配时调用默认关闭全路段黄闪。 */
    public ControllerSettingsPayload(BlockPos pos, String plan, int yellow, int clearance, boolean running) {
        this(pos, plan, yellow, clearance, running, false);
    }
    /** 按固定顺序读取有限长度字段，不接受任意方块数据。 */
    private static ControllerSettingsPayload read(FriendlyByteBuf buffer) {
        return new ControllerSettingsPayload(buffer.readBlockPos(), buffer.readUtf(256), buffer.readVarInt(), buffer.readVarInt(), buffer.readBoolean(), buffer.readBoolean());
    }
    /** 编码位置、阶段及控制参数。 */
    private void write(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(pos); buffer.writeUtf(plan, 256); buffer.writeVarInt(yellow); buffer.writeVarInt(clearance); buffer.writeBoolean(running); buffer.writeBoolean(yellowFlash);
    }
    /** 返回注册的消息标识。 */
    @Override
    public Type<ControllerSettingsPayload> type() { return TYPE; }
}
