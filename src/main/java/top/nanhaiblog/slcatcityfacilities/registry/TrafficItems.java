package top.nanhaiblog.slcatcityfacilities.registry;
//? if fabric {
/*import top.nanhaiblog.slcatcityfacilities.platform.fabric.registry.ContentRegistration;
*///?} else {
import top.nanhaiblog.slcatcityfacilities.platform.neoforge.registry.ContentRegistration;
//?}


import net.minecraft.world.item.Item;
import java.util.function.Supplier;
import top.nanhaiblog.slcatcityfacilities.SLCatCityFacilities;

/** 注册配置面板钥匙和独立连接仪，复用已有工具素材。 */
public final class TrafficItems {
    public static final Supplier<Item> CONFIGURATION_WRENCH = ContentRegistration.item("configuration_wrench", top.nanhaiblog.slcatcityfacilities.item.ConfigurationWrenchItem::new);
    public static final Supplier<Item> SIGNAL_LINKER = ContentRegistration.item("signal_linker", top.nanhaiblog.slcatcityfacilities.item.SignalLinkerItem::new);

    /** 静态注册定义无需管理对象。 */
    private TrafficItems() {}

    /** 将两件工具物品绑定到模组事件总线，创造物品栏由设施注册处统一展示。 */
    public static void register() { /* 触发两件工具的静态注册定义。 */ }
}
