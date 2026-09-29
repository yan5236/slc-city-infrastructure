package top.nanhaiblog.slcatcityfacilities.registry;
//? if fabric {
/*import top.nanhaiblog.slcatcityfacilities.platform.fabric.registry.ContentRegistration;
*///?} else {
import top.nanhaiblog.slcatcityfacilities.platform.neoforge.registry.ContentRegistration;
//?}


import net.minecraft.world.item.Item;
import java.util.function.Supplier;
import top.nanhaiblog.slcatcityfacilities.SLCatCityFacilities;

/** 注册配置、连接、角度和外观工具，复用已有素材。 */
public final class TrafficItems {
    public static final Supplier<Item> CONFIGURATION_WRENCH = ContentRegistration.item("configuration_wrench", top.nanhaiblog.slcatcityfacilities.item.ConfigurationWrenchItem::new);
    public static final Supplier<Item> SIGNAL_LINKER = ContentRegistration.item("signal_linker", top.nanhaiblog.slcatcityfacilities.item.SignalLinkerItem::new);

    public static final Supplier<Item> ANGLE_ROTATOR = ContentRegistration.item("angle_rotator", top.nanhaiblog.slcatcityfacilities.item.AngleRotatorItem::new);
    public static final Supplier<Item> MODEL_TRANSFORMER = ContentRegistration.item("model_transformer", top.nanhaiblog.slcatcityfacilities.item.ModelTransformerItem::new);
    public static final Supplier<Item> PLATE_CONFIGURATOR = ContentRegistration.item("plate_configurator", top.nanhaiblog.slcatcityfacilities.item.PlateConfiguratorItem::new);
    public static final Supplier<Item> PARKING_CARD = ContentRegistration.item("parking_card", top.nanhaiblog.slcatcityfacilities.item.ParkingCardItem::new);
    /** 静态注册定义无需管理对象。 */
    private TrafficItems() {}

    /** 将四件工具物品绑定到模组事件总线，创造物品栏由设施注册处统一展示。 */
    public static void register() { /* 触发工具的静态注册定义。 */ }
}
