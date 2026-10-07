package top.nanhaiblog.slcatcityfacilities.roadmarking;

import java.util.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 客户端与服务端共用虚拟标记选取盒；只作射线计算，不向世界注册碰撞或实体。 */
public final class RoadPicking {
    /** 纯几何工具无实例状态。 */
    private RoadPicking() {}
    /** 点位作为底面中心，完整一米立方体同时用于显示与选取，不移动实际标线坐标。 */
    public static AABB box(RoadGraph.Point point) {
        var p = point.display();
        return new AABB(p.x()-.5, p.y(), p.z()-.5, p.x()+.5, p.y()+1, p.z()+.5);
    }
    /** 从服务端射线求朝内 1/16 格位移；pulling 为服务端记录的初次潜行状态，盒内视点拒绝操作。 */
    public static RoadVector nudge(Player player, RoadGraph.Point point, boolean pulling) {
        var bounds = box(point); var eye = player.getEyePosition();
        if (bounds.contains(eye)) throw new IllegalArgumentException("error.slcatcityfacilities.road_geometry");
        var hit = bounds.clip(eye, eye.add(player.getViewVector(1).scale(8))).orElseThrow(
                () -> new IllegalArgumentException("error.slcatcityfacilities.road_geometry"));
        double[] distances = {Math.abs(hit.x-bounds.minX),Math.abs(hit.x-bounds.maxX),
                Math.abs(hit.y-bounds.minY),Math.abs(hit.y-bounds.maxY),Math.abs(hit.z-bounds.minZ),Math.abs(hit.z-bounds.maxZ)};
        int face=0;
        for(int i=1;i<distances.length;i++) if(distances[i]<distances[face]) face=i;
        double step=(pulling ? -1 : 1)*(face%2==0 ? 1 : -1)/16.0;
        return new RoadVector(face/2==0 ? step : 0,face/2==1 ? step : 0,face/2==2 ? step : 0);
    }
    /** 使用实际交互距离与原生遮挡，按盒射线入口排序；同深度的重叠点全部保留供明确选择。 */
    public static List<RoadGraph.Point> pick(Player player, Collection<RoadGraph.Point> points) {
        //? if >=1.21.1 {
        double reach = player.blockInteractionRange();
        //?} else {
        /*double reach = player.isCreative() ? 5 : 4.5;
        *///?}
        Vec3 eye = player.getEyePosition(), end = eye.add(player.getViewVector(1).scale(reach));
        var block = player.pick(reach, 1, false);
        double limit = block.getType() == HitResult.Type.MISS ? reach : eye.distanceTo(block.getLocation());
        var hits = new ArrayList<Map.Entry<RoadGraph.Point, Double>>();
        // ponytail: 当前线性检查已同步点；密集场景命中耗时超预算时按射线经过区块查询候选。
        for (var point : points) {
            var bounds = box(point);
            var hit = bounds.contains(eye) ? Optional.of(eye) : bounds.clip(eye, end);
            if (hit.isPresent()) {
                double distance = eye.distanceTo(hit.get());
                if (distance <= limit + .0001) hits.add(Map.entry(point, distance));
            }
        }
        hits.sort(Comparator.comparingDouble(Map.Entry::getValue));
        if (hits.isEmpty()) return List.of();
        double nearest = hits.get(0).getValue();
        return hits.stream().filter(h -> h.getValue() <= nearest + .001).limit(129).map(Map.Entry::getKey).toList();
    }
}
