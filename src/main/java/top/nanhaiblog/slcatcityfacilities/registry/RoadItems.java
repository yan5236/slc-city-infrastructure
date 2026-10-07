package top.nanhaiblog.slcatcityfacilities.registry;
//? if fabric {
/*import top.nanhaiblog.slcatcityfacilities.platform.fabric.registry.ContentRegistration;
*///?} else {
import top.nanhaiblog.slcatcityfacilities.platform.neoforge.registry.ContentRegistration;
//?}

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import top.nanhaiblog.slcatcityfacilities.item.RoadToolItem;
import top.nanhaiblog.slcatcityfacilities.roadmarking.RoadStyles;

/** 道路专用物品分类；标记点是工具表达，不注册占格方块。 */
public final class RoadItems {
    public static final Map<String, Supplier<Item>> ALL = new LinkedHashMap<>();
    /** 仅提供共享注册定义。 */
    private RoadItems() {}
    /** 在加载器绑定之前登记基础工具和独立创造分类，沿用当前平台注册契约。 */
    public static void register() {
        add("marker"); RoadStyles.ALL.keySet().forEach(RoadItems::add); add("remover");
        for (var kind : top.nanhaiblog.slcatcityfacilities.roadmarking.RoadArrows.Kind.values()) add("arrow_"+kind.name().toLowerCase(java.util.Locale.ROOT));
        for(var kind:top.nanhaiblog.slcatcityfacilities.roadmarking.RoadGraphics.Kind.values())add("graphic_"+kind.name().toLowerCase(java.util.Locale.ROOT));
        for(var kind:top.nanhaiblog.slcatcityfacilities.roadmarking.RoadRepeat.Kind.values())add("repeat_"+kind.name().toLowerCase(java.util.Locale.ROOT));
        for(var kind:top.nanhaiblog.slcatcityfacilities.roadmarking.RoadRegion.Kind.values())add("region_"+kind.name().toLowerCase(java.util.Locale.ROOT));
        for(var id:new String[]{"text","text_stop","text_speed_max","text_speed_min","text_time","text_parking_time","text_speed_sign"})add(id);
        ContentRegistration.tab("road_markings", () -> ContentRegistration.tabBuilder()
                .title(Component.translatable("itemGroup.slcatcityfacilities.road_markings"))
                .icon(() -> ALL.get("marker").get().getDefaultInstance())
                .displayItems((parameters, output) -> {
                    ALL.values().forEach(item -> output.accept(item.get()));
                    output.accept(TrafficItems.CONFIGURATION_WRENCH.get());
                }).build());
    }
    /** 使用稳定注册名构造工具，名称和图标来自资源包。 */
    private static void add(String id) { ALL.put(id, ContentRegistration.item("road_" + id, p -> new RoadToolItem(p, id))); }
}
