package top.nanhaiblog.slcatcityfacilities.vehicle;

import io.netty.buffer.Unpooled;
import java.util.*;
import java.util.zip.CRC32;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 在每个目标的真实游戏依赖上执行同一输入序列，校验驾驶结果、碰撞轮廓和线上字节。 */
public final class VehicleChecks {
    private static final CRC32 trace=new CRC32();

    /** 保留断言对应的车型、动作或字段，失败时 Gradle 必须以非零退出。 */
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}

    /** 以固定字节序记录逐刻结果，跨 Java 版本对比速度、侧滑、转向和挡位。 */
    private static void number(int value){
        for(int shift=0;shift<32;shift+=8)trace.update(value>>>shift);
    }

    /** 验证两车四种配置下的停车锁、加速、起漂、反打、直刹、倒车，记录每刻的实际输出。 */
    private static void drive(VehicleSpec spec,Tune preset){
        var kit=preset.forCar(spec);
        var d=new Powertrain();
        float maxSlip=0;
        for(int tick=0;tick<560;tick++){
            boolean locked=tick<10;
            boolean drift=tick>=340&&tick<346;
            int wheel=drift?1:tick>=346&&tick<358?-1:0;
            int throttle=tick<358?1:tick<530?0:-1;
            d.step(kit,d.speed,throttle,wheel,drift||tick>=358&&tick<530,true,locked);
            if(locked)check(d.speed==0,"locked start");
            if(tick==339)check(Math.round(d.speed*72)==kit.top(),spec.id()+" speed "+kit.bits());
            if(tick==357)check(d.slip==0,"countersteer");
            if(tick==529)check(d.speed==0&&kit.gear(d.speed)==0,"braking");
            maxSlip=Math.max(maxSlip,d.slip);
            number(Math.round(d.speed*100000));number(Math.round(d.steer*10000));
            number(Math.round(d.slip*10000));number(Math.round(d.rotation*10000));number(kit.gear(d.speed));
        }
        check(maxSlip>0&&d.speed==-.31f&&kit.gear(d.speed)==-1,"drift and reverse");
    }

    /** 清单、模型魔数、原厂标定、座位与四窗布局、旋转车身空角必须匹配同一款车。 */
    private static void model(String id,int seats,int power,int limit) throws Exception {
        var spec=VehicleSpec.find(id);
        check(spec!=null&&spec.seats().length==seats&&spec.windows()==(seats==5?4:2),id+" seats");
        check(spec.power()==power&&Tune.STOCK.forCar(spec).top()==limit,id+" stock");
        check(spec.seats()[0][0]<0&&spec.seats()[1][0]>0,id+" driver side");
        try(var in=new java.io.DataInputStream(VehicleChecks.class.getResourceAsStream(spec.path()))){
            check(in.readInt()==(seats==5?VehicleRig.EXTENDED:VehicleRig.MAGIC),id+" mesh");
        }
        var box=CarBox.at(spec,Vec3.ZERO,45);
        check(box.touches(new AABB(-.1,.2,-.1,.1,.6,.1)),id+" cabin");
        check(!box.touches(new AABB(box.minX,0,box.minZ,box.minX+.1,1,box.minZ+.1)),id+" empty corner");
        check(!box.touches(new AABB(-1,-1,-1,1,0,1)),id+" floor");
        check(box.slices().size()>10,id+" rotated body");
        check(Math.abs(VehicleRig.wheelAngle(spec,-1,true))>Math.abs(VehicleRig.wheelAngle(spec,-1,false)),id+" steering");
        for(var kit:List.of(Tune.STOCK,Tune.STREET,Tune.RACE,Tune.DRIFT))drive(spec,kit);
    }

    /** 调用真实通道的编解码器，断言消息完整消费，音频之外的记录按字段做等值比较。 */
    private static <T extends CustomPacketPayload> T round(VehiclePackets.Channel<T> channel,T msg){
        var buffer=new FriendlyByteBuf(Unpooled.buffer());
        try{
            channel.codec().encode(buffer,msg);
            byte[] data=new byte[buffer.readableBytes()];
            buffer.getBytes(0,data);trace.update(data);
            T copy=channel.codec().decode(buffer);
            check(!buffer.isReadable()&&copy.type().equals(channel.type()),"wire type or trailing bytes");
            if(!(msg instanceof Cabin.Audio))check(copy.equals(msg),"wire roundtrip "+msg);
            return copy;
        }finally{buffer.release();}
    }

    /** 旧自定义包和新载荷都必须通过相同七条通道，拒绝超限车库；音频时间轴不受本机帧率影响。 */
    private static void packets(){
        round(VehiclePackets.ACTION,new Vehicles.Action(-2));
        round(VehiclePackets.ORDER,new Workshop.Order("youli_s12","ink"));
        round(VehiclePackets.WORKSHOP,new Workshop.Request(Workshop.FIT,42,0,Tune.RACE.bits()));
        round(VehiclePackets.ROSTER,new Workshop.Roster(List.of(new MotorPool.Entry(17,"yaosun_s7_r",3,Tune.DRIFT.bits()))));
        round(VehiclePackets.INPUT,new Cabin.Request(19,Cabin.SELECT,50,123,"音乐","[00:01]test"));
        round(VehiclePackets.INPUT,new Cabin.Request(19,Cabin.SEAT,4,123,"",""));
        var state=round(VehiclePackets.STATE,new Cabin.State(19,Cabin.MUSIC,35,123,50,3,200,true,5,"标题","歌词"));
        check(state.position(190)==3&&state.position(202)==4&&state.position(500)==50,"media clock");
        byte[] block=new byte[Cabin.BLOCK_BYTES];new Random(31).nextBytes(block);
        var sample=round(VehiclePackets.AUDIO,new Cabin.Audio(19,5,12,block));
        check(sample.index()==12&&sample.car()==19&&sample.revision()==5&&Arrays.equals(block,sample.bytes()),"audio");
        check(CabinCodec.pcm(block).remaining()==12800&&CabinCodec.pcm(null).getLong()==0,"audio gap");
        var buffer=new FriendlyByteBuf(Unpooled.buffer());
        try{
            buffer.writeByte(MotorPool.LIMIT+1);
            try{VehiclePackets.ROSTER.codec().decode(buffer);throw new AssertionError("oversized roster");}
            catch(IllegalArgumentException expected){check("Vehicle garage limit".equals(expected.getMessage()),"roster bound");}
        }finally{buffer.release();}
    }

    /** 通过实际存档编解码器保留两名车主的车型、漆色、配件和凭据，拒绝越界漆色。 */
    private static void garage(){
        var ops=net.minecraft.nbt.NbtOps.INSTANCE;
        var first=new MotorPool.Entry(71,"youli_s12",1,Tune.STREET.bits());
        var second=new MotorPool.Entry(-82,"yaosun_s7_r",3,Tune.DRIFT.bits());
        var records=com.mojang.serialization.Codec.unboundedMap(com.mojang.serialization.Codec.STRING,MotorPool.Entry.CODEC.listOf());
        var data=new net.minecraft.nbt.CompoundTag();
        data.put("garage",records.encodeStart(ops,Map.of("a",List.of(first,second),"b",List.of(second))).result().orElseThrow());
        var pool=MotorPool.CODEC.parse(ops,data).result().orElseThrow();
        check(pool.list("a").equals(List.of(first,second))&&pool.list("b").equals(List.of(second)),"garage owners");
        check(pool.list("unknown").isEmpty(),"garage privacy");
        check(MotorPool.CODEC.encodeStart(ops,pool).result().orElseThrow().equals(data),"garage save");
        var invalid=new MotorPool.Entry(71,"youli_s12",64,Tune.STREET.bits());
        check(MotorPool.Entry.CODEC.encodeStart(ops,invalid).error().isPresent(),"paint bound");
    }

    /** 先复用旧版配件穷举，再检查两车行为和消息，打印可跨目标比较的结果摘要。 */
    public static void main(String[] args) throws Exception {
        TuneChecks.main(args);
        check(DriverInput.axes(.7f,.7f,true).equals(new DriverInput(1,-1,true)),"forward left");
        check(DriverInput.axes(-1,-1,false).equals(new DriverInput(-1,1,false)),"back right");
        check(DriverInput.read(null).equals(DriverInput.NONE),"empty seat");
        model("yaosun_s7_r",2,280,120);
        model("youli_s12",5,145,105);
        packets();
        garage();
        check(trace.getValue()==0x0359a752L,"driving and wire trace "+Long.toHexString(trace.getValue()));
        System.out.printf("VEHICLE PASS trace=%08x%n",trace.getValue());
    }
}
