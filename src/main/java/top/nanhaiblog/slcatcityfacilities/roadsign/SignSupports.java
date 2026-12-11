package top.nanhaiblog.slcatcityfacilities.roadsign;

import com.google.gson.JsonArray;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks;

/** 杆架按模型真实连接端口对接，杆径不随接长变化；整体角度共用拼装身份。 */
public final class SignSupports {
    /** 几何拼接不保存跨世界状态。 */
    private SignSupports(){}
    /** 这些杆件必须按真实端口放置；竖杆和可调悬臂也不能依赖归属格附近的旧吸附距离。 */
    public static boolean usesPorts(String model){return model.startsWith("post_")||SignCantilever.adjustable(model)||model.startsWith("arm_")||model.startsWith("truss_");}
    /** 将模型局部端口变换到未施加整体安装角度的世界位置。 */
    private static Vec3 port(SignEntity sign,com.google.gson.JsonElement entry){
        return port(sign,entry,sign.supportHeight);
    }
    /** 指定架高下的未旋转端口坐标，供装配与原子调整计算；不修改实体。 */
    private static Vec3 port(SignEntity sign,com.google.gson.JsonElement entry,double height){
        var p=entry.getAsJsonArray();double a=Math.toRadians(180-sign.getBlockState().getValue(FacilityBlock.FACING).toYRot()),x=p.get(0).getAsDouble(),z=p.get(2).getAsDouble(),y=p.get(1).getAsDouble();
        if(SignCantilever.adjustable(sign.model()))y=SignCantilever.portY(y,height);
        return new Vec3(sign.getBlockPos().getX()+.5+sign.shiftX+x*Math.cos(a)+z*Math.sin(a),sign.getBlockPos().getY()+sign.shiftY+y,sign.getBlockPos().getZ()+.5+sign.shiftZ-x*Math.sin(a)+z*Math.cos(a));
    }
    /** 返回型号受信端口列表，调用方不接受玩家提供的任意坐标。 */
    private static JsonArray ports(SignEntity sign){return SignCatalog.MODELS.get(sign.model()).getAsJsonArray("ports_m");}
    /** 返回端口的装配坐标；端口下标仅由当前型号目录生成。 */
    public static Vec3 endpoint(SignEntity sign,int index){return port(sign,ports(sign).get(index));}
    /** 从实际显示端口挑选兼容新部件的最近接口，应用整架旋转、俯仰和偏移；桁架不得误接端部立柱的竖向接口。 */
    public static int closestPort(SignEntity sign,Vec3 click,String incomingModel){
        int selected=-1;double best=Double.POSITIVE_INFINITY,a=Math.toRadians(180-sign.getBlockState().getValue(FacilityBlock.FACING).toYRot()-sign.yaw),pitch=Math.toRadians(sign.pitch);var offset=sign.offset(sign.yaw);
        for(int i=0;i<ports(sign).size();i++){
            if(!compatible(incomingModel,0,sign.model(),i))continue;
            var p=ports(sign).get(i).getAsJsonArray();double x=p.get(0).getAsDouble(),y=p.get(1).getAsDouble(),z=p.get(2).getAsDouble();if(SignCantilever.adjustable(sign.model()))y=SignCantilever.portY(y,sign.supportHeight);
            double yy=y*Math.cos(pitch)-z*Math.sin(pitch),zz=y*Math.sin(pitch)+z*Math.cos(pitch);
            var world=new Vec3(sign.getBlockPos().getX()+.5+offset.x+x*Math.cos(a)+zz*Math.sin(a),sign.getBlockPos().getY()+offset.y+yy,sign.getBlockPos().getZ()+.5+offset.z-x*Math.sin(a)+zz*Math.cos(a));
            double distance=world.distanceToSqr(click);if(distance<best){best=distance;selected=i;}
        }return selected;
    }
    /** 竖杆只接竖向接口，悬臂横杆只接侧端；桁架仅与另一桁架或门架横向座配对，避免最近点吸错方向。 */
    private static boolean compatible(String first,int a,String second,int b){
        boolean vertical=first.startsWith("post_")||SignCantilever.adjustable(first);
        if(vertical&&(second.startsWith("arm_")||second.startsWith("truss_")||(SignCantilever.adjustable(second)||second.startsWith("gantry_end_"))&&b>=2))return false;
        if(first.startsWith("arm_")&&SignCantilever.adjustable(second)&&b<2)return false;
        if(!first.startsWith("truss_")&&!second.startsWith("truss_"))return true;
        return (first.startsWith("truss_")||first.startsWith("gantry_end_")&&a==2)
                &&(second.startsWith("truss_")||second.startsWith("gantry_end_")&&b==2);
    }
    /** 任一端口已有同组部件或成员未加载时拒绝重复安装；竖向端口也不能重复塞入第二根杆。 */
    public static boolean occupied(SignEntity source,int index){
        var point=endpoint(source,index);
        List<SignEntity> members;try{members=SignAssembly.members(source,null);}catch(IllegalArgumentException unavailable){return true;}
        for(var other:members)if(other!=source)for(var entry:ports(other))if(port(other,entry).distanceToSqr(point)<1e-8)return true;
        return false;
    }
    /** 计算横杆的预测安装姿态，不写世界；直接对接指定端口，允许连接已升高、跨越原归属格的上横杆。 */
    public static SignEntity armPreview(BlockPos target,net.minecraft.world.level.block.state.BlockState state,SignEntity source,int sourcePort,int ownPort){
        var preview=new SignEntity(target,state);var delta=endpoint(source,sourcePort).subtract(endpoint(preview,ownPort));
        if(Math.abs(delta.x)>2||Math.abs(delta.y)>16||Math.abs(delta.z)>2)throw SignScene.invalid();
        preview.shiftX=delta.x;preview.shiftY=delta.y;preview.shiftZ=delta.z;preview.origin=source.origin;preview.yaw=source.yaw;preview.pitch=source.pitch;return preview;
    }
    /** 原生放置前校验整组权限、预算和新几何覆盖范围，失败不消耗物品也不修改旧架子。 */
    public static void checkArm(SignEntity preview,SignEntity source,ServerPlayer player){
        if(SignAssembly.members(source,player).size()>=64)throw SignScene.invalid();var b=preview.bounds(preview.yaw,preview.pitch);
        for(BlockPos pos:BlockPos.betweenClosed(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ)))
            if(!top.nanhaiblog.slcatcityfacilities.control.ControlAccess.allowed(player,pos,false))throw SignScene.invalid();
    }
    /** 双端应用同一横杆姿态，客户端即时预测，服务端重新检查并加入原组；自由放置继续沿用近邻吸附。 */
    public static void placeArm(SignEntity sign,net.minecraft.world.entity.LivingEntity placer,SignEntity source,int sourcePort,int ownPort){
        if(placer==null||placer.isShiftKeyDown())return;
        if(source==null){if(placer instanceof ServerPlayer player)place(sign,player);return;}
        var preview=armPreview(sign.getBlockPos(),sign.getBlockState(),source,sourcePort,ownPort);
        sign.shiftX=preview.shiftX;sign.shiftY=preview.shiftY;sign.shiftZ=preview.shiftZ;sign.origin=preview.origin;sign.yaw=preview.yaw;sign.pitch=preview.pitch;
        if(placer instanceof ServerPlayer player){
            checkArm(sign,source,player);var members=SignAssembly.members(source,player);sign.assembly=source.assembly;members.add(sign);var roster=new JsonArray();for(var member:members)roster.add(member.getBlockPos().asLong());long revision=source.revision+1;
            for(var member:members){member.members=roster.deepCopy();member.revision=revision;member.changed();}
        }else sign.changed();
    }
    /** 按旧端口连接关系计算架高变化所需的整组位移；相连横杆随接口移动，冲突闭环明确拒绝，不部分修改实体。 */
    public static Map<SignEntity,Vec3> resize(SignEntity source,List<SignEntity> members,double height){
        if(height==source.supportHeight)return Map.of();
        var old=new LinkedHashMap<SignEntity,List<Vec3>>();for(var member:members){var points=new ArrayList<Vec3>();for(var entry:ports(member))points.add(port(member,entry));old.put(member,points);}
        var changes=new ArrayList<Vec3>();for(int i=0;i<ports(source).size();i++)changes.add(port(source,ports(source).get(i),height).subtract(old.get(source).get(i)));
        var offsets=new LinkedHashMap<SignEntity,Vec3>();offsets.put(source,Vec3.ZERO);var queue=new ArrayDeque<SignEntity>();queue.add(source);
        while(!queue.isEmpty()){
            var a=queue.removeFirst();for(var b:members)if(b!=a)for(int i=0;i<old.get(a).size();i++)for(int j=0;j<old.get(b).size();j++)if(old.get(a).get(i).distanceToSqr(old.get(b).get(j))<1e-8){
                var delta=offsets.get(a).add(a==source?changes.get(i):Vec3.ZERO).subtract(b==source?changes.get(j):Vec3.ZERO);
                if(offsets.containsKey(b)){if(offsets.get(b).distanceToSqr(delta)>1e-8)throw SignScene.invalid();}
                else{offsets.put(b,delta);queue.add(b);}
            }
        }return offsets;
    }
    /** 只在放置邻域内寻找同材质、兼容的端口，选择误差最小的一对；桁架不吸到竖向接口，不扫描整张地图。 */
    public static void place(SignEntity sign,ServerPlayer player){
        var own=SignCatalog.MODELS.get(sign.model()).getAsJsonArray("ports_m");if(own.isEmpty())return;
        SignEntity source=null;Vec3 delta=Vec3.ZERO;double best=.81*.81;
        for(BlockPos pos:BlockPos.betweenClosed(sign.getBlockPos().offset(-2,-2,-2),sign.getBlockPos().offset(2,2,2))){
            if(pos.equals(sign.getBlockPos())||!LoadedChunks.contains(sign.getLevel(),pos)||!(sign.getLevel().getBlockEntity(pos) instanceof SignEntity other)
                    ||!SignCatalog.board(other.model()).isEmpty()||other.getBlockState().getValue(FacilityBlock.FACING)!=sign.getBlockState().getValue(FacilityBlock.FACING)
                    ||other.model().endsWith("black")!=sign.model().endsWith("black"))continue;
            var otherPorts=ports(other);for(int end=0;end<otherPorts.size();end++)for(int start=0;start<own.size();start++){
                if(!compatible(sign.model(),start,other.model(),end))continue;
                var diff=port(other,otherPorts.get(end)).subtract(port(sign,own.get(start)));double distance=diff.lengthSqr();
                if(distance<best){best=distance;delta=diff;source=other;}
            }
        }
        if(source==null)return;
        try{
            var members=SignAssembly.members(source,player);if(members.size()>=64)throw SignScene.invalid();
            sign.shiftX=delta.x;sign.shiftY=delta.y;sign.shiftZ=delta.z;sign.origin=source.origin;sign.yaw=source.yaw;sign.pitch=source.pitch;
            for(BlockPos pos:BlockPos.betweenClosed(BlockPos.containing(sign.bounds(sign.yaw,sign.pitch).minX,sign.bounds(sign.yaw,sign.pitch).minY,sign.bounds(sign.yaw,sign.pitch).minZ),BlockPos.containing(sign.bounds(sign.yaw,sign.pitch).maxX,sign.bounds(sign.yaw,sign.pitch).maxY,sign.bounds(sign.yaw,sign.pitch).maxZ)))
                if(!top.nanhaiblog.slcatcityfacilities.control.ControlAccess.allowed(player,pos,false))throw SignScene.invalid();
            sign.assembly=source.assembly;members.add(sign);var roster=new JsonArray();for(var member:members)roster.add(member.getBlockPos().asLong());long revision=source.revision+1;
            for(var member:members){member.members=roster.deepCopy();member.revision=revision;member.changed();}
        }catch(IllegalArgumentException invalid){sign.shiftX=sign.shiftY=sign.shiftZ=sign.yaw=sign.pitch=0;sign.origin=sign.getBlockPos();}
    }
}
