package top.nanhaiblog.slcatcityfacilities.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 横式和竖式信号灯共用行为，外形由各自资源和碰撞体决定。 */
public class SignalBlock extends MountedSignalBlock {
    public static final EnumProperty<SignalPattern> PATTERN = EnumProperty.create("pattern", SignalPattern.class);
    public static final EnumProperty<SignalPhase> PHASE = EnumProperty.create("phase", SignalPhase.class);

    /** 默认采用圆盘且全部熄灭，放置不会启动任何自动轮换。 */
    public SignalBlock(Properties properties, VoxelShape northShape) {
        super(properties, northShape);
        registerDefaultState(defaultBlockState().setValue(PATTERN, SignalPattern.CIRCLE)
                .setValue(PHASE, SignalPhase.OFF));
    }

    /** 在公共朝向上追加图案和灯色，使全部设置参与原生状态序列化。 */
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PATTERN, PHASE);
    }
}
