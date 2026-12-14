package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import top.nanhaiblog.slcatcityfacilities.compat.Ids;
//? if fabric {
/*import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import top.nanhaiblog.slcatcityfacilities.platform.fabric.registry.ContentRegistration;
*///?} else {
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import top.nanhaiblog.slcatcityfacilities.platform.neoforge.registry.ContentRegistration;
//?}

/** 两端共用物品、追踪范围、实体工厂和创造分类。只在实际注册时区分平台。 */
public final class Vehicles {
    public static final String ID="slcatcityfacilities";
    public static final Supplier<Item> SPAWN=tool("vehicle_summoner");
    public static final Supplier<Item> REMOVE=tool("vehicle_recycler");
    public static final Supplier<Item> TUNER=tool("vehicle_tuner");
    //? if fabric {
    /*public static final Supplier<EntityType<Car>> CAR=registerCar();

    // Fabric 在公共入口一次性完成注册，后续使用已注册的同一实体类型。
    private static Supplier<EntityType<Car>> registerCar(){
        var type=Registry.register(BuiltInRegistries.ENTITY_TYPE,Ids.of(ID,"vehicle"),createCar());
        return ()->type;
    }

    // 声音、分类与各方向网络协议均在公共初始化阶段装配。
    public static void bind(){
        CarAudio.register((key,factory)->Registry.register(BuiltInRegistries.SOUND_EVENT,Ids.of(ID,key),factory.get()));
        tab();
        VehiclePackets.register();
    }
    *///?} else {
    private static final DeferredRegister<EntityType<?>> ENTITIES=DeferredRegister.create(Registries.ENTITY_TYPE,ID);
    public static final Supplier<EntityType<Car>> CAR=ENTITIES.register("vehicle",Vehicles::createCar);

    /** 物品与分类复用设施注册表，车辆额外绑定声音、实体和协议三的注册事件。 */
    public static void bind(IEventBus bus){
        var sounds=DeferredRegister.create(Registries.SOUND_EVENT,ID);
        CarAudio.register(sounds::register);
        sounds.register(bus);
        ENTITIES.register(bus);
        tab();
        bus.addListener(VehiclePackets::register);
    }
    //?}

    /** 所有工具限制单格一件，避免部署预览期间合并物品。 */
    private static Supplier<Item> tool(String id){return ContentRegistration.item(id,p->new Item(p.stacksTo(1)));}

    /** 统一车体尺寸与同步频率。旧 Fabric 使用无原版数据修复器的构建入口，保留实体持久化。 */
    private static EntityType<Car> createCar(){
        final float width=3.2f,height=1.94f;
        final int range=10,interval=1;
        //? if <1.20.4 {
        /*return net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder.<Car>create(MobCategory.MISC,Car::new)
            .dimensions(EntityDimensions.scalable(width,height)).trackRangeChunks(range).trackedUpdateRate(interval).build();
        *///?} else {
        var builder=EntityType.Builder.<Car>of(Car::new,MobCategory.MISC).sized(width,height).clientTrackingRange(range).updateInterval(interval);
        //? if >=1.21.11 {
        return builder.build(ResourceKey.create(Registries.ENTITY_TYPE,Ids.of(ID,"vehicle")));
        //?} else if fabric {
        /*return builder.build(null);
        *///?} else {
        /*return builder.build(ID+":vehicle");
        *///?}
        //?}
    }
    /** 创造分类图标与物品次序固定，在注册完成后才取出具体工具。 */
    private static void tab(){
        ContentRegistration.tab("vehicles",()->ContentRegistration.tabBuilder().title(Component.translatable("tab.slcatcityfacilities.vehicles"))
            .icon(()->new ItemStack(SPAWN.get())).displayItems((params,out)->{out.accept(SPAWN.get());out.accept(REMOVE.get());out.accept(TUNER.get());}).build());
    }
    /** 射线交互或计时动作只带动作码，位置、座位和权限由服务端确认。 */
    public record Action(int action) implements CustomPacketPayload {
        public static final Type<Action> TYPE=new Type<>(Ids.of(ID,"car_action"));
        /** 返回固定的协议标识，供连接双方选择解码器。 */
        public Type<Action> type(){return TYPE;}
    }
}
