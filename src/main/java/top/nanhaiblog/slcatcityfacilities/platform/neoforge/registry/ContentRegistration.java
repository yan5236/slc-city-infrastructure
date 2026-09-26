//? if neoforge {
package top.nanhaiblog.slcatcityfacilities.platform.neoforge.registry;

import top.nanhaiblog.slcatcityfacilities.registry.EntityFactory;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import top.nanhaiblog.slcatcityfacilities.SLCatCityFacilities;

/** NeoForge 注册适配，仅将共享内容定义接到加载器延迟注册生命周期。 */
public final class ContentRegistration {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SLCatCityFacilities.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SLCatCityFacilities.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SLCatCityFacilities.MODID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SLCatCityFacilities.MODID);
    /** 注册表按加载器生命周期持有，不管理运行时业务状态。 */
    private ContentRegistration() {}
    /** 保留原延迟方块构造与属性设置顺序。 */
    public static <T extends Block> Supplier<T> block(String id, Function<BlockBehaviour.Properties, T> factory,
            java.util.function.UnaryOperator<BlockBehaviour.Properties> properties) {
        //? if >=1.21.11 {
        return BLOCKS.registerBlock(id, factory, properties);
        //?} else {
        /*return BLOCKS.registerBlock(id, factory, properties.apply(BlockBehaviour.Properties.of()));
        *///?}
    }
    /** 根据已登记方块身份创建同名物品，内部安装态不调用此入口。 */
    public static void blockItem(Supplier<? extends Block> block) {
        var holder = (net.neoforged.neoforge.registries.DeferredBlock<?>) block;
        ITEMS.registerSimpleBlockItem(holder);
    }
    /** 注册具备原名称与组件属性的工具或自定义方块物品。 */
    public static <T extends Item> Supplier<T> item(String id, Function<Item.Properties, T> factory) {
        return ITEMS.registerItem(id, factory);
    }
    /** 注册唯一设施物品栏，展示次序仍由共享定义决定。 */
    public static void tab(String id, Supplier<CreativeModeTab> factory) { TABS.register(id, factory); }
    /** 使用加载器原有物品栏构造器。 */
    public static CreativeModeTab.Builder tabBuilder() { return CreativeModeTab.builder(); }
    /** 延迟注册实体类型，确保其方块已完成注册。 */
    public static <T extends BlockEntity> Supplier<BlockEntityType<T>> entity(String id, Supplier<BlockEntityType<T>> factory) {
        return ENTITIES.register(id, factory);
    }
    /** 保留原实体工厂和支持方块集合，不改变实体与方块关联。 */
    public static <T extends BlockEntity> BlockEntityType<T> entityType(EntityFactory<T> factory, Block... blocks) {
        //? if >=1.21.11 {
        return new BlockEntityType<>(factory::create, blocks);
        //?} else {
        /*return BlockEntityType.Builder.<T>of(factory::create, blocks).build(null);
        *///?}
    }
    /** 一次绑定各内容注册表，工具物品与方块物品共用同一加载器物品注册表。 */
    public static void bind(IEventBus bus) {
        BLOCKS.register(bus); ITEMS.register(bus); ENTITIES.register(bus); TABS.register(bus);
    }
}


//?}
