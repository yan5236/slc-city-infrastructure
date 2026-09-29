package top.nanhaiblog.slcatcityfacilities.network;

import com.google.gson.*;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import top.nanhaiblog.slcatcityfacilities.control.ControlAccess;
import top.nanhaiblog.slcatcityfacilities.item.*;
import top.nanhaiblog.slcatcityfacilities.parking.*;
import top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity;
//? if fabric {
/*import top.nanhaiblog.slcatcityfacilities.platform.fabric.network.ServerTransport;
*///?} else {
import top.nanhaiblog.slcatcityfacilities.platform.neoforge.network.ServerTransport;
//?}

/** 停车界面复用已有配置会话和有界响应；所有写入在服务端验证后原子应用。 */
public final class ParkingNetworking {
    /** 配置路由无静态业务状态。 */
    private ParkingNetworking() {}
    /** 建立工具会话；实体交互必须通过建造权限、距离和载具类型检查。 */
    public static void openPlate(ServerPlayer player,InteractionHand hand,Entity target) {
        if(!player.mayBuild() || player.isSpectator() || !(player.getItemInHand(hand).getItem() instanceof PlateConfiguratorItem))return;
        if(target!=null && !allowed(player,target))return;
        var stack=player.getItemInHand(hand);String id=PlateConfiguratorItem.value(stack,"plateToolId");
        if(id.isEmpty()){id=UUID.randomUUID().toString();PlateConfiguratorItem.value(stack,"plateToolId",id);}
        var session=ConfigSessions.get(player).open(player,player.blockPosition(),id);session.mode="plate";session.hand=hand;session.target=target==null?null:target.getUUID();
        ServerTransport.send(player,new ConfigResponse(session.token,new UUID(0,0),"open",snapshot(player,session).toString()));
    }
    /** 检查当前载具仍在本维度可交互范围内，并执行原生位置保护判断。 */
    public static boolean allowed(ServerPlayer player,Entity entity) {
        return entity.isAlive() && VehiclePlates.supported(entity) && ControlAccess.allowed(player,entity.blockPosition(),true);
    }
    /** 重验工具身份、当前手和目标；换物品、目标离开或卸载都使会话失效。 */
    public static boolean validPlate(ServerPlayer player,ConfigSessions.Session s) {
        if(!player.mayBuild() || player.isSpectator() || !(player.getItemInHand(s.hand).getItem() instanceof PlateConfiguratorItem)
                || !PlateConfiguratorItem.value(player.getItemInHand(s.hand),"plateToolId").equals(s.identity))return false;
        Entity target=s.target==null?null:((ServerLevel)player.level()).getEntity(s.target);
        return s.target==null || target!=null && allowed(player,target);
    }
    /** 小设备快照不包含完整名单或日志，分页另行请求。 */
    public static JsonObject snapshot(ServerPlayer player,ConfigSessions.Session s) {
        JsonObject data=new JsonObject();data.addProperty("pos",s.pos.asLong());data.addProperty("identity",s.identity);
        if(s.mode.equals("plate")) {
            data.addProperty("kind","plate");data.addProperty("plate",PlateConfiguratorItem.value(player.getItemInHand(s.hand),"plate"));
            Entity target=s.target==null?null:((ServerLevel)player.level()).getEntity(s.target);
            data.addProperty("target",target!=null);data.addProperty("current",target==null?"":VehiclePlates.read(target));return data;
        }
        var entity=player.level().getBlockEntity(s.pos);
        if(entity instanceof RecognizerEntity reader) {
            data=reader.parking.encode();data.addProperty("pos",s.pos.asLong());data.addProperty("identity",s.identity);data.addProperty("kind","recognizer");data.addProperty("cardReader",reader.cardReader());return data;
        }
        if(!(entity instanceof ParkingServerEntity server))throw invalid();
        var lot=server.lot();ParkingPayments.requireManager(player,lot);data.addProperty("kind","parking");data.addProperty("revision",lot.revision);
        data.add("rate",lot.rate.encode());data.addProperty("currency",lot.currency);data.addProperty("missing",lot.missing);
        data.addProperty("missingPrice",lot.missingPrice);data.addProperty("gameDisplay",lot.gameDisplay);
        data.addProperty("balance",lot.balance);data.addProperty("proprietor",lot.proprietor);data.addProperty("admin",ParkingPayments.admin(player));
        JsonArray currencies=new JsonArray(); JsonObject emerald=new JsonObject();emerald.addProperty("id",ParkingCurrencies.EMERALD);
        emerald.addProperty("name","Emerald");emerald.addProperty("decimals",0);currencies.add(emerald);
        for(var currency:ParkingCurrencies.all()) { JsonObject row=new JsonObject();row.addProperty("id",currency.id());row.addProperty("name",currency.name());row.addProperty("decimals",currency.decimals());currencies.add(row); }
        data.add("currencies",currencies);
        data.addProperty("capacity",lot.capacity);data.addProperty("remaining",lot.remaining());data.addProperty("zone",lot.zone);
        data.addProperty("present",lot.present.size()+lot.cards.present());data.addProperty("residents",lot.residents.size());return data;
    }
    /** 分派停车及工具动作，不允许进入信号灯目录写入路径。 */
    public static JsonObject execute(ServerPlayer player,ConfigSessions.Session s,String action,JsonObject data) {
        if(action.equals("refresh") || action.equals("abort"))return snapshot(player,s);
        if(!action.equals("parking"))throw invalid();String op=data.get("op").getAsString();
        if(s.mode.equals("plate")) {
            if(op.equals("plate_save") && s.target==null)PlateConfiguratorItem.value(player.getItemInHand(s.hand),"plate",PlateText.validate(data.get("plate").getAsString()));
            else if((op.equals("bind")||op.equals("clear")) && s.target!=null) {
                var target=((ServerLevel)player.level()).getEntity(s.target);
                if(target==null || !allowed(player,target) || !VehiclePlates.read(target).equals(data.get("current").getAsString()))throw changed();
                VehiclePlates.write(target,op.equals("clear")?"":PlateText.validate(PlateConfiguratorItem.value(player.getItemInHand(s.hand),"plate")));
            }else throw invalid();return snapshot(player,s);
        }
        var entity=player.level().getBlockEntity(s.pos);
        if(entity instanceof RecognizerEntity reader) {
            if(reader.parking.revision!=data.get("revision").getAsBigDecimal().longValueExact())throw changed();
            if(op.equals("select"))ParkingSelection.begin(player,reader,data.get("safety").getAsBoolean());
            else if(op.equals("recognizer_save")) {
                var text=ParkingText.decode(data.getAsJsonArray("templates"));boolean exit=data.get("exit").getAsBoolean();
                var recognition=adjust(reader.parking.recognition,data,"recognition");var safety=adjust(reader.parking.safety,data,"safety");
                reader.parking.text=text;reader.parking.exit=exit;reader.parking.recognition=recognition;reader.parking.safety=safety;reader.parkingChanged();
            }else throw invalid();return snapshot(player,s);
        }
        if(!(entity instanceof ParkingServerEntity server))throw invalid();var lot=server.lot();
        ParkingPayments.requireManager(player,lot);
        if(op.equals("page"))return page(lot,data);
        if(lot.revision!=data.get("revision").getAsBigDecimal().longValueExact())throw changed();
        String actor=player.getUUID().toString();
        switch(op) {
            case "card_issue" -> CardAccess.issue(player,server);
            case "card_revoke" -> {
                String id=UUID.fromString(data.get("card").getAsString()).toString();
                if(!data.get("confirmed").getAsBoolean() || !lot.cards.revoke(id))throw invalid();
                lot.log(id,"card_revoked",actor);
            }
            case "settings" -> lot.configure(data.get("capacity").getAsBigDecimal().intValueExact(),data.get("zone").getAsString(),actor);
            case "billing" -> {
                String currency=data.get("currency").getAsString();
                if(!currency.equals(lot.currency) && !currency.equals(ParkingCurrencies.EMERALD) && ParkingCurrencies.find(currency)==null)throw invalid();
                lot.billing(ParkingRate.decode(data.getAsJsonObject("rate")),currency,data.get("missing").getAsString(),
                        ParkingRate.number(data,"missingPrice"),data.get("gameDisplay").getAsBoolean(),actor);
            }
            case "withdraw" -> ParkingPayments.withdraw(player,lot);
            case "owner" -> {
                if(!ParkingPayments.admin(player))throw invalid();
                lot.proprietor=UUID.fromString(data.get("proprietor").getAsString()).toString();lot.log("","owner",actor+" -> "+lot.proprietor);
            }
            case "resident_add","resident_remove" -> lot.resident(data.get("plate").getAsString(),op.equals("resident_add"),actor);
            case "remove" -> lot.remove(PlateText.validate(data.get("plate").getAsString()),actor);
            default -> throw invalid();
        }return snapshot(player,s);
    }
    /** 高度编辑只能调整已有选区，不接受客户端任意更换世界坐标。 */
    private static ParkingRegion adjust(ParkingRegion current,JsonObject data,String key) {
        if(current==null)return null;
        return new ParkingRegion(current.first(),current.second(),data.get(key+"Offset").getAsBigDecimal().intValueExact(),data.get(key+"Height").getAsBigDecimal().intValueExact());
    }
    /** 每次最多八条记录，日志倒序显示；返回修订使后续删除能发现并发变化。 */
    private static JsonObject page(ParkingLot lot,JsonObject data) {
        String kind=data.get("table").getAsString();int page=data.get("page").getAsBigDecimal().intValueExact();
        int size=data.has("size")?data.get("size").getAsBigDecimal().intValueExact():8;
        if(page<0 || page>1000000 || size<1 || size>8)throw invalid();List<JsonObject> rows=new ArrayList<>();
        switch(kind) {
            case "cards" -> lot.cards.entries.forEach((id,time)->{var row=new JsonObject();row.addProperty("card",id);row.addProperty("time",time);rows.add(row);});
            case "logs" -> {var iterator=lot.logs.descendingIterator();while(iterator.hasNext())rows.add(iterator.next());}
            case "residents" -> lot.residents.forEach(plate->{var row=new JsonObject();row.addProperty("plate",plate);rows.add(row);});
            case "present" -> {
                lot.present.forEach((plate,time)->{var row=new JsonObject();row.addProperty("plate",plate);row.addProperty("time",time);rows.add(row);});
                lot.bills.keySet().stream().filter(plate->!lot.present.containsKey(plate)).forEach(plate->{var row=new JsonObject();row.addProperty("plate",plate);row.addProperty("time",0L);rows.add(row);});
            }
            default -> throw invalid();
        }
        JsonObject result=new JsonObject();JsonArray slice=new JsonArray();rows.stream().skip(page*(long)size).limit(size).forEach(slice::add);
        result.add("rows",slice);result.addProperty("total",rows.size());result.addProperty("revision",lot.revision);return result;
    }
    /** 统一无效动作错误，不回传解析异常。 */
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("error.slcatcityfacilities.invalid_config");}
    /** 并发修改要求刷新确认，不覆盖其他玩家的新设置。 */
    private static IllegalArgumentException changed(){return new IllegalArgumentException("error.slcatcityfacilities.config_changed");}
}
