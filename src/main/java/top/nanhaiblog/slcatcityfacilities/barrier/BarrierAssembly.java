package top.nanhaiblog.slcatcityfacilities.barrier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 玩家拼装的杆链；长度来自实际方块，显示与分格碰撞使用同一关节变换。 */
public final class BarrierAssembly {
    public static final BarrierAssembly CONNECTOR = new BarrierAssembly(0, 0, false, 1);
    public static final BarrierAssembly FOLD_CONNECTOR = new BarrierAssembly(0, 0, true, 1);
    public static final BarrierAssembly HINGE = new BarrierAssembly(0, 0, false, 2);
    public final int length;
    public final int joint;
    public final List<BarrierGeometry.Bone> bones;
    private final int mode;
    private BarrierAssembly mirrored;

    /** 构造完整杆链；带关节时自动启用原模型的平行连杆机构。 */
    public BarrierAssembly(int length, int joint) { this(length, joint, joint > 0, 0); }
    /** 按长度、关节、折臂标记和模式构造杆链；mode 为 1 时只绘制短连接，2 时只绘制关节五金；参数越界抛出 IllegalArgumentException。 */
    private BarrierAssembly(int length, int joint, boolean folding, int mode) {
        if (joint < 0 || joint > length) throw new IllegalArgumentException("Invalid barrier chain");
        this.length = length; this.joint = joint; this.mode = mode;
        var list = new ArrayList<BarrierGeometry.Bone>();
        var catalog = BarrierGeometry.MODULAR.bones;
        if (mode != 2 && (length > 0 || mode == 1)) {
            // 旧版目标仍使用 Java 17，不能改用 Java 21 的 List.getFirst。
            //noinspection SequencedCollectionMethodCanBeUsed
            list.add(new BarrierGeometry.Bone("arm", new Vec3(0,18,-5.5), catalog.get(0).cubes()));
            for (int i = 1; i <= length; i++) {
                var cubes = new ArrayList<BarrierGeometry.Cube>();
                for (var cube : catalog.get(1+(i-1)%3).cubes()) cubes.add(translate(cube, new Vec3(8+(i-1)*16.0,0,0)));
                list.add(new BarrierGeometry.Bone(joint > 0 && i >= joint ? "forearm" : "arm", new Vec3(0,18,-5.5), List.copyOf(cubes)));
            }
            // 旧版目标仍使用 Java 17，不能改用 Java 21 的 List.getFirst。
            //noinspection SequencedCollectionMethodCanBeUsed
            var shaft = BarrierGeometry.STRAIGHT.bones.stream().filter(b -> b.name().equals("arm")).findFirst().orElseThrow().cubes().get(0);
            list.add(new BarrierGeometry.Bone("shaft", new Vec3(0,18,-5.5), List.of(translate(shaft,new Vec3(0,0,-.5)))));
        }
        double elbow = 8+(joint-1)*16.0;
        for (var source : BarrierGeometry.FOLDING.bones) {
            if (source.name().equals("linkage_mount") && folding && (length > 0 || mode == 1)) list.add(source);
            if (source.name().equals("linkage") && folding && (length > 0 || mode == 1)) {
                double end = mode == 1 ? 8 : joint > 0 ? elbow : 8+length*16.0;
                var cubes = new ArrayList<BarrierGeometry.Cube>();
                for (var c : source.cubes()) cubes.add(new BarrierGeometry.Cube(c.from(), new Vec3(end,c.to().y,c.to().z), c.pivot(), c.rotation(), c.uv()));
                list.add(new BarrierGeometry.Bone("linkage", source.pivot(), List.copyOf(cubes)));
            }
            if ((joint > 0 || mode == 2) && (source.name().equals("arm") || source.name().equals("forearm"))) {
                var cubes = new ArrayList<BarrierGeometry.Cube>();
                Vec3 shift = mode == 2 ? new Vec3(-32,-16,0) : new Vec3(elbow-24,0,0);
                for (var c : source.cubes().subList(3,source.cubes().size())) cubes.add(translate(c,shift));
                list.add(new BarrierGeometry.Bone(mode == 2 ? "hinge_static" : "hinge_"+source.name(), source.pivot().add(shift), List.copyOf(cubes)));
            }
        }
        bones = List.copyOf(list);
    }
    /** 返回深度镜像的杆链；与反向朝向组合后只改变伸杆左右，轴座仍在主机同一面，缓存避免每帧重建。 */
    public BarrierAssembly mirrored() {
        if (mirrored == null) mirrored = new BarrierAssembly(this);
        return mirrored;
    }
    /** 反射所有立方体的 Z 深度并交换南北贴图；保留合法角点顺序，使法线、碰撞和静态资源一致。 */
    private BarrierAssembly(BarrierAssembly source) {
        length = source.length; joint = source.joint; mode = source.mode;
        var result = new ArrayList<BarrierGeometry.Bone>();
        for (var bone : source.bones) {
            var cubes = new ArrayList<BarrierGeometry.Cube>();
            for (var c : bone.cubes()) {
                var uv = c.uv().clone(); var north = uv[0]; uv[0] = uv[2]; uv[2] = north;
                cubes.add(new BarrierGeometry.Cube(new Vec3(c.from().x,c.from().y,-c.to().z),
                        new Vec3(c.to().x,c.to().y,-c.from().z),new Vec3(c.pivot().x,c.pivot().y,-c.pivot().z),c.rotation(),uv));
            }
            result.add(new BarrierGeometry.Bone(bone.name(),new Vec3(bone.pivot().x,bone.pivot().y,-bone.pivot().z),List.copyOf(cubes)));
        }
        bones = List.copyOf(result); mirrored = source;
    }
    /** 平移源立方体及局部旋转中心，保持原始 UV 和 15 度斜撑角度。 */
    private static BarrierGeometry.Cube translate(BarrierGeometry.Cube c, Vec3 offset) {
        return new BarrierGeometry.Cube(c.from().add(offset),c.to().add(offset),c.pivot().add(offset),c.rotation(),c.uv());
    }
    /** 五金和连杆使用折臂源纹理，其余杆面与主轴沿用直杆源纹理。 */
    public static boolean metal(BarrierGeometry.Bone bone) { return bone.name().startsWith("hinge_") || bone.name().startsWith("linkage"); }
    /** 去除连续杆节的内部端面；短连接的外端由静态第一节封口，避免共面闪烁。 */
    public boolean visibleFace(BarrierGeometry.Bone bone, BarrierGeometry.Cube cube, int face) {
        if (!bone.name().equals("arm") && !bone.name().equals("forearm")) return true;
        double elbow = 8+(joint-1)*16.0;
        if (face == 1) return (mode != 1 && cube.to().x == 8+length*16.0) || (joint > 0 && cube.to().x == elbow);
        if (face == 3) return cube.from().x == 0 || (joint > 0 && cube.from().x == elbow);
        return true;
    }
    /** 先应用源立方体的局部斜撑旋转，再应用所属机构变换；碰撞与显示共用。 */
    public Vec3 transform(BarrierGeometry.Bone bone, BarrierGeometry.Cube cube, Vec3 point, double step) {
        return transform(bone, rotate(point,cube.pivot(),Math.toRadians(cube.rotation())),step);
    }
    /** 近端绕主轴抬升，平行连杆绕上方固定轴座抬升，轴座保持不动，远端夹板及斜撑随水平远臂平移。 */
    public Vec3 transform(BarrierGeometry.Bone bone, Vec3 point, double step) {
        if (bone.name().equals("hinge_static") || bone.name().equals("linkage_mount")) return point;
        double angle = Math.toRadians(BarrierGeometry.STRAIGHT.angle(step));
        double elbow = 8+(joint-1)*16.0;
        if (bone.name().equals("forearm") || bone.name().equals("hinge_forearm"))
            return point.add(elbow*(Math.cos(angle)-1),elbow*Math.sin(angle),0);
        return rotate(point,new Vec3(0,bone.name().equals("linkage") ? 19 : 18,-5.5),angle);
    }
    /** 绕给定轴心在 XY 平面旋转，保留板件的厚度坐标。 */
    private static Vec3 rotate(Vec3 point, Vec3 pivot, double angle) {
        double x=point.x-pivot.x, y=point.y-pivot.y;
        return new Vec3(pivot.x+x*Math.cos(angle)-y*Math.sin(angle),pivot.y+x*Math.sin(angle)+y*Math.cos(angle),point.z);
    }

