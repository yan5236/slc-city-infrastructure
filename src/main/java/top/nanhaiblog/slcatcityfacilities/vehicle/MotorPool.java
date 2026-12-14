package top.nanhaiblog.slcatcityfacilities.vehicle;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import top.nanhaiblog.slcatcityfacilities.storage.SavedDataTypes;

/** 主世界的个人车库。每次回收生成新凭据，跨维度读取；每条记录只允许成功部署一次。 */
final class MotorPool extends SavedData {
    static final int LIMIT=96;
    record Entry(long key,String model,int paint,int kit) {
        static final Codec<Entry> CODEC=RecordCodecBuilder.create(i->i.group(
            Codec.LONG.fieldOf("id").forGetter(Entry::key),Codec.STRING.fieldOf("model").forGetter(Entry::model),
            Codec.intRange(0,63).fieldOf("paint").forGetter(Entry::paint),
            Codec.INT.fieldOf("tune").forGetter(Entry::kit)).apply(i,Entry::new));
    }
    static final Codec<MotorPool> CODEC=RecordCodecBuilder.create(i->i.group(
        Codec.unboundedMap(Codec.STRING,Entry.CODEC.listOf()).fieldOf("garage").forGetter(pool->pool.saved)
    ).apply(i,MotorPool::new));
    private static final SavedDataTypes<MotorPool> TYPE=SavedDataTypes.create("slcatcityfacilities_garage",()->new MotorPool(Map.of()),CODEC);
    private final Map<String,List<Entry>> saved=new HashMap<>();
    private final Set<Long> deploying=new HashSet<>();

    /** 从存档恢复每人独立的列表，记录不可变，增删时替换整份个人列表。 */
    private MotorPool(Map<String,List<Entry>> source){saved.putAll(source);}

    /** 已有文件解码出错时禁止创建空存档覆盖原车库。 */
    static MotorPool get(ServerPlayer player){
        var world=player.level().getServer().overworld();
        var data=world.getDataStorage();
        var pool=TYPE.get(data);
        if(pool!=null)return pool;
        if(Files.exists(TYPE.filePath(world)))return null;
        return TYPE.computeIfAbsent(data);
    }

    /** 以服务器确认的车主身份取回车单，客户端不能指定别人的身份。 */
    List<Entry> list(String owner){return saved.getOrDefault(owner,List.of());}

    /** 将改装车放回原车主名下。容量耗尽或车主未知时原车保留在世界中。 */
    boolean store(Car car){
        var entries=list(car.owner);
        if(car.owner.isBlank()||entries.size()>=LIMIT)return false;
        var next=new ArrayList<>(entries);
        long id=UUID.randomUUID().getMostSignificantBits();
        next.add(0,new Entry(id,car.spec().id(),car.paint(),car.tune().bits()));
        saved.put(car.owner,List.copyOf(next));setDirty();
        return true;
    }

    /** 只接受本人当前仍持有的凭据。放置失败、事件取消和重入都不消耗记录。 */
    boolean deploy(ServerPlayer p,long id){
        String owner=p.getStringUUID();
        for(var row:list(owner)){
            if(row.key()!=id)continue;
            if(!Tune.valid(row.kit())||!deploying.add(id))return false;
            try{
                if(!CarUse.deploy(p,VehicleSpec.find(row.model()),row.paint(),Tune.load(row.kit())))return false;
                var next=new ArrayList<>(list(owner));next.remove(row);
                if(next.isEmpty())saved.remove(owner);else saved.put(owner,List.copyOf(next));
                setDirty();return true;
            }finally{deploying.remove(id);}
        }
        return false;
    }
    //? if <1.21.11 {
    /*// 旧版仍使用同一 Codec 写入复合标签，避免双份业务序列化。
    @Override
    //? if >=1.21.1 {
    public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
    //?} else {
    /^public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag) {
    ^///?}
        return tag.merge((net.minecraft.nbt.CompoundTag) CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, this).result().orElseThrow());
    }
    *///?}
}
