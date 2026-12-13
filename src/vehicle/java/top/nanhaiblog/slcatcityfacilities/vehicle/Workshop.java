package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** 改装与车库协议。服务端决定实体、车主、位置、车漆和实际性能，客户端只选择槽位。 */
final class Workshop {
    static final int LIST=0,DEPLOY=1,FIT=2;

    /** 新车按稳定的车型与漆色标识部署，双方目录顺序不同时仍得到预览中的同一台车。 */
    record Order(String model,String paint) implements CustomPacketPayload {
        static final Type<Order> TYPE=new Type<>(Identifier.fromNamespaceAndPath(Vehicles.ID,"vehicle_order"));
        /** 以独立通道区分新车订单和个人车库凭证。 */
        public Type<Order> type(){return TYPE;}
        /** 只发送资源标识，不允许客户端指定位置、配件或动力参数。 */
        private static void write(FriendlyByteBuf b,Order order){b.writeUtf(order.model,64);b.writeUtf(order.paint,64);}
        /** 限制两个标识的最大长度，收到未知内容时交给车型目录拒绝。 */
        private static Order read(FriendlyByteBuf b){return new Order(b.readUtf(64),b.readUtf(64));}
    }
    record Request(int action,long id,int oldKit,int kit) implements CustomPacketPayload {
        static final Type<Request> TYPE=new Type<>(Identifier.fromNamespaceAndPath(Vehicles.ID,"workshop"));
        /** 返回固定的改装请求通道。 */
        public Type<Request> type(){return TYPE;}
        /** 写入动作、车号或回收凭据以及更换前后的部件编码。 */
        private static void write(FriendlyByteBuf b,Request r){
            b.writeByte(r.action);b.writeLong(r.id);b.writeInt(r.oldKit);b.writeInt(r.kit);
        }
        /** 只解析定长请求，不接收任何客户端计算的动力参数。 */
        private static Request read(FriendlyByteBuf b){return new Request(b.readUnsignedByte(),b.readLong(),b.readInt(),b.readInt());}
    }
    record Roster(List<MotorPool.Entry> rows) implements CustomPacketPayload {
        static final Type<Roster> TYPE=new Type<>(Identifier.fromNamespaceAndPath(Vehicles.ID,"my_cars"));
        /** 返回仅限车主接收的车单通道。 */
        public Type<Roster> type(){return TYPE;}
        /** 逐项写入该玩家已回收的车，省略原车主身份与实体位置。 */
        private static void write(FriendlyByteBuf b,Roster r){
            b.writeByte(r.rows.size());
            for(var e:r.rows){b.writeLong(e.key());b.writeUtf(e.model(),64);b.writeByte(e.paint());b.writeInt(e.kit());}
        }
        /** 解码到限定大小的列表，跳过无效漆色和未定义配件。 */
        private static Roster read(FriendlyByteBuf b){
            int size=b.readUnsignedByte();
            if(size>MotorPool.LIMIT)throw new IllegalArgumentException("Vehicle garage limit");
            var rows=new ArrayList<MotorPool.Entry>();
            for(int i=0;i<size;i++){
                var row=new MotorPool.Entry(b.readLong(),b.readUtf(64),b.readUnsignedByte(),b.readInt());
                var spec=VehicleSpec.find(row.model());
                if(spec!=null&&row.paint()<spec.paints().size()&&Tune.valid(row.kit()))rows.add(row);
            }
            return new Roster(List.copyOf(rows));
        }
    }

    /** 双端分别注册请求和回包，图形处理留在物理客户端。 */
    static void register(PayloadRegistrar registrar){
        registrar.playToServer(Order.TYPE,StreamCodec.of(Order::write,Order::read),
            (order,ctx)->{if(ctx.player() instanceof ServerPlayer p)order(p,order);});
        registrar.playToServer(Request.TYPE,StreamCodec.of(Request::write,Request::read),
            (r,ctx)->{if(ctx.player() instanceof ServerPlayer p)handle(p,r);});
        registrar.playToClient(Roster.TYPE,StreamCodec.of(Roster::write,Roster::read));
    }

    /** 服务端重查部署器和色卡，确认新车不依赖玩家的回收存档。 */
    static void order(ServerPlayer p,Order order){
        if(!p.isAlive()||p.isPassenger()||p.isSpectator()||!p.getMainHandItem().is(Vehicles.SPAWN.get()))return;
        var spec=VehicleSpec.find(order.model);
        if(spec==null||!spec.paints().containsKey(order.paint))return;
        int paint=List.copyOf(spec.paints().keySet()).indexOf(order.paint);
        if(!CarUse.deploy(p,spec,paint,Tune.STOCK))info(p,"noSpace");
    }

    /** 操作结果只在发起人的快捷栏上方显示。 */
    static void info(ServerPlayer p,String text,Object... args){p.displayClientMessage(Component.translatable("vehicle."+text,args),true);}

    /** 提交时重做射线、手持、权限、静止和旧配置校验，拒绝跨车和过期请求。 */
    static void handle(ServerPlayer p,Request r){
        if(!p.isAlive()||p.isPassenger()||p.isSpectator())return;
        var held=p.getMainHandItem();
        if(r.action==FIT&&held.is(Vehicles.TUNER.get())){
            var hit=CarUse.target(p);
            if(hit==null||hit.car().getId()!=r.id||!CarUse.authorized(p,hit.car())||hit.car().isVehicle()||
                hit.car().moving()||hit.car().tune().bits()!=r.oldKit||!Tune.valid(r.kit)){
                info(p,"installFail");return;
            }
            hit.car().tune(Tune.load(r.kit));CarAudio.play(hit.car(),"close",1.3f);
            info(p,r.kit==0?"stock":"installed",hit.car().tune().top());
        }else if(held.is(Vehicles.SPAWN.get())&&(r.action==LIST||r.action==DEPLOY)){
            var pool=MotorPool.get(p);
            if(pool==null){info(p,"garageFail");return;}
            if(r.action==LIST)PacketDistributor.sendToPlayer(p,new Roster(pool.list(p.getStringUUID())));
            else if(!pool.deploy(p,r.id))info(p,"deployFail");
        }
    }
}
