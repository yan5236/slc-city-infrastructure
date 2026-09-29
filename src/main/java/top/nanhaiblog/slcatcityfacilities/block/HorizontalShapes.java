package top.nanhaiblog.slcatcityfacilities.block;

import java.util.EnumMap;
import java.util.Map;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 旧游戏缺少原生水平旋转工具时使用；新目标保留此类以避免条件注释产生 IDEA 误报。
 */
public final class HorizontalShapes {
    /**
     * 工具类不实例化，旋转计算仅由静态入口执行。
     */
    private HorizontalShapes() {
    }

    /**
     * 输入北向体素形状，绕方块中心逐次旋转并返回四个水平方向的不可变形状映射。
     */
    public static Map<Direction, VoxelShape> rotate(VoxelShape north) {
        Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
        shapes.put(Direction.NORTH, north);
        VoxelShape current = north;
        for (Direction direction : new Direction[]{Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            VoxelShape[] rotated = {Shapes.empty()};
            current.forAllBoxes((x0, y0, z0, x1, y1, z1) ->
                    rotated[0] = Shapes.or(rotated[0], Shapes.box(1 - z1, y0, x0, 1 - z0, y1, x1)));
            current = rotated[0].optimize();
            shapes.put(direction, current);
        }
        return Map.copyOf(shapes);
    }
}
