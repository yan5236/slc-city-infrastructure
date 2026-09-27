package top.nanhaiblog.slcatcityfacilities.item;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import top.nanhaiblog.slcatcityfacilities.control.ControlAccess;
import top.nanhaiblog.slcatcityfacilities.parking.ParkingRegion;
import top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity;
import com.google.gson.*;

/** 扳手自身保存短期选区状态，两角预览后再次右键保存，潜行右键随时取消。 */
public final class ParkingSelection {
    /** 选点不保存全局玩家表。 */
    private ParkingSelection() {}
    /** 标记来源设备身份、修订和超时，后续选点不能改写已被替换或编辑的设备。 */
    public static void begin(ServerPlayer player,RecognizerEntity reader,boolean safety) {
        var stack=player.getMainHandItem().is(top.nanhaiblog.slcatcityfacilities.registry.TrafficItems.CONFIGURATION_WRENCH.get())?player.getMainHandItem():player.getOffhandItem();
        JsonObject data=new JsonObject();data.addProperty("pos",reader.getBlockPos().asLong());data.addProperty("identity",reader.identity());
        data.addProperty("revision",reader.parking.revision);data.addProperty("safety",safety);data.addProperty("expires",player.level().getGameTime()+1200);
        data.addProperty("dimension",player.level().dimension().identifier().toString());PlateConfiguratorItem.value(stack,"parkingSelection",data.toString());message(player,"select_first");
    }
    /** 优先消费正在进行的选点；范围、权限或设备变化时清除选择并返回失败。 */
    public static InteractionResult use(UseOnContext context) {
        String raw=PlateConfiguratorItem.value(context.getItemInHand(),"parkingSelection");if(raw.isEmpty())return InteractionResult.PASS;
        if(!(context.getPlayer() instanceof ServerPlayer player))return InteractionResult.SUCCESS;
        try {
            if(player.isShiftKeyDown()) {PlateConfiguratorItem.value(context.getItemInHand(),"parkingSelection","");message(player,"selection_cancelled");return InteractionResult.SUCCESS;}
            var data=JsonParser.parseString(raw).getAsJsonObject();var root=BlockPos.of(data.get("pos").getAsLong());var corner=context.getClickedPos();
            if(!data.get("dimension").getAsString().equals(player.level().dimension().identifier().toString()) || player.level().getGameTime()>data.get("expires").getAsLong()
                    || !ControlAccess.allowed(player,root,false) || !ControlAccess.allowed(player,corner,true) || root.distSqr(corner)>128*128
                    || !(player.level().getBlockEntity(root) instanceof RecognizerEntity reader) || !reader.identity().equals(data.get("identity").getAsString())
                    || reader.parking.revision!=data.get("revision").getAsLong())throw new IllegalArgumentException();
            if(!data.has("first")) {data.addProperty("first",corner.asLong());message(player,"select_second");}
            else if(!data.has("second")) {data.addProperty("second",corner.asLong());preview((ServerLevel)player.level(),region(data));message(player,"select_confirm");}
            else {
                var area=region(data);if(!area.loaded((ServerLevel)player.level())
                        || root.distSqr(area.first())>128*128 || root.distSqr(area.second())>128*128
                        || !ControlAccess.allowed(player,area.first(),false) || !ControlAccess.allowed(player,area.second(),false))throw new IllegalArgumentException();
                if(data.get("safety").getAsBoolean())reader.parking.safety=area;else reader.parking.recognition=area;
                reader.parkingChanged();PlateConfiguratorItem.value(context.getItemInHand(),"parkingSelection","");message(player,"region_saved");return InteractionResult.SUCCESS;
            }
            PlateConfiguratorItem.value(context.getItemInHand(),"parkingSelection",data.toString());return InteractionResult.SUCCESS;
        }catch(RuntimeException invalid){PlateConfiguratorItem.value(context.getItemInHand(),"parkingSelection","");message(player,"selection_invalid");return InteractionResult.FAIL;}
    }
    /** 初次选区默认向上四格，后续可通过设备配置调整偏移和高度。 */
    private static ParkingRegion region(JsonObject data){return new ParkingRegion(BlockPos.of(data.get("first").getAsLong()),BlockPos.of(data.get("second").getAsLong()),0,4);}
    /** 使用原生粒子沿十二条边预览体积，不引入客户端全局渲染状态。 */
    private static void preview(ServerLevel level,ParkingRegion area) {
        var b=area.bounds();
        for(int axis=0;axis<3;axis++)for(int a=0;a<2;a++)for(int c=0;c<2;c++)for(int step=0;step<=32;step++) {
            double t=step/32.0,x=axis==0?b.minX+(b.maxX-b.minX)*t:a==0?b.minX:b.maxX;
            double y=axis==1?b.minY+(b.maxY-b.minY)*t:(axis==0?a:c)==0?b.minY:b.maxY;
            double z=axis==2?b.minZ+(b.maxZ-b.minZ)*t:c==0?b.minZ:b.maxZ;
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,x,y,z,1,0,0,0,0);
        }
    }
    /** 在动作栏提示当前步骤及取消方式，避免刷聊天记录。 */
    private static void message(ServerPlayer player,String key){player.displayClientMessage(net.minecraft.network.chat.Component.translatable("parking.slcatcityfacilities."+key),true);}
}
