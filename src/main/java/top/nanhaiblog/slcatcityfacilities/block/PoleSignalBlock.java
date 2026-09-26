package top.nanhaiblog.slcatcityfacilities.block;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks;

/** 杆体所在格的竖灯安装态，仅复用现有灯实体；没有独立物品，也不额外生成灯具。 */
public final class PoleSignalBlock extends SignalBlock {
    private static final Map<Direction, VoxelShape> POLE = Shapes.rotateHorizontal(DoublePoleBlock.northShape());

    /** 沿用普通竖灯尺寸和控制属性，实际安装位置由已有位移枚举决定。 */
    public PoleSignalBlock(Properties properties) { super(properties, Block.box(4.8, 0, 3.5, 11.2, 16, 10.5)); }

    /** 合并同一格中的杆体和该盏灯，让原生射线、碰撞和选择框覆盖真实可见几何。 */
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.or(super.getShape(state, level, pos, context), POLE.get(state.getValue(FACING)));
    }

    /** 拆这盏灯时恢复空杆，原生挖掘继续负责单个竖灯掉落；另一盏的实体与配置不受影响。 */
    //? if neoforge {
    @Override
    //?}
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
            //? if >=1.21.11
            ItemStack toolStack,
            boolean willHarvest, FluidState fluid) {
        return level.setBlock(pos, TrafficBlocks.DOUBLE_SIGNAL_POLE.get().defaultBlockState()
                .setValue(FACING, state.getValue(FACING)), Block.UPDATE_ALL);
    }

    /** 选取或显示该安装态时仍使用现有竖灯物品，避免出现额外灯具种类。 */
    @Override
    public Item asItem() { return TrafficBlocks.VERTICAL.get().asItem(); }
}
