package top.nanhaiblog.slcatcityfacilities.item;

import top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import top.nanhaiblog.slcatcityfacilities.block.DoublePoleBlock;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.block.MountedSignalBlock;
import top.nanhaiblog.slcatcityfacilities.block.PoleSignalBlock;
import top.nanhaiblog.slcatcityfacilities.block.SignalMount;
import top.nanhaiblog.slcatcityfacilities.registry.TrafficBlocks;

/** 普通竖灯物品仅在双灯杆上改用对称双安装位，其余放置完整沿用原生行为。 */
public final class PairedSignalItem extends BlockItem {
    /** 仍绑定原竖灯物品身份，不新增或复制灯具。 */
    public PairedSignalItem(Block block, Properties properties) { super(block, properties); }

    /** 按点击的左右位置优先选择空位；点击已装灯时补另一盏，满位或遮挡均不消耗物品。 */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        BlockPos root = context.getClickedPos();
        BlockState clicked = level.getBlockState(root);
        if (clicked.getBlock() instanceof MountedSignalBlock && !(clicked.getBlock() instanceof PoleSignalBlock)) {
            SignalMount mount = clicked.getValue(MountedSignalBlock.MOUNT);
            if (mount == SignalMount.PAIR_FRONT_LEFT || mount == SignalMount.PAIR_FRONT_RIGHT)
                root = root.relative(clicked.getValue(FacilityBlock.FACING).getOpposite());
        }
        BlockState pole = level.getBlockState(root);
        if (!(pole.getBlock() instanceof DoublePoleBlock) && !(pole.getBlock() instanceof PoleSignalBlock))
            return super.useOn(context);
        Direction facing = pole.getValue(FacilityBlock.FACING);
        if (context.getClickedFace() != facing) return InteractionResult.FAIL;
        BlockPos front = root.relative(facing);
        BlockState frontState = level.getBlockState(front);
        boolean rootLeft = pole.getBlock() instanceof PoleSignalBlock
                ? pole.getValue(MountedSignalBlock.MOUNT) == SignalMount.PAIR_ROOT_LEFT
                : frontState.hasProperty(MountedSignalBlock.MOUNT)
                    && frontState.getValue(MountedSignalBlock.MOUNT) == SignalMount.PAIR_FRONT_RIGHT;
        Vec3 hit = context.getClickLocation().subtract(Vec3.atCenterOf(root));
        Direction right = facing.getClockWise();
        boolean preferRoot = (hit.x * right.getStepX() + hit.z * right.getStepZ() >= 0) != rootLeft;
        for (boolean rootSlot : new boolean[]{preferRoot, !preferRoot}) {
            SignalMount mount = rootSlot ? (rootLeft ? SignalMount.PAIR_ROOT_LEFT : SignalMount.PAIR_ROOT_RIGHT)
                    : (rootLeft ? SignalMount.PAIR_FRONT_RIGHT : SignalMount.PAIR_FRONT_LEFT);
            BlockState placed = (rootSlot ? TrafficBlocks.POLE_SIGNAL.get() : getBlock()).defaultBlockState()
                    .setValue(FacilityBlock.FACING, facing).setValue(MountedSignalBlock.MOUNT, mount);
            var placement = new Placement(context, root, rootSlot ? root : front, placed, rootSlot);
            if (placement.canPlace()) return super.place(placement);
        }
        return InteractionResult.FAIL;
    }

    /** 安装态由上面的已校验槽位确定，仍调用原生生存条件与实体碰撞检查。 */
    @Override
    protected BlockState getPlacementState(BlockPlaceContext context) {
        if (context instanceof Placement placement)
            return canPlace(context, placement.state) ? placement.state : null;
        return super.getPlacementState(context);
    }

    /** 明确目标格的放置上下文，只允许空槽或把空杆升级为带一盏灯的杆，禁止覆盖其他方块。 */
    private static final class Placement extends BlockPlaceContext {
        private final BlockPos root;
        private final BlockState state;
        private final boolean rootSlot;

        /** 保留玩家、物品、手和点击位置，让原生放置负责扣物品、声音及方块实体创建。 */
        private Placement(UseOnContext source, BlockPos root, BlockPos target, BlockState state, boolean rootSlot) {
            super(source.getLevel(), source.getPlayer(), source.getHand(), source.getItemInHand(),
                    new BlockHitResult(source.getClickLocation(), source.getClickedFace(), target, false));
            this.root = root;
            this.state = state;
            this.rootSlot = rootSlot;
            replaceClicked = true;
        }

        /** 重定位后重新检查两处权限、已加载区块和实际占位，失败时不改杆体或灯具。 */
        @Override
        public boolean canPlace() {
            var level = getLevel();
            var player = getPlayer();
            BlockPos target = getClickedPos();
            if (!LoadedChunks.contains(level, root) || !LoadedChunks.contains(level, target) || !level.getWorldBorder().isWithinBounds(target)) return false;
            if (player != null && (!level.mayInteract(player, root) || !level.mayInteract(player, target)
                    || !player.mayUseItemAt(target, getClickedFace(), getItemInHand()))) return false;
            BlockState existing = level.getBlockState(target);
            return rootSlot ? existing.getBlock() instanceof DoublePoleBlock : existing.canBeReplaced(this);
        }
    }
}
