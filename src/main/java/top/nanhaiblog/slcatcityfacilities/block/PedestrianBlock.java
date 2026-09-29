package top.nanhaiblog.slcatcityfacilities.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** 人行灯只允许熄灭、红灯和绿灯，不提供机动车图案。 */
//? if >=1.21.11 {
@org.jspecify.annotations.NullMarked
//?}
public final class PedestrianBlock extends MountedSignalBlock {
    private final float countdownY;
    public static final EnumProperty<SignalPhase> PHASE = EnumProperty.create("phase", SignalPhase.class, SignalPhase.OFF, SignalPhase.RED, SignalPhase.GREEN);

    /** 使用原模型边界建立碰撞体，默认熄灭并保留自由安装位置。 */
    public PedestrianBlock(Properties properties) {
        this(properties, 0);
    }

    /** 指定双位倒计时中心高度（模型单位）；零表示不带数显的原款。 */
    public PedestrianBlock(Properties properties, float countdownY) {
        super(properties, Block.box(4.8, 2.5, 3.5, 11.2, 13.5, 10.5));
        this.countdownY = countdownY;
        registerDefaultState(defaultBlockState().setValue(PHASE, SignalPhase.OFF));
    }

    /** 返回该款式固定的数字中心高度，供客户端按源模型位置绘制。 */
    public float countdownY() { return countdownY; }

    /** 仅注册设备实际支持的属性，避免无效图案或灯色组合。 */
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PHASE);
    }
}
