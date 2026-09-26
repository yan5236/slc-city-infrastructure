package top.nanhaiblog.slcatcityfacilities.network;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** 单个方案上传缓冲，按实收字节计费，校验顺序与摘要后才能提交。 */
public final class PlanTransfer {
    public static final int CHUNK_BYTES = 12 * 1024;
    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private int next;
    /** 按序追加有限块，不按客户端声明的总数预分配内存。 */
    public void append(int sequence, byte[] block, long remainingBudget) {
        if (sequence != next || block.length == 0 || block.length > CHUNK_BYTES || block.length * 8L > remainingBudget)
            throw new IllegalArgumentException("error.slcatcityfacilities.transfer_order_budget");
        bytes.writeBytes(block); next++;
    }
    /** 估计原字节、解码字符串及对象开销，传输预算不等于阶段数量上限。 */
    public long charge() { return bytes.size() * 8L; }
    /** 摘要与字节数必须同时匹配，缺块或截断不能变为有效方案。 */
    public String finish(int size, String hash) {
        byte[] value = bytes.toByteArray();
        if (size != value.length || !digest(value).equals(hash)) throw new IllegalArgumentException("error.slcatcityfacilities.transfer_incomplete");
        return new String(value, StandardCharsets.UTF_8);
    }
    /** 生成完整内容摘要，用于检测丢块和中途替换。 */
    public static String digest(byte[] value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value)); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
