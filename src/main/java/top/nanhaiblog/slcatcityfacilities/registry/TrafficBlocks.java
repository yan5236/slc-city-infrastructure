package top.nanhaiblog.slcatcityfacilities.registry;
//? if fabric {
/*import top.nanhaiblog.slcatcityfacilities.platform.fabric.registry.ContentRegistration;
*///?} else {
import top.nanhaiblog.slcatcityfacilities.platform.neoforge.registry.ContentRegistration;
//?}


import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import top.nanhaiblog.slcatcityfacilities.SLCatCityFacilities;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.block.ArmBlock;
import top.nanhaiblog.slcatcityfacilities.block.SignalBlock;
import top.nanhaiblog.slcatcityfacilities.block.PedestrianBlock;
import top.nanhaiblog.slcatcityfacilities.block.CountdownBlock;
import top.nanhaiblog.slcatcityfacilities.block.ControllerBlock;

/** 注册首版设施及独立物品栏，图案与灯色变体不注册为额外物品。 */
public final class TrafficBlocks {
    public static final Supplier<FacilityBlock> POLE_BASE = ContentRegistration.block("pole_base",
            p -> new FacilityBlock(p, Block.box(4.5, 0, 4.5, 11.5, 16, 11.5)), TrafficBlocks::properties);
    public static final Supplier<FacilityBlock> POLE_SEGMENT = ContentRegistration.block("pole_segment",
            p -> new FacilityBlock(p, Block.box(6.6, 0, 6.6, 9.4, 16, 9.4)), TrafficBlocks::properties);
    public static final Supplier<ArmBlock> ARM_SEGMENT = ContentRegistration.block("arm_segment",
            p -> new ArmBlock(p, Block.box(0, 7, 7, 16, 9, 9)), TrafficBlocks::properties);
    public static final Supplier<FacilityBlock> POLE_TOP = ContentRegistration.block("pole_top",
            p -> new FacilityBlock(p, Block.box(0, 0, 6.2, 9.55, 16, 9.8)), TrafficBlocks::properties);
    public static final Supplier<FacilityBlock> PED_POLE = ContentRegistration.block("ped_pole",
            p -> new FacilityBlock(p, Block.box(7.2, 0, 7.2, 8.8, 16, 8.8)), TrafficBlocks::properties);
    public static final Supplier<top.nanhaiblog.slcatcityfacilities.block.DoublePoleBlock> DOUBLE_SIGNAL_POLE =
            ContentRegistration.block("double_signal_pole", top.nanhaiblog.slcatcityfacilities.block.DoublePoleBlock::new, TrafficBlocks::properties);
    public static final Supplier<SignalBlock> VERTICAL = ContentRegistration.block("vertical",
            p -> new SignalBlock(p, Block.box(4.8, 0, 3.5, 11.2, 16, 10.5)), TrafficBlocks::properties);
    public static final Supplier<top.nanhaiblog.slcatcityfacilities.block.PoleSignalBlock> POLE_SIGNAL =
            ContentRegistration.block("pole_signal", top.nanhaiblog.slcatcityfacilities.block.PoleSignalBlock::new, TrafficBlocks::properties);
    public static final Supplier<SignalBlock> HORIZONTAL = ContentRegistration.block("horizontal",
            p -> new SignalBlock(p, Block.box(0, 4.8, 3.5, 16, 11.2, 10.5)), TrafficBlocks::properties);
    public static final Supplier<PedestrianBlock> PEDESTRIAN = ContentRegistration.block("pedestrian",
            PedestrianBlock::new, TrafficBlocks::properties);
    public static final Supplier<PedestrianBlock> PEDESTRIAN_COUNTDOWN_TOP = ContentRegistration.block("pedestrian_countdown_top",
            p -> new PedestrianBlock(p, 10.55F), TrafficBlocks::properties);
    public static final Supplier<PedestrianBlock> PEDESTRIAN_COUNTDOWN_BOTTOM = ContentRegistration.block("pedestrian_countdown_bottom",
            p -> new PedestrianBlock(p, 5.45F), TrafficBlocks::properties);
    public static final Supplier<CountdownBlock> COUNTDOWN = ContentRegistration.block("countdown",
            CountdownBlock::new, TrafficBlocks::properties);
    public static final Supplier<ControllerBlock> TRAFFIC_CONTROLLER = ContentRegistration.block("traffic_controller",
            ControllerBlock::new, TrafficBlocks::properties);
    public static final Supplier<top.nanhaiblog.slcatcityfacilities.barrier.BarrierBlock> STRAIGHT_BARRIER = ContentRegistration.block("straight_barrier",
            p -> new top.nanhaiblog.slcatcityfacilities.barrier.BarrierBlock(p, top.nanhaiblog.slcatcityfacilities.barrier.BarrierGeometry.STRAIGHT), TrafficBlocks::properties);
    public static final Supplier<top.nanhaiblog.slcatcityfacilities.barrier.BarrierBlock> FOLDING_BARRIER = ContentRegistration.block("folding_barrier",
            p -> new top.nanhaiblog.slcatcityfacilities.barrier.BarrierBlock(p, top.nanhaiblog.slcatcityfacilities.barrier.BarrierGeometry.FOLDING), TrafficBlocks::properties);
    public static final Supplier<top.nanhaiblog.slcatcityfacilities.barrier.BarrierPartBlock> BARRIER_PART = ContentRegistration.block("barrier_part",
            top.nanhaiblog.slcatcityfacilities.barrier.BarrierPartBlock::new, TrafficBlocks::properties);
    public static final Supplier<top.nanhaiblog.slcatcityfacilities.barrier.BarrierRodBlock> BARRIER_ROD = ContentRegistration.block("barrier_rod",
            p -> new top.nanhaiblog.slcatcityfacilities.barrier.BarrierRodBlock(p, false), TrafficBlocks::properties);
    public static final Supplier<top.nanhaiblog.slcatcityfacilities.barrier.BarrierRodBlock> BARRIER_HINGE = ContentRegistration.block("barrier_hinge",
            top.nanhaiblog.slcatcityfacilities.barrier.BarrierHingeBlock::new, TrafficBlocks::properties);
    public static final Supplier<top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerBlock> RECOGNIZER = ContentRegistration.block("license_plate_recognizer",
            top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerBlock::new, TrafficBlocks::properties);
    public static final Supplier<top.nanhaiblog.slcatcityfacilities.parking.ParkingServerBlock> PARKING_SERVER = ContentRegistration.block("parking_server",
            top.nanhaiblog.slcatcityfacilities.parking.ParkingServerBlock::new, TrafficBlocks::properties);
    public static final Supplier<top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerBlock> CARD_READER = ContentRegistration.block("parking_card_reader",
            p -> new top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerBlock(p,true), TrafficBlocks::properties);
    public static final List<Supplier<? extends Block>> ALL = List.of(
            POLE_BASE, POLE_SEGMENT, ARM_SEGMENT, POLE_TOP, PED_POLE, DOUBLE_SIGNAL_POLE, VERTICAL, HORIZONTAL, PEDESTRIAN,
            PEDESTRIAN_COUNTDOWN_TOP, PEDESTRIAN_COUNTDOWN_BOTTOM, COUNTDOWN, TRAFFIC_CONTROLLER, PARKING_SERVER, RECOGNIZER, CARD_READER, STRAIGHT_BARRIER, FOLDING_BARRIER, BARRIER_ROD, BARRIER_HINGE);

