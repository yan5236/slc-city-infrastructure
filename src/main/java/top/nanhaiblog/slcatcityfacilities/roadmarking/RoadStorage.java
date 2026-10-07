package top.nanhaiblog.slcatcityfacilities.roadmarking;

import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import java.nio.file.Files;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import top.nanhaiblog.slcatcityfacilities.storage.SavedDataTypes;

/** 每个维度独立保存道路点和连接，不混入停车场数据，也不保存渲染缓存。 */
public final class RoadStorage extends SavedData {
    public static final Codec<RoadStorage> CODEC = Codec.PASSTHROUGH.xmap(
            value -> new RoadStorage(RoadGraphCodec.decode(value.convert(JsonOps.INSTANCE).getValue().getAsJsonObject())),
            value -> new Dynamic<>(JsonOps.INSTANCE, RoadGraphCodec.encode(value.graph)));
    private static final SavedDataTypes<RoadStorage> TYPE = SavedDataTypes.create("slcatcityfacilities_road_markings", () -> new RoadStorage(new RoadGraph()), CODEC);
    private final RoadGraph graph;
    private long savedRevision = -1;
    private final RoadWatch watch = new RoadWatch();
    /** 接收已通过解码校验的图，磁盘缺失时才使用空图。 */
    private RoadStorage(RoadGraph graph) { this.graph = graph; }
    /** 仅查询当前维度；已存在但无法解码的文件必须报错保留。 */
    public static RoadStorage get(ServerLevel level) {
        var found = TYPE.get(level.getDataStorage()); if (found != null) return found;
        if (Files.exists(TYPE.filePath(level))) throw new IllegalStateException("Road marking archive is damaged");
        return TYPE.computeIfAbsent(level.getDataStorage());
    }
    /** 返回服务器线程使用的领域图，所有结构修改仍必须经过图事务。 */
    public RoadGraph graph() { return graph; }
    /** 原生支撑替换后按方块索引更新依附点，半格跟随保留手动偏移；挖空保留原层和最后高度。
     * 没有道路档案时不创建新档案；恢复同层路面可使用持久化高度，任何无效结果保留完整旧图。
     */
    public static void surfaceChanged(ServerLevel level,net.minecraft.core.BlockPos pos,
            net.minecraft.world.level.block.state.BlockState before,net.minecraft.world.level.block.state.BlockState after) {
        if(before==null||before==after)return;var storage=TYPE.get(level.getDataStorage());if(storage==null)return;
        var heights=new java.util.LinkedHashMap<java.util.UUID,Double>();var previous=new java.util.LinkedHashMap<java.util.UUID,Double>();
        for(var point:storage.graph.pointsAt(pos.asLong())) {
            double old=RoadGround.top(before,level,pos,point.position()),next=RoadGround.top(after,level,pos,point.position());
            if(Double.isFinite(old))previous.put(point.id(),old);
            else old=point.surfaceHeight()==null?point.position().y():point.surfaceHeight();
            if(Double.isFinite(next)&&Math.abs(next-old)<=.50001
                    &&(point.surfaceHeight()==null||Math.abs(next-old)>1e-9||Math.abs(next-point.surfaceHeight())>1e-9))heights.put(point.id(),next);
            else if(!Double.isFinite(next)&&point.surfaceHeight()==null&&Double.isFinite(old))heights.put(point.id(),old);
        }
        try {storage.graph.followSurface(heights,previous);}
        catch(IllegalArgumentException invalid){System.getLogger(RoadStorage.class.getName()).log(System.Logger.Level.WARNING,"Road surface update retained its previous graph at "+pos,invalid);}
    }
    /** 同步仅查询已存在的道路存档；没有道路的维度不被无端创建新档案。 */
    public static void tick(net.minecraft.server.MinecraftServer server) {
        for (var level : server.getAllLevels()) {
            var storage = TYPE.get(level.getDataStorage());
            if (storage != null) storage.watch.tick(level, storage.graph);
        }
    }
    /** 业务修订变化自动触发保存，工具入口无需记住额外调用脏标记。 */
    @Override public boolean isDirty() { return super.isDirty() || savedRevision != graph.revision(); }
    /** 成功保存后记录修订基线，失败的写盘不会被标为已保存。 */
    @Override public void setDirty(boolean dirty) { super.setDirty(dirty); if (!dirty) savedRevision = graph.revision(); }
    //? if <1.21.11 {
    /*// 旧目标沿用同一结构化 Codec，不引入第二份道路字段布局。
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
