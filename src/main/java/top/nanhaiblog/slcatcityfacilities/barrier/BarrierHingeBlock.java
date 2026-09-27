package top.nanhaiblog.slcatcityfacilities.barrier;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** 折臂关节保留原模型的任意角斜撑，静态五金交由原生方块实体渲染器精确绘制。 */
public final class BarrierHingeBlock extends BarrierRodBlock implements EntityBlock {
    /** 杆身及方向仍复用普通杆节，只有关节五金需要独立渲染载体。 */
    public BarrierHingeBlock(Properties properties) { super(properties,true); }
    /** 创建无 ticker 的五金显示实体，不自动绑定或驱动相邻结构。 */
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new BarrierEntity(pos,state); }
}
