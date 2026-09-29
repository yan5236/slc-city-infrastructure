package top.nanhaiblog.slcatcityfacilities.parking;

import net.minecraft.world.level.block.entity.BlockEntity;
import top.nanhaiblog.slcatcityfacilities.barrier.*;
import top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity;
import top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks;

/** 停车连接只接受识别器为起点，复用连接仪已有的权限与距离校验。 */
public final class ParkingLinks {
    /** 无状态端点规则不实例化。 */
    private ParkingLinks() {}
    /** 提供停车设备的持久身份，不将活动杆件当作主机端点。 */
    public static String identity(BlockEntity entity) {
        if(entity instanceof RecognizerEntity r)return r.identity();
        if(entity instanceof ParkingServerEntity s)return s.identity;
        if(entity instanceof BarrierEntity b && b.getBlockState().getBlock() instanceof BarrierBlock)return b.identity;
        return null;
    }
    /** 切换识别器与主机或服务器的连接；共闸服务器不一致、活动中或未知区块时拒绝修改。 */
    public static boolean connect(BlockEntity first,BlockEntity second) {
        if(!(first instanceof RecognizerEntity reader))return false;
        var p=reader.parking;var level=reader.getLevel();
        if(!(second instanceof ParkingServerEntity) && !(second instanceof BarrierEntity b && b.getBlockState().getBlock() instanceof BarrierBlock))return false;
        if(p.gate!=null && LoadedChunks.contains(level,p.gate)
                && (!(level.getBlockEntity(p.gate) instanceof BarrierEntity old) || !old.identity.equals(p.gateId))) {
            p.gate=null;p.gateId="";reader.parkingChanged();
        }
        if(second instanceof BarrierEntity gate && gate.getBlockState().getBlock() instanceof BarrierBlock) {
            if(gate.getBlockState().getValue(BarrierBlock.OPEN)||gate.getBlockState().getValue(BarrierBlock.STEP)!=0)throw invalid();
            if(p.gate!=null && (!p.gate.equals(gate.getBlockPos()) || !p.gateId.equals(gate.identity)))throw invalid();
            if(p.gate!=null) {gate.traffic.readers.remove(reader.getBlockPos());p.gate=null;p.gateId="";}
            else { validateGroup(reader,gate,p.server,p.serverId);p.gate=gate.getBlockPos();p.gateId=gate.identity;gate.traffic.readers.put(reader.getBlockPos(),reader.identity()); }
            gate.setChanged();reader.parkingChanged();return true;
        }
        if(second instanceof ParkingServerEntity server) {
            if(p.gate!=null) {
                if(!LoadedChunks.contains(level,p.gate) || !(level.getBlockEntity(p.gate) instanceof BarrierEntity gate) || !gate.identity.equals(p.gateId))throw invalid();
                if(gate.getBlockState().getValue(BarrierBlock.OPEN)||gate.getBlockState().getValue(BarrierBlock.STEP)!=0)throw invalid();
                validateGroup(reader,gate,server.getBlockPos(),server.identity);
            }
            if(server.getBlockPos().equals(p.server)&&server.identity.equals(p.serverId)) {p.server=null;p.serverId="";}
            else {server.lot();p.server=server.getBlockPos();p.serverId=server.identity;}
            reader.parkingChanged();return true;
        }return false;
    }
    /** 查询全部已连接端点，不能跳过未加载识别器造成跨停车场共用道闸。 */
    private static void validateGroup(RecognizerEntity reader,BarrierEntity gate,net.minecraft.core.BlockPos server,String id) {
        for(var link:gate.traffic.readers.entrySet()) {
            if(link.getKey().equals(reader.getBlockPos()))continue;
            if(!LoadedChunks.contains(reader.getLevel(),link.getKey()))throw invalid();
            if(reader.getLevel().getBlockEntity(link.getKey()) instanceof RecognizerEntity endpoint && endpoint.identity().equals(link.getValue())
                    && endpoint.cardReader()!=reader.cardReader())throw invalid();
            if(reader.getLevel().getBlockEntity(link.getKey()) instanceof RecognizerEntity other && other.identity().equals(link.getValue())
                    && other.parking.server!=null && server!=null && (!server.equals(other.parking.server)||!id.equals(other.parking.serverId))) {
                if(!LoadedChunks.contains(reader.getLevel(),other.parking.server))throw invalid();
                if(reader.getLevel().getBlockEntity(other.parking.server) instanceof ParkingServerEntity old && old.identity.equals(other.parking.serverId))throw invalid();
            }
        }
    }
    /** 返回可翻译的连接错误，不静默覆盖已有连接。 */
    private static IllegalArgumentException invalid() {return new IllegalArgumentException("error.slcatcityfacilities.parking_link");}
}
