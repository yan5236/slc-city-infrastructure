//? if fabric {
/*package top.nanhaiblog.slcatcityfacilities.platform.fabric.registry;

import top.nanhaiblog.slcatcityfacilities.registry.EntityFactory;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
//? if <26.1 {
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
//?}
//? if <1.20.4 || >=1.21.11 {
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
//?}
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import top.nanhaiblog.slcatcityfacilities.SLCatCityFacilities;

/^* Fabric 注册适配，内容、属性、次序及工厂全部来自共享注册定义。 ^/
public final class ContentRegistration {
    /^* 注册没有独立业务状态，不创建实例。 ^/
    private ContentRegistration() {}
    /^* 在固定命名空间构造稳定标识。 ^/
    private static Identifier id(String name) { return top.nanhaiblog.slcatcityfacilities.compat.Ids.of(SLCatCityFacilities.MODID, name); }
    /^* 旧注册器不要求在属性中预写身份，新版保留同名键。 ^/
    private static BlockBehaviour.Properties blockProperties(UnaryOperator<BlockBehaviour.Properties> setup, ResourceKey<Block> key) {
        var properties = setup.apply(BlockBehaviour.Properties.of());
        //? if >=1.21.11
        properties.setId(key);
        return properties;
    }
    /^* 只在要求显式身份的版本设置物品键。 ^/
    private static Item.Properties itemProperties(ResourceKey<Item> key) {
        var properties = new Item.Properties();
        //? if >=1.21.11
        properties.setId(key);
        return properties;
    }
    /^* 原生旧方块物品已使用方块翻译，新版显式选择相同规则。 ^/
    private static Item.Properties blockDescription(Item.Properties properties) {
        //? if >=1.21.11
        properties.useBlockDescriptionPrefix();
        return properties;
    }
    /^* 设置同名注册键后构造方块，返回与延迟注册一致的取值契约。 ^/
    public static <T extends Block> Supplier<T> block(String name, Function<BlockBehaviour.Properties, T> factory,
            UnaryOperator<BlockBehaviour.Properties> properties) {
        var key = ResourceKey.create(Registries.BLOCK, id(name));
        T block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(blockProperties(properties, key)));
        return () -> block;
    }
    /^* 使用方块身份建立同名物品，沿用方块翻译键。 ^/
    public static void blockItem(Supplier<? extends Block> supplier) {
        Block block = supplier.get();
        item(BuiltInRegistries.BLOCK.getKey(block).getPath(), p -> new BlockItem(block, blockDescription(p)));
    }
    /^* 设置物品键后调用共享工厂，保持工具与竖灯物品逻辑。 ^/
    public static <T extends Item> Supplier<T> item(String name, Function<Item.Properties, T> factory) {
        var key = ResourceKey.create(Registries.ITEM, id(name));
        T item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(itemProperties(key)));
        return () -> item;
    }
    /^* 注册共享定义的物品栏，回调在物品已注册后填充内容。 ^/
    public static void tab(String name, Supplier<CreativeModeTab> factory) {
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id(name), factory.get());
    }
    /^* 通过 Fabric 官方构造器创建相同物品栏布局。 ^/
    public static CreativeModeTab.Builder tabBuilder() {
        //? if >=26.1 {
        /^return net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab.builder();
        ^///?} else {
        return FabricItemGroup.builder();
        //?}
     }
    /^* 在方块注册完成后登记对应实体类型。 ^/
    public static <T extends BlockEntity> Supplier<BlockEntityType<T>> entity(String name, Supplier<BlockEntityType<T>> factory) {
        BlockEntityType<T> type = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id(name), factory.get());
        return () -> type;
    }
    /^* 保留实体工厂和支持方块集合，不增加额外实体类型。 ^/
    public static <T extends BlockEntity> BlockEntityType<T> entityType(EntityFactory<T> factory, Block... blocks) {
        //? if >=1.20.4 && <1.21.11 {
        /^return BlockEntityType.Builder.<T>of(factory::create, blocks).build(null);
        ^///?} else {
        return FabricBlockEntityTypeBuilder.<T>create(factory::create, blocks).build();
        //?}
    }
}

*///?}
