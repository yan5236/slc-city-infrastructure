package top.nanhaiblog.slcatcityfacilities.barrier;

import com.google.gson.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks;
import top.nanhaiblog.slcatcityfacilities.parking.*;
import top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity;

/** 单根道闸的服务端协调器；识别器只提交候选，抬杆、记账和防夹由同一主线程串行推进。 */
public final class GateTraffic {
    public final Map<BlockPos,String> readers=new LinkedHashMap<>();
    private final Set<UUID> suppressed=new HashSet<>();
    private final Map<String,Long> arrivals=new HashMap<>();
    private UUID active;
    private UUID cardHolder;
    private BlockPos source;
    private long clearSince=-1;
    private boolean closing;
    private record Candidate(RecognizerEntity reader, Entity vehicle, String plate, long arrived) {}

    /** 手动刷卡只在本闸空闲且全部区域可确认时放行；成功抬杆才记账，并跟踪持卡者及其载具离区。 */
    public String swipe(ServerLevel level, BarrierEntity gate, RecognizerEntity reader,
            net.minecraft.server.level.ServerPlayer player, ParkingLot lot, String id) {
        if (!reader.cardReader() || !reader.identity().equals(readers.get(reader.getBlockPos()))) return "offline";
        if (active != null || closing || gate.getBlockState().getValue(BarrierBlock.OPEN)
                || gate.getBlockState().getValue(BarrierBlock.STEP) != 0) return "waiting";
        for (var link : readers.entrySet()) {
            if (!LoadedChunks.contains(level, link.getKey()) || !(level.getBlockEntity(link.getKey()) instanceof RecognizerEntity endpoint)
                    || !endpoint.identity().equals(link.getValue()) || !endpoint.cardReader()
                    || !gate.getBlockPos().equals(endpoint.parking.gate) || !gate.identity.equals(endpoint.parking.gateId)
                    || endpoint.parking.recognition == null || endpoint.parking.safety == null
                    || !endpoint.parking.recognition.loaded(level) || !endpoint.parking.safety.loaded(level)) return "unloaded";
        }
        String reason = lot.cards.reason(id, reader.parking.exit, lot.remaining());
        if (!reason.isEmpty()) return reason;
        if (!command(level, gate.getBlockPos(), gate, true)) return "gate_blocked";
        if (!lot.cards.admit(id, reader.parking.exit, lot.remaining(), System.currentTimeMillis()))
            throw new IllegalStateException("Card admission changed on server thread");
        lot.log(id, reader.parking.exit ? "card_exit" : "card_entry", label(level, reader) + " " + player.getUUID());
        active = player.getRootVehicle().getUUID(); cardHolder = player.getUUID(); source = reader.getBlockPos(); clearSince = -1;
        reader.display(1, id, "", lot); gate.setChanged(); return "";
    }

    /** 每个落杆动画刻重新确认防夹，避免两次识别扫描之间走入区域的玩家被继续压杆。 */
    public boolean blocksClosing(ServerLevel level) {
        for(var link:readers.entrySet()) {
            if(!LoadedChunks.contains(level,link.getKey()))return true;
            if(!(level.getBlockEntity(link.getKey()) instanceof RecognizerEntity reader) || !reader.identity().equals(link.getValue()))return true;
            var area=reader.parking.safety;
            if(area==null || !area.loaded(level))return true;
            if(!level.getEntities((Entity)null,area.bounds(),e->e.isAlive()&&!e.isSpectator()&&(e instanceof LivingEntity || VehiclePlates.supported(e))).isEmpty())return true;
        }return false;
    }

