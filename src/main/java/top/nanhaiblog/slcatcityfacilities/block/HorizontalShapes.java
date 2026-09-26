//? if <1.21.11 {
/*package top.nanhaiblog.slcatcityfacilities.block;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

// 旧游戏缺少水平旋转工具，按方块中心旋转原北向体素盒。
public final class HorizontalShapes {
    // 仅在方块构造时计算，不保存任何世界状态。
    private HorizontalShapes() {}
    // 北向原形不改写，其余三向按原生中心四分之一圈旋转。
    public static Map<Direction, VoxelShape> rotate(VoxelShape north) {
        Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
        shapes.put(Direction.NORTH, north);
        VoxelShape current = north;
        for (Direction direction : new Direction[]{Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            VoxelShape[] rotated = {Shapes.empty()};
            current.forAllBoxes((x0, y0, z0, x1, y1, z1) ->
                    rotated[0] = Shapes.or(rotated[0], Shapes.box(1 - z1, y0, x0, 1 - z0, y1, x1)));
            current = rotated[0].optimize(); shapes.put(direction, current);
        }
        return Map.copyOf(shapes);
    }
}
*///?}
