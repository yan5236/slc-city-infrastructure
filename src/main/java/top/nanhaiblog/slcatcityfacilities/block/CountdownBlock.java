package top.nanhaiblog.slcatcityfacilities.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** 双位屏保存手动数字和灯色，数字范围为零至九十九。 */
//? if >=1.21.11 {
@org.jspecify.annotations.NullMarked
//?}
public final class CountdownBlock extends MountedSignalBlock {
    public static final EnumProperty<SignalPhase> PHASE = SignalBlock.PHASE;
    public static final IntegerProperty NUMBER = IntegerProperty.create("number", 0, 99);

    /** 使用原模型边界建立碰撞体，默认熄灭并保留自由安装位置。 */
    public CountdownBlock(Properties properties) {
        super(properties, Block.box(1.9, 2, 3.8, 14.1, 14, 10.5));
        registerDefaultState(defaultBlockState().setValue(PHASE, SignalPhase.OFF).setValue(NUMBER, 0));
    }

    /** 仅注册设备实际支持的属性，避免无效图案或灯色组合。 */
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PHASE, NUMBER);
    }
}