    /** 将北向模型点转为世界相对坐标，统一四个朝向的旋转约定。 */
    public static Vec3 world(Vec3 point, Direction facing) {
        Direction arm = facing.getClockWise();
        return new Vec3(.5 + (arm.getStepX() * point.x - facing.getStepX() * point.z) / 16,
                point.y / 16, .5 + (arm.getStepZ() * point.x - facing.getStepZ() * point.z) / 16);
    }

    /** 按 step 和 facing 计算本姿态占用格到碰撞形状的映射；杆按 1/8 格裁切，不阻挡扇形空白区域。 */
    public Map<BlockPos, VoxelShape> shapes(double step, Direction facing) {
        Map<BlockPos, VoxelShape> result = new HashMap<>();
        for (var bone : bones) for (var cube : bone.cubes()) {
            double width = cube.to().x - cube.from().x;
            int slices = (int) Math.ceil(width / 2);
            for (int s = 0; s < slices; s++) {
                double x0 = cube.from().x + width * s / slices;
                double x1 = cube.from().x + width * (s + 1) / slices;
                double ax = Double.POSITIVE_INFINITY, ay = ax, az = ax, bx = -ax, by = -ax, bz = -ax;
                for (double x : new double[]{x0, x1}) for (double y : new double[]{cube.from().y, cube.to().y})
                    for (double z : new double[]{cube.from().z, cube.to().z}) {
                        var p = world(transform(bone, cube, new Vec3(x, y, z), step), facing);
                        ax = Math.min(ax, p.x); ay = Math.min(ay, p.y); az = Math.min(az, p.z);
                        bx = Math.max(bx, p.x); by = Math.max(by, p.y); bz = Math.max(bz, p.z);
                    }
                for (int x = (int) Math.floor(ax); x <= Math.floor(bx); x++)
                    for (int y = (int) Math.floor(ay); y <= Math.floor(by); y++)
                        for (int z = (int) Math.floor(az); z <= Math.floor(bz); z++) {
                            double a = Math.max(0, ax-x), b = Math.max(0, ay-y), c = Math.max(0, az-z);
                            double d = Math.min(1, bx-x), e = Math.min(1, by-y), f = Math.min(1, bz-z);
                            if (d-a < 1e-7 || e-b < 1e-7 || f-c < 1e-7) continue;
                            var box = Shapes.box(a,b,c,d,e,f);
                            result.merge(new BlockPos(x,y,z), box, (left, right) -> Shapes.joinUnoptimized(left, right, BooleanOp.OR));
                        }
            }
        }
        result.replaceAll((pos, shape) -> shape.optimize());
        return result;
    }
}
