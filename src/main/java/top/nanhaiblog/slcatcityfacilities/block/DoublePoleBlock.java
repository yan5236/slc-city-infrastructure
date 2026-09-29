package top.nanhaiblog.slcatcityfacilities.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 格中心单根竖杆；左右等长横撑仅提供安装位置，空杆不包含任何灯具。 */
public final class DoublePoleBlock extends FacilityBlock {
    /** 初始化与普通机动车立柱同轴的杆体，不再占用左右相邻格。 */
    public DoublePoleBlock(Properties properties) { super(properties, northShape()); }

    /** 返回原杆截面和两道对称横撑，供空杆和带灯杆共用同一几何契约。 */
    public static VoxelShape northShape() {
        return Shapes.or(Block.box(6.6, 0, 6.6, 9.4, 16, 9.4),
                Block.box(2.9, 2.4, 6.2, 13.1, 3.6, 7.3),
                Block.box(2.9, 12.4, 6.2, 13.1, 13.6, 7.3));
    }

    /** 沿已有双灯杆或带灯杆顶底面续接时保持原朝向；原生放置失败返回空，其余按玩家朝向。 */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null) return null;
        if (context.getClickedFace().getAxis().isVertical() && !context.replacingClickedOnBlock()) {
            var support = context.getLevel().getBlockState(context.getClickedPos().relative(context.getClickedFace().getOpposite()));
            if (support.getBlock() instanceof DoublePoleBlock || support.getBlock() instanceof PoleSignalBlock)
                return state.setValue(FACING, support.getValue(FACING));
        }
        return state;
    }
}
