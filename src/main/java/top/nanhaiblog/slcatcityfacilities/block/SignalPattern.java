package top.nanhaiblog.slcatcityfacilities.block;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** 定义信号灯图案，序列化名称与资源模型一致。 */
public enum SignalPattern implements StringRepresentable {
    CIRCLE, LEFT, STRAIGHT, RIGHT, UTURN;

    /** 返回稳定的小写状态名称，供方块存档和模型匹配使用。 */
    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
