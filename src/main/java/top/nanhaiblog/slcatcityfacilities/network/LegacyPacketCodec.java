//? if <1.21.1 {
/*package top.nanhaiblog.slcatcityfacilities.network;

import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.network.FriendlyByteBuf;

// 旧通道没有 StreamCodec，只封装相同读写函数，所有长度预算仍在原消息内。
public record StreamCodec<B extends FriendlyByteBuf, T>(BiConsumer<T, B> writer, Function<B, T> reader) {
    // 解码调用原消息的有限长度读取，不额外复制缓冲区。
    public T decode(B buffer) { return reader.apply(buffer); }
    // 编码保留原字段次序、编码与预算检查。
    public void encode(B buffer, T value) { writer.accept(value, buffer); }
}
*///?}