    /** 将通行锁、已放行实体和连接端点持久化，重载后不会重复扣位或立即记为出场。 */
    public String encode() {
        JsonObject data=new JsonObject(); JsonArray links=new JsonArray();
        readers.forEach((p,id)->{JsonObject link=new JsonObject();link.addProperty("pos",p.asLong());link.addProperty("id",id);links.add(link);});
        data.add("readers",links); JsonArray ignored=new JsonArray(); suppressed.forEach(id->ignored.add(id.toString())); data.add("suppressed",ignored);
        if(active!=null) data.addProperty("active",active.toString()); if(source!=null) data.addProperty("source",source.asLong());
        if(cardHolder!=null) data.addProperty("cardHolder",cardHolder.toString());
        data.addProperty("closing",closing); return data.toString();
    }
    /** 恢复设备组和通行锁；重启后重新计算空闲延迟，绝不沿用过期倒计时。 */
    public void load(String text) {
        if(text.isEmpty()) return; var data=JsonParser.parseString(text).getAsJsonObject(); readers.clear(); suppressed.clear();
        data.getAsJsonArray("readers").forEach(v->{var o=v.getAsJsonObject();readers.put(BlockPos.of(o.get("pos").getAsLong()),o.get("id").getAsString());});
        data.getAsJsonArray("suppressed").forEach(v->suppressed.add(UUID.fromString(v.getAsString())));
        active=data.has("active")?UUID.fromString(data.get("active").getAsString()):null; source=data.has("source")?BlockPos.of(data.get("source").getAsLong()):null;
        cardHolder=data.has("cardHolder")?UUID.fromString(data.get("cardHolder").getAsString()):null;
        closing=data.get("closing").getAsBoolean(); clearSince=-1;
    }
    /** 每五刻只扫描本闸已连接区域；缺失区域或区块时保持安全，不扫描全世界设施。 */
    public void tick(ServerLevel level, BlockPos pos, BarrierEntity gate) {
        if(readers.isEmpty()) return;
        String before=encode(); List<RecognizerEntity> loaded=new ArrayList<>(); boolean complete=true;
        for(var link:new ArrayList<>(readers.entrySet())) {
            if(!LoadedChunks.contains(level,link.getKey())) {complete=false;continue;}
            if(!(level.getBlockEntity(link.getKey()) instanceof RecognizerEntity reader) || !reader.identity().equals(link.getValue())
                    || !pos.equals(reader.parking.gate) || !gate.identity.equals(reader.parking.gateId)) {
                // 抬杆期间失去区域来源不能视为空区；完全落杆时才清理已拆除端点。
                if(active!=null || gate.getBlockState().getValue(BarrierBlock.OPEN) || gate.getBlockState().getValue(BarrierBlock.STEP)>0)complete=false;
                else readers.remove(link.getKey());continue;
            }
            loaded.add(reader);
            if(reader.parking.recognition==null || reader.parking.safety==null || !reader.parking.recognition.loaded(level) || !reader.parking.safety.loaded(level)) complete=false;
        }
        if(!complete) {
            loaded.forEach(r->r.display(2,r.parking.plate,"unloaded",null)); clearSince=-1;
            if(gate.getBlockState().getValue(BarrierBlock.STEP)>0) command(level,pos,gate,true);
            save(gate,before); return;
        }
        Set<UUID> within=new HashSet<>(); boolean occupied=false, activePresent=false;
        List<Candidate> candidates=new ArrayList<>(); Set<String> seen=new HashSet<>();
        for(var reader:loaded) {
            var p=reader.parking;
            var vehicles=level.getEntities((Entity)null,p.recognition.bounds(),e->e.isAlive()&&!e.isSpectator()
                    && (reader.cardReader() ? e.getUUID().equals(active) || e.getUUID().equals(cardHolder) : !VehiclePlates.read(e).isEmpty()));
            vehicles.sort(Comparator.comparing(e->e.getUUID().toString()));
            for(var e:vehicles) {
                within.add(e.getUUID());
                if((e.getUUID().equals(active) || e.getUUID().equals(cardHolder)) && (reader.cardReader() || reader.getBlockPos().equals(source))) activePresent=true;
                if(reader.cardReader()) continue;
                if(suppressed.contains(e.getUUID())) continue;
                String key=reader.identity()+":"+e.getUUID(); seen.add(key);
                long arrival=arrivals.computeIfAbsent(key,k->level.getGameTime()); candidates.add(new Candidate(reader,e,VehiclePlates.read(e),arrival));
            }
            var bodies=level.getEntities((Entity)null,p.safety.bounds(),e->e.isAlive()&&!e.isSpectator()&&(e instanceof LivingEntity || VehiclePlates.supported(e)));
            if(!bodies.isEmpty()) occupied=true;
            bodies.forEach(e->within.add(e.getUUID()));
        }
        arrivals.keySet().retainAll(seen); suppressed.removeIf(id->!within.contains(id));
        if(active!=null || closing || gate.getBlockState().getValue(BarrierBlock.OPEN) || gate.getBlockState().getValue(BarrierBlock.STEP)>0) {
            if(occupied || activePresent) { clearSince=-1; closing=false; command(level,pos,gate,true); }
            else if(closing && gate.getBlockState().getValue(BarrierBlock.STEP)==0 && !gate.getBlockState().getValue(BarrierBlock.OPEN)) {
                active=null;cardHolder=null;source=null;closing=false;clearSince=-1;
            } else {
                if(clearSince<0) clearSince=level.getGameTime();
                if(level.getGameTime()-clearSince>=40) { command(level,pos,gate,false); closing=true; }
            }
        }
        candidates.sort(Comparator.comparingLong(Candidate::arrived).thenComparing(c->c.reader.getBlockPos().asLong()).thenComparing(c->c.vehicle.getUUID()));
        Set<RecognizerEntity> displayed=new HashSet<>();
        for(var candidate:candidates) {
            var reader=candidate.reader; if(!displayed.add(reader)) continue;
            reader.parking.target=candidate.vehicle.getUUID();
            ParkingLot lot=lot(level,reader); String rejection=lot==null?"offline":lot.reason(candidate.plate,reader.parking.exit);
            if(!rejection.isEmpty()) {
                reader.display(2,candidate.plate,rejection,lot);
                if(lot!=null) reader.parking.rejection(lot,candidate.plate,rejection,label(level, reader)); continue;
            }
            if(active!=null || closing || gate.getBlockState().getValue(BarrierBlock.STEP)!=0 || gate.getBlockState().getValue(BarrierBlock.OPEN)) {
                reader.display(3,candidate.plate,"waiting",lot);continue;
            }
            if(!command(level,pos,gate,true)) {reader.display(2,candidate.plate,"gate_blocked",lot);continue;}
            // 服务端主线程内启动成功与记账之间没有其他请求插入。
            if(!lot.admit(candidate.plate,reader.parking.exit,label(level, reader))) throw new IllegalStateException("Parking admission changed on server thread");
            active=candidate.vehicle.getUUID();source=reader.getBlockPos();suppressed.add(active);reader.parking.resetEvent();
            reader.display(1,candidate.plate,"",lot);
        }
        for(var reader:loaded) if(!displayed.contains(reader)) {
            reader.parking.target=null;
            var lot=lot(level,reader);
            if(active!=null && reader.getBlockPos().equals(source)) reader.display(1,reader.parking.plate,"",lot);
            else {reader.display(0,"",lot==null?"offline":"",lot);reader.parking.resetEvent();}
        }
        save(gate,before);
    }
    /** 只读取已加载且身份一致的服务器，拆除或复制替换不能接管旧连接。 */
    public static ParkingLot lot(ServerLevel level, RecognizerEntity reader) {
        var p=reader.parking;
        if(p.server==null || !LoadedChunks.contains(level,p.server) || !(level.getBlockEntity(p.server) instanceof ParkingServerEntity server)
                || !server.identity.equals(p.serverId)) return null;
        try {return server.lot();} catch(IllegalArgumentException|IllegalStateException damaged) {return null;}
    }
    /** 统一远程运动入口返回启动结果，失败时绝不记账。 */
    private static boolean command(ServerLevel level,BlockPos pos,BarrierEntity gate,boolean open) {
        return ((BarrierBlock)gate.getBlockState().getBlock()).remote(level,pos,gate,open);
    }
    /** 使用已确认的服务端世界和读取器坐标生成日志来源，避免读取器暂时脱离世界时解引用空值。 */
    private static String label(ServerLevel level, RecognizerEntity reader) {return (reader.parking.exit?"exit":"entry")+" "+level.dimension().identifier()+" "+reader.getBlockPos().toShortString();}
    /** 仅当持久控制字段改变时标记主机，计时器和排队扫描不产生存档写放大。 */
    private void save(BarrierEntity gate,String before) {if(!before.equals(encode()))gate.setChanged();}
}