    /** 注册表由静态定义持有，不创建额外管理对象。 */
    private TrafficBlocks() {}

    /** 设置金属手感和非整块遮挡，避免细杆或灯壳错误遮住相邻模型。 */
    private static BlockBehaviour.Properties properties(BlockBehaviour.Properties properties) {
        return properties.mapColor(MapColor.METAL).strength(2.0F).sound(SoundType.METAL).noOcclusion();
    }

    /** 保留旧折臂主机注册以兼容存档，物品栏只展示统一主机；注册设施物品和工具。 */
    public static void register() {
        ALL.stream().filter(block -> block != VERTICAL).forEach(ContentRegistration::blockItem);
        ContentRegistration.item("vertical",
                p -> new top.nanhaiblog.slcatcityfacilities.item.PairedSignalItem(VERTICAL.get(),
                        //? if >=1.21.11 {
                        p.useBlockDescriptionPrefix()
                        //?} else {
                        /*p
                        *///?}
                ));
        ContentRegistration.tab("signals", () -> ContentRegistration.tabBuilder()
                .title(Component.translatable("itemGroup.slcatcityfacilities"))
                .icon(() -> VERTICAL.get().asItem().getDefaultInstance())
                .displayItems((parameters, output) -> {
                    ALL.stream().filter(block -> block != FOLDING_BARRIER).forEach(block -> output.accept(block.get()));
                    output.accept(TrafficItems.CONFIGURATION_WRENCH.get());
                    output.accept(TrafficItems.SIGNAL_LINKER.get());
                    output.accept(TrafficItems.ANGLE_ROTATOR.get());
                    output.accept(TrafficItems.MODEL_TRANSFORMER.get());
                    output.accept(TrafficItems.PLATE_CONFIGURATOR.get());
                    output.accept(TrafficItems.PARKING_CARD.get());
                })
                .build());
        TrafficItems.register();
    }
}
