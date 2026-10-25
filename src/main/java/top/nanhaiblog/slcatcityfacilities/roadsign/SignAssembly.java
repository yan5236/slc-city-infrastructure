package top.nanhaiblog.slcatcityfacilities.roadsign;

import com.google.gson.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerPlayer;
import top.nanhaiblog.slcatcityfacilities.block.FacilityBlock;
import top.nanhaiblog.slcatcityfacilities.control.ControlAccess;
import top.nanhaiblog.slcatcityfacilities.compat.LoadedChunks;

/** 拼板事务与修订校验；每块保留完整独立存档副本，拆除原点块也不会丢失版面。 */
public final class SignAssembly {
    /** 拼装函数不持有全局世界引用。 */
    private SignAssembly() {}
    /** 返回同牌仍存在的成员；跨未加载区块拒绝修改，禁止强制加载或部分保存。 */
    public static List<SignEntity> members(SignEntity source,ServerPlayer player){
        var result=new ArrayList<SignEntity>();
        for(var item:source.members){var pos=BlockPos.of(item.getAsLong());
            if(!LoadedChunks.contains(source.getLevel(),pos)||player!=null&&!ControlAccess.allowed(player,pos,false))throw SignScene.invalid();
            if(source.getLevel().getBlockEntity(pos) instanceof SignEntity sign&&sign.assembly.equals(source.assembly))result.add(sign);
        }
        if(!result.contains(source))result.add(source);return result;
    }
    /** 接缝只连接同色、同朝向且边缘开放的板块；闭合外框与潜行放置保持独立。 */
    public static boolean joins(String first,String second,int dx,int dy){
        String family=SignCatalog.family(first);if(family.isEmpty()||!family.equals(SignCatalog.family(second)))return false;
        if(dx>0)return !first.endsWith("_right")&&!second.endsWith("_left");
        if(dx<0)return !first.endsWith("_left")&&!second.endsWith("_right");
        if(dy>0)return !first.contains("_bottom_")&&!second.contains("_top_");
        return !first.contains("_top_")&&!second.contains("_bottom_");
    }
    /** 放置时沿底板局部横向与竖向找唯一邻牌，不把已有两个设计自动合并。 */
    public static void place(SignEntity sign,LivingEntity placer){
        if(!(placer instanceof ServerPlayer player)||placer.isShiftKeyDown())return;
        if(SignCatalog.board(sign.model()).isEmpty()){SignSupports.place(sign,player);return;}
        Direction right=sign.getBlockState().getValue(FacilityBlock.FACING).getCounterClockWise();
        var candidates=new LinkedHashMap<String,SignEntity>();
        for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){var p=sign.getBlockPos().relative(right,d[0]).below(d[1]);
            if(LoadedChunks.contains(sign.getLevel(),p)&&sign.getLevel().getBlockEntity(p) instanceof SignEntity other
                    &&other.getBlockState().getValue(FacilityBlock.FACING)==sign.getBlockState().getValue(FacilityBlock.FACING)
                    &&joins(sign.model(),other.model(),d[0],d[1]))candidates.put(other.assembly,other);
        }
        if(candidates.size()!=1)return;
        var source=candidates.values().iterator().next();
        try{
            var list=members(source,player);if(list.size()>=64)throw SignScene.invalid();list.add(sign);
            int dx=(sign.getBlockPos().getX()-source.getBlockPos().getX())*right.getStepX()+(sign.getBlockPos().getZ()-source.getBlockPos().getZ())*right.getStepZ();
            int dy=source.getBlockPos().getY()-sign.getBlockPos().getY();
            int u=source.u+dx,v=source.v+dy;
            int minU=Math.min(u,list.stream().filter(s->s!=sign).mapToInt(s->s.u).min().orElse(0));
            int minV=Math.min(v,list.stream().filter(s->s!=sign).mapToInt(s->s.v).min().orElse(0));
            int maxU=Math.max(u,list.stream().filter(s->s!=sign).mapToInt(s->s.u).max().orElse(0));
            int maxV=Math.max(v,list.stream().filter(s->s!=sign).mapToInt(s->s.v).max().orElse(0));
            if(maxU-minU>=16||maxV-minV>=16)throw SignScene.invalid();
            var scene=expanded(source,minU,minV,maxU,maxV);
            var oldOrigin=sign.origin;double oldX=sign.shiftX,oldY=sign.shiftY,oldZ=sign.shiftZ;sign.origin=source.origin;
            sign.shiftX=source.shiftX;sign.shiftY=source.shiftY;sign.shiftZ=source.shiftZ;
            try{for(var member:list)checkBounds(member,player,source.yaw,source.pitch);}
            catch(IllegalArgumentException invalid){sign.origin=oldOrigin;sign.shiftX=oldX;sign.shiftY=oldY;sign.shiftZ=oldZ;throw invalid;}
            sign.assembly=source.assembly;sign.u=u;sign.v=v;
            var roster=new JsonArray();for(var member:list)roster.add(member.getBlockPos().asLong());
            long revision=source.revision+1;
            for(var member:list){member.scene=scene.deepCopy();member.members=roster.deepCopy();member.minU=minU;member.minV=minV;
                member.yaw=source.yaw;member.pitch=source.pitch;member.revision=revision;member.changed();}
        }catch(IllegalArgumentException invalid){player.displayClientMessage(net.minecraft.network.chat.Component.translatable("error.slcatcityfacilities.sign_assembly"),true);}
    }
    /** 原子保存整牌横移、高度和架高；检查旧修订及全组新旧范围，预检恢复临时姿态，失败不改版面或修订。 */
    public static void save(SignEntity source,ServerPlayer player,JsonObject data){
        if(SignScene.integer(data,"revision")!=source.revision)throw new IllegalArgumentException("error.slcatcityfacilities.config_changed");
        var scene=SignScene.checked(data.getAsJsonObject("scene"));
        if(scene.get("width").getAsDouble()!=source.scene.get("width").getAsDouble()||scene.get("height").getAsDouble()!=source.scene.get("height").getAsDouble())throw SignScene.invalid();
        double yaw=SignScene.number(data,"yaw",-180,180),pitch=SignScene.number(data,"pitch",-45,45);
        boolean structural=SignCatalog.board(source.model()).isEmpty();double limitY=structural?16:2;
        double lift=data.has("shiftY")?SignScene.number(data,"shiftY",-limitY,limitY)-source.shiftY:0;
        if(lift!=0&&structural)throw SignScene.invalid();
        double slide=data.has("shiftU")?SignScene.number(data,"shiftU",-2,2)-source.slide():0;if(slide!=0&&structural)throw SignScene.invalid();
        var right=source.getBlockState().getValue(FacilityBlock.FACING).getCounterClockWise();double moveX=slide*right.getStepX(),moveZ=slide*right.getStepZ();
        var list=members(source,player);
        double height=data.has("supportHeight")?SignScene.number(data,"supportHeight",1,SignCantilever.MAX_HEIGHT):source.supportHeight;
        if(height!=1&&!SignCantilever.adjustable(source.model()))throw SignScene.invalid();
        var offsets=SignSupports.resize(source,list,height);
        // 所有新旧显示范围都检查权限，不能通过旋转将内容伸入受保护方块。
        for(var member:list){
            checkBounds(member,player,source.yaw,source.pitch);double originalX=member.shiftX,originalY=member.shiftY,originalZ=member.shiftZ,originalHeight=member.supportHeight;var delta=offsets.getOrDefault(member,net.minecraft.world.phys.Vec3.ZERO);
            try{member.shiftX+=moveX+delta.x;member.shiftY+=lift+delta.y;member.shiftZ+=moveZ+delta.z;if(member==source)member.supportHeight=height;
                double limit=SignCatalog.board(member.model()).isEmpty()?16:2;
                if(Math.abs(member.shiftX)>2||Math.abs(member.shiftY)>limit||Math.abs(member.shiftZ)>2)throw SignScene.invalid();checkBounds(member,player,yaw,pitch);}
            finally{member.shiftX=originalX;member.shiftY=originalY;member.shiftZ=originalZ;member.supportHeight=originalHeight;}
        }
        long revision=source.revision+1;
        for(var member:list){if(member.revision!=source.revision)throw new IllegalArgumentException("error.slcatcityfacilities.config_changed");}
        for(var member:list){var delta=offsets.getOrDefault(member,net.minecraft.world.phys.Vec3.ZERO);member.scene=scene.deepCopy();member.yaw=yaw;member.pitch=pitch;member.shiftX+=moveX+delta.x;member.shiftY+=lift+delta.y;member.shiftZ+=moveZ+delta.z;if(member==source)member.supportHeight=height;member.revision=revision;member.changed();}
    }
    /** 正面边缘续板的放置前检查：只扩展唯一牌组，复用既有预算和完整显示范围权限，失败不创建方块或扣物品。 */
    public static void checkExtension(SignEntity source,SignEntity preview,ServerPlayer player){
        var list=members(source,player);if(list.size()>=64)throw SignScene.invalid();var right=source.getBlockState().getValue(FacilityBlock.FACING).getCounterClockWise();
        int u=source.u+(preview.getBlockPos().getX()-source.getBlockPos().getX())*right.getStepX()+(preview.getBlockPos().getZ()-source.getBlockPos().getZ())*right.getStepZ(),v=source.v+source.getBlockPos().getY()-preview.getBlockPos().getY();
        if(!joins(preview.model(),source.model(),source.u-u,source.v-v))throw SignScene.invalid();
        int minU=Math.min(u,list.stream().mapToInt(s->s.u).min().orElse(0)),maxU=Math.max(u,list.stream().mapToInt(s->s.u).max().orElse(0)),minV=Math.min(v,list.stream().mapToInt(s->s.v).min().orElse(0)),maxV=Math.max(v,list.stream().mapToInt(s->s.v).max().orElse(0));
        if(maxU-minU>=16||maxV-minV>=16)throw SignScene.invalid();
        expanded(source,minU,minV,maxU,maxV);
        for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){var pos=preview.getBlockPos().relative(right,d[0]).below(d[1]);
            if(!LoadedChunks.contains(source.getLevel(),pos))throw SignScene.invalid();
            if(source.getLevel().getBlockEntity(pos) instanceof SignEntity other&&other.getBlockState().getValue(FacilityBlock.FACING)==preview.getBlockState().getValue(FacilityBlock.FACING)&&joins(preview.model(),other.model(),d[0],d[1])&&!other.assembly.equals(source.assembly))throw SignScene.invalid();
        }
        if(player!=null){for(var member:list)checkBounds(member,player,source.yaw,source.pitch);checkBounds(preview,player,source.yaw,source.pitch);}
    }
    /** 扩展画布只平移图层逻辑坐标，不缩放已有内容；预检和正式拼装共用同一版面预算校验。 */
    private static JsonObject expanded(SignEntity source,int minU,int minV,int maxU,int maxV){
        var scene=source.scene.deepCopy();int x=(source.minU-minU)*512,y=(source.minV-minV)*512;
        for(var item:scene.getAsJsonArray("layers")){var layer=item.getAsJsonObject();layer.addProperty("x",layer.get("x").getAsDouble()+x);layer.addProperty("y",layer.get("y").getAsDouble()+y);}
        scene.addProperty("width",(maxU-minU+1)*512);scene.addProperty("height",(maxV-minV+1)*512);return SignScene.checked(scene);
    }
    /** 验证整个可见模型的已加载范围与建造权限；放置扩展和保存共用同一边界。 */
    private static void checkBounds(SignEntity member,ServerPlayer player,double yaw,double pitch){
        var bounds=member.bounds(yaw,pitch);
        for(BlockPos pos:BlockPos.betweenClosed((int)Math.floor(bounds.minX),(int)Math.floor(bounds.minY),(int)Math.floor(bounds.minZ),
                (int)Math.floor(bounds.maxX),(int)Math.floor(bounds.maxY),(int)Math.floor(bounds.maxZ)))
            if(!ControlAccess.allowed(player,pos,false))throw SignScene.invalid();
    }
}
