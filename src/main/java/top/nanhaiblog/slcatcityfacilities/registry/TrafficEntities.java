package top.nanhaiblog.slcatcityfacilities.registry;
//? if fabric {
/*import top.nanhaiblog.slcatcityfacilities.platform.fabric.registry.ContentRegistration;
*///?} else {
import top.nanhaiblog.slcatcityfacilities.platform.neoforge.registry.ContentRegistration;
//?}


import java.util.function.Supplier;
import net.minecraft.world.level.block.entity.BlockEntityType;
import top.nanhaiblog.slcatcityfacilities.SLCatCityFacilities;
import top.nanhaiblog.slcatcityfacilities.control.ControllerEntity;
import top.nanhaiblog.slcatcityfacilities.control.SignalEntity;

/** 仅注册灯具与控制柜实体类型，不承载运行状态。 */
public final class TrafficEntities {
    public static final Supplier<BlockEntityType<SignalEntity>> SIGNAL = ContentRegistration.entity("signal",
            () -> ContentRegistration.entityType(SignalEntity::new, TrafficBlocks.VERTICAL.get(), TrafficBlocks.HORIZONTAL.get(), TrafficBlocks.PEDESTRIAN.get(), TrafficBlocks.PEDESTRIAN_COUNTDOWN_TOP.get(),
                    TrafficBlocks.PEDESTRIAN_COUNTDOWN_BOTTOM.get(), TrafficBlocks.COUNTDOWN.get(), TrafficBlocks.POLE_SIGNAL.get()));
    public static final Supplier<BlockEntityType<ControllerEntity>> CONTROLLER = ContentRegistration.entity("controller",
            () -> ContentRegistration.entityType(ControllerEntity::new, TrafficBlocks.TRAFFIC_CONTROLLER.get()));
    /** 注册工具类无需实例。 */
    private TrafficEntities() {}
    /** 将实体类型绑定到模组总线。 */
    public static void register() { /* 触发两种实体的静态注册定义。 */ }
}
