//? if <1.21.1 {
/*package top.nanhaiblog.slcatcityfacilities.network;

import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;

// 仅在旧通道保留载荷的稳定身份，不模仿或加载不存在的原生网络类型。
public interface CustomPacketPayload {
    // 标识与现代载荷一致，旧加载器直接作为通道 ID 使用。
    record Type<T extends CustomPacketPayload>(Identifier id) {}
    // 返回消息所属通道，具体收发由平台适配器负责。
    Type<? extends CustomPacketPayload> type();
    // 复用消息原有编解码函数，避免每个版本复制协议。
    static <B extends FriendlyByteBuf, T> StreamCodec<B, T> codec(BiConsumer<T, B> writer, Function<B, T> reader) {
        return new StreamCodec<>(writer, reader);
    }
}
*///?}
