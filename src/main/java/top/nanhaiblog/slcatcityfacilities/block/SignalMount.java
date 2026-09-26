package top.nanhaiblog.slcatcityfacilities.block;

import java.util.Locale;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.AABB;

/** 记录现有杆件各安装面的平移量，单位为模型像素；资源生成器复用这些常量。 */
public enum SignalMount implements StringRepresentable {
    NONE(0),
    FLUSH(5.5),
    BASE(10),
    POST(12.1),
    SLIM_POST(12.7),
    ARM(12.5),
    JOINT_SIDE(11.7),
    JOINT_END(11.95),
    DOUBLE_LEFT(11.7, 4.5),
    DOUBLE_RIGHT(11.7, -4.5),
    PAIR_FRONT_LEFT(11.7, -3.5),
    PAIR_FRONT_RIGHT(11.7, 3.5),
    PAIR_ROOT_LEFT(-4.3, -3.5),
    PAIR_ROOT_RIGHT(-4.3, 3.5);

    private final double offset;
    private final double lateral;

    /** 保存沿灯体背面方向的位移，模型一格为十六个单位。 */
    SignalMount(double offset) {
        this(offset, 0);
    }

    /** 保存背向和横向模型位移，正横向对应朝北模型的正 X。 */
    SignalMount(double offset, double lateral) {
        this.offset = offset;
        this.lateral = lateral;
    }

    /** 返回方块坐标单位的位移，用于碰撞体与模型根变换保持一致。 */
    public double blockOffset() {
        return offset / 16.0;
    }

    /** 返回横向方块位移，供模型、碰撞、数字与连线保持一致。 */
    public double lateralOffset() { return lateral / 16.0; }

    /** 根据杆件实际朝向后的边界求贴合深度；不认识的几何保持独立放置。 */
    public static SignalMount forSurface(AABB bounds, Direction face) {
        double inset = face.getAxisDirection() == Direction.AxisDirection.POSITIVE
                ? 1 - bounds.max(face.getAxis()) : bounds.min(face.getAxis());
        // 相邻杆件所在格从十六开始，原灯背位于十点五，差值就是需要补偿的距离。
        double required = 16 + inset * 16 - 10.5;
        for (SignalMount mount : values()) {
            if (Math.abs(mount.offset - required) < 0.0001) {
                return mount;
            }
        }
        return NONE;
    }

    /** 提供稳定的小写名称，供模型匹配及原生存档使用。 */
    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
