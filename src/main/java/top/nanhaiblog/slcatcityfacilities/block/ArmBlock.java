package top.nanhaiblog.slcatcityfacilities.block;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 横杆按点击的侧面沿轴线延伸，避免面向端面放置时转成直角。 */
public final class ArmBlock extends FacilityBlock {
    /** 复用公共形状与旋转逻辑，北向原模型的长轴为东西方向。 */
    public ArmBlock(Properties properties, VoxelShape northShape) {
        super(properties, northShape);
    }

    /** 点击侧面时沿该面的法线布置；点击顶底面时沿玩家视线的水平轴布置。 */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction.Axis axis = context.getClickedFace().getAxis();
        if (axis == Direction.Axis.Y) {
            axis = context.getHorizontalDirection().getAxis();
        }
        return defaultBlockState().setValue(FACING,
                axis == Direction.Axis.X ? Direction.NORTH : Direction.EAST);
    }
}
