package top.nanhaiblog.slcatcityfacilities.barrier;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** 读取制作源的纹理和动画曲线；可变杆链几何由 BarrierAssembly 按实际方块生成。 */
public final class BarrierGeometry {
    public static final int LAST_STEP = 40;
    public static final int CELLS = 30;
    public static final BarrierGeometry STRAIGHT = new BarrierGeometry("straight_barrier");
    public static final BarrierGeometry FOLDING = new BarrierGeometry("folding_barrier");
    public static final BarrierGeometry MODULAR = new BarrierGeometry("modular_rod");
    public final String name;
    public final List<Bone> bones;
    private final double[] angles = new double[41];

    /** 一个立方体保留原始模型坐标和六面 UV，供渲染器预编译顶点。 */
    public record Cube(Vec3 from, Vec3 to, Vec3 pivot, double rotation, double[][] uv) {}
    /** 骨骼名称决定已提供的直杆、折臂和随动拉杆运动关系。 */
    public record Bone(String name, Vec3 pivot, List<Cube> cubes) {}

    /** 只读取随模组发布的固定几何；资源缺失或格式错误直接阻止初始化。 */
    private BarrierGeometry(String name) {
        this.name = name;
        var stream = BarrierGeometry.class.getResourceAsStream("/assets/slcatcityfacilities/barriers/" + name + ".json");
        if (stream == null) throw new IllegalStateException("Missing barrier geometry: " + name);
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            var json = JsonParser.parseReader(reader).getAsJsonObject();
            for (int i = 0; i <= LAST_STEP; i++) angles[i] = json.getAsJsonArray("angles").get(i).getAsDouble();
            var result = new ArrayList<Bone>();
            for (var entry : json.getAsJsonArray("bones")) {
                var bone = entry.getAsJsonObject();
                var cubes = new ArrayList<Cube>();
                for (var value : bone.getAsJsonArray("cubes")) {
                    var cube = value.getAsJsonObject();
                    var uv = new double[6][4];
                    String[] faces = {"north", "east", "south", "west", "up", "down"};
                    for (int f = 0; f < 6; f++) for (int i = 0; i < 4; i++)
                        uv[f][i] = cube.getAsJsonObject("faces").getAsJsonArray(faces[f]).get(i).getAsDouble() / 512;
                    cubes.add(new Cube(vector(cube.getAsJsonArray("from")), vector(cube.getAsJsonArray("to")), vector(cube.getAsJsonArray("pivot")), cube.getAsJsonArray("rotation").get(2).getAsDouble(), uv));
                }
                result.add(new Bone(bone.get("name").getAsString(), vector(bone.getAsJsonArray("pivot")), List.copyOf(cubes)));
            }
            bones = List.copyOf(result);
        } catch (java.io.IOException error) { throw new IllegalStateException("Unable to read barrier geometry", error); }

    }

    /** 把 JSON 三元组转换为模型单位坐标，不在加载时改变旋转原点。 */
    private static Vec3 vector(JsonArray array) { return new Vec3(array.get(0).getAsDouble(), array.get(1).getAsDouble(), array.get(2).getAsDouble()); }
    /** 线性插值原动画关键帧，保留两秒升降的加减速节奏。 */
    public double angle(double step) {
        double value = Math.max(0, Math.min(LAST_STEP, step));
        int index = (int) value;
        return angles[index] + (angles[Math.min(LAST_STEP, index + 1)] - angles[index]) * (value - index);
    }
}
