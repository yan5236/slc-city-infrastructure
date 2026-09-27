package top.nanhaiblog.slcatcityfacilities.parking;

import net.minecraft.world.entity.Entity;
import net.minecraft.core.registries.BuiltInRegistries;
import java.util.Set;

/** 用原生实体标签保存车牌，支持跨加载器存档且不需要实体 Mixin。 */
public final class VehiclePlates {
    private static final String PREFIX = "slcatcityfacilities.plate=";
    private static final Set<String> MOUNTS=Set.of("horse","donkey","mule","skeleton_horse","zombie_horse","llama","trader_llama","camel","pig","strider","happy_ghast","camel_husk","nautilus","zombie_nautilus");
    /** 无跨世界状态的实体标签访问器。 */
    private VehiclePlates() {}
    /** 只接受原版坐骑、各木种船及矿车；版本不存在的注册名称不会创建实体。 */
    public static boolean supported(Entity entity) {
        var id=BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()); String path=id.getPath();
        return id.getNamespace().equals("minecraft") && (MOUNTS.contains(path) || path.equals("boat") || path.endsWith("_boat")
                || path.endsWith("raft") || path.equals("minecart") || path.endsWith("_minecart"));
    }
    /** 读取并验证首个车牌标签；外部命令写入的非法标签不参与通行。 */
    public static String read(Entity entity) {
        if (!supported(entity)) return "";
        for (String tag:tags(entity)) if(tag.startsWith(PREFIX)) {
            try { return PlateText.validate(tag.substring(PREFIX.length())); } catch(IllegalArgumentException invalid) { return ""; }
        } return "";
    }
    /** 原子替换车牌，标签容量不足时保持原值；空字符串表示清除。 */
    public static void write(Entity entity, String plate) {
        if(!supported(entity)) throw new IllegalArgumentException("error.slcatcityfacilities.invalid_plate");
        String value=plate.isEmpty()?"":PlateText.validate(plate);
        var old=tags(entity).stream().filter(t->t.startsWith(PREFIX)).toList();
        if(!value.isEmpty() && !tags(entity).contains(PREFIX+value) && !entity.addTag(PREFIX+value))
            throw new IllegalArgumentException("error.slcatcityfacilities.invalid_plate");
        old.stream().filter(t->!t.equals(PREFIX+value)).forEach(entity::removeTag);
    }
    /** 仅适配原生标签集合访问器更名，不改变持久标签格式。 */
    private static Set<String> tags(Entity entity) {
        //? if >=26.1 {
        /*return entity.entityTags();
        *///?} else {
        return entity.getTags();
        //?}
    }

}
