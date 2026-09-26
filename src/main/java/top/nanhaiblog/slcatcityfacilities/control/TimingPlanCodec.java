package top.nanhaiblog.slcatcityfacilities.control;

import java.util.Set;
import java.util.UUID;
import top.nanhaiblog.slcatcityfacilities.control.TimingPlan.Stage;

/** 保存阶段方案的游戏序列化边界，字段、顺序与校验沿用基线。 */
public final class TimingPlanCodec {
    /** 仅持有不可变编解码器，不创建状态对象。 */
    private TimingPlanCodec() {}
    private static final com.mojang.serialization.Codec<UUID> ID_CODEC = com.mojang.serialization.Codec.STRING.xmap(UUID::fromString, UUID::toString);
    private static final com.mojang.serialization.Codec<Stage> STAGE_CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(i -> i.group(
            ID_CODEC.fieldOf("id").forGetter(Stage::id),
            com.mojang.serialization.Codec.INT.fieldOf("seconds").forGetter(Stage::seconds),
            ID_CODEC.listOf().xmap(Set::copyOf, ids -> ids.stream().sorted().toList()).fieldOf("groups").forGetter(Stage::greenGroups)).apply(i, Stage::new));
    public static final com.mojang.serialization.Codec<TimingPlan> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(i -> i.group(
            STAGE_CODEC.listOf().fieldOf("stages").forGetter(TimingPlan::stages),
            com.mojang.serialization.Codec.INT.fieldOf("yellow").forGetter(TimingPlan::yellow),
            com.mojang.serialization.Codec.INT.fieldOf("clearance").forGetter(TimingPlan::clearance)).apply(i, TimingPlan::new));
}
