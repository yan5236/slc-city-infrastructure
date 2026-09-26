package top.nanhaiblog.slcatcityfacilities.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import top.nanhaiblog.slcatcityfacilities.SLCatCityFacilities;
import top.nanhaiblog.slcatcityfacilities.block.SignalPattern;
import top.nanhaiblog.slcatcityfacilities.block.SignalPhase;

/** 携带目标位置、设备类型与选项编号；双位屏复用选项字段传递数字；服务端发送初始设置，客户端提交编辑结果。 */
public record SignalSettingsPayload(BlockPos pos, int pattern, int phase, int kind, int group, int flags, boolean linked, boolean yellowFlash) implements CustomPacketPayload {
    public static final Type<SignalSettingsPayload> TYPE = new Type<>(
            top.nanhaiblog.slcatcityfacilities.compat.Ids.of(SLCatCityFacilities.MODID, "signal_settings"));
    public static final StreamCodec<FriendlyByteBuf, SignalSettingsPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SignalSettingsPayload::write, SignalSettingsPayload::read);

    /** 既有设置调用默认不开启黄闪，保持旧测试与普通配置入口的含义。 */
    public SignalSettingsPayload(BlockPos pos, int pattern, int phase, int kind, int group, int flags, boolean linked) {
        this(pos, pattern, phase, kind, group, flags, linked, false);
    }

    /** 兼容已有设备设置调用，新增显示配置默认关闭。 */
    public SignalSettingsPayload(BlockPos pos, int pattern, int phase, int kind) {
        this(pos, pattern, phase, kind, 0, 0, false);
    }

    /** 保留机动车配置调用方式，设备类型固定为零。 */
    public SignalSettingsPayload(BlockPos pos, int pattern, int phase) {
        this(pos, pattern, phase, 0);
    }

    /** 从消息读取原始编号，合法性留给处理入口统一检查，避免直接索引枚举。 */
    private static SignalSettingsPayload read(FriendlyByteBuf buffer) {
        return new SignalSettingsPayload(buffer.readBlockPos(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readBoolean(), buffer.readBoolean());
    }

    /** 编码位置、设备选项、组号、显示标志及连接提示，不传输任意方块数据。 */
    private void write(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(pos);
        buffer.writeVarInt(pattern);
        buffer.writeVarInt(phase);
        buffer.writeVarInt(kind);
        buffer.writeVarInt(group);
        buffer.writeVarInt(flags);
        buffer.writeBoolean(linked);
        buffer.writeBoolean(yellowFlash);
    }

    /** 校验组号、显示标志及设备选项，拒绝未知类型、越界数字和人行黄灯。 */
    public boolean hasValidOptions() {
        return (!yellowFlash || kind == 0) && group >= 0 && group < 8 && flags >= 0 && flags <= 15 && phase >= 0 && phase < SignalPhase.values().length && switch (kind) {
            case 0 -> pattern >= 0 && pattern < SignalPattern.values().length;
            case 1 -> pattern == 0 && phase != SignalPhase.YELLOW.ordinal();
            case 2 -> pattern >= 0 && pattern <= 99;
            default -> false;
        };
    }

    /** 返回本模组的配置消息类型。 */
    @Override
    public Type<SignalSettingsPayload> type() {
        return TYPE;
    }
}
