package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.*;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.*;

/** 仅在 1.21.11 NeoForge 构建中注册车辆实体、工具和交互协议。 */
@EventBusSubscriber(modid=Vehicles.ID)
public final class Vehicles {
    public static final String ID="slcatcityfacilities";
    private static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(ID);
    private static final DeferredRegister.Entities ENTITIES=DeferredRegister.createEntities(ID);
    private static final DeferredRegister<CreativeModeTab> TABS=DeferredRegister.create(Registries.CREATIVE_MODE_TAB,ID);
    public static final DeferredItem<Item> SPAWN=ITEMS.registerItem("vehicle_summoner",Item::new,p->p.stacksTo(1));
    public static final DeferredItem<Item> REMOVE=ITEMS.registerItem("vehicle_recycler",Item::new,p->p.stacksTo(1));
    public static final DeferredItem<Item> TUNER=ITEMS.registerItem("vehicle_tuner",Item::new,p->p.stacksTo(1));
    public static final DeferredHolder<EntityType<?>,EntityType<Car>> CAR=ENTITIES.registerEntityType("yaosun_s7_r",Car::new,MobCategory.MISC,b->b.sized(3.2f,1.94f).clientTrackingRange(10).updateInterval(1));
    static {
        TABS.register("vehicles",()->CreativeModeTab.builder().title(Component.translatable("tab.slcatcityfacilities.vehicles"))
            .icon(SPAWN::toStack).displayItems((params,out)->{out.accept(SPAWN.get());out.accept(REMOVE.get());out.accept(TUNER.get());}).build());
    }
    /** 使用模组总线延迟注册，各注册表在加载器规定的时机创建内容。 */
    public static void bind(IEventBus bus){
        CarAudio.SOUNDS.register(bus);ITEMS.register(bus);
        ENTITIES.register(bus);
        TABS.register(bus);
    }
    /** 只传动作和车漆，服务端自行计算位置、距离、座位和车辆归属。 */
    public record Action(int action) implements CustomPacketPayload {
        public static final Type<Action> TYPE=new Type<>(Identifier.fromNamespaceAndPath(ID,"car_action"));
        /** 返回固定的协议标识，供连接双方选择解码器。 */
        public Type<Action> type(){return TYPE;}
    }
    /** 车机第二版要求两端都具备灯窗同步字段，避免旧端误读实体。部署、车库和改装协议不变。 */
    @SubscribeEvent public static void network(RegisterPayloadHandlersEvent event){
        Cabin.register(event.registrar("2"));
        Workshop.register(event.registrar("1"));
        event.registrar("1").playToServer(Action.TYPE,StreamCodec.of((buf,msg)->buf.writeByte(msg.action()),buf->new Action(buf.readByte())),
            (msg,ctx)->{if(ctx.player() instanceof ServerPlayer p) CarUse.act(p,msg.action());});
    }
    /** 车辆行驶时拒绝主动离座，死亡和移除仍允许清理乘坐关系。 */
    @SubscribeEvent public static void mount(EntityMountEvent e){
        if(e.isDismounting() && e.getEntityBeingMounted() instanceof Car c && c.isAlive()
            && e.getEntityMounting().isAlive() && e.getEntityMounting().isShiftKeyDown() && c.moving())e.setCanceled(true);
    }
}
