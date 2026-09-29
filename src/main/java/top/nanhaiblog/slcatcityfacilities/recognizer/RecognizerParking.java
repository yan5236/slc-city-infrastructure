package top.nanhaiblog.slcatcityfacilities.recognizer;

import com.google.gson.*;
import java.util.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import top.nanhaiblog.slcatcityfacilities.parking.*;

/** 识别器的停车配置与小显示快照；与模型角度和外观修订分开保存。 */
public final class RecognizerParking {
    public UUID target;
    public String amount="0", currency="slcatcityfacilities:emerald", currencyName="";
    public boolean gameDisplay;
    public long dayTime;
    public boolean exit;
    public long revision;
    public long time=System.currentTimeMillis()/1000;
    public BlockPos gate, server;
    public String gateId="", serverId="";
    public ParkingRegion recognition, safety;
    public ParkingText text=new ParkingText();
    public String plate="", reason="offline", zone="Asia/Shanghai";
    public boolean resident;
    public int remaining, capacity;
    private String denied="";

    /** 编码配置及显示字段，全部有界，不包含停车日志。 */
    public JsonObject encode() {
        JsonObject data=new JsonObject(); data.addProperty("time",time); data.addProperty("exit",exit); data.addProperty("revision",revision);
        if(gate!=null) data.addProperty("gate",gate.asLong()); data.addProperty("gateId",gateId);
        if(server!=null) data.addProperty("server",server.asLong()); data.addProperty("serverId",serverId);
        if(recognition!=null) data.add("recognition",recognition.encode()); if(safety!=null) data.add("safety",safety.encode());
        data.add("templates",text.encode()); data.addProperty("plate",plate); data.addProperty("reason",reason);
        data.addProperty("resident",resident); data.addProperty("remaining",remaining); data.addProperty("capacity",capacity); data.addProperty("zone",zone);
        data.addProperty("amount",amount); data.addProperty("currency",currency); data.addProperty("currencyName",currencyName);
        data.addProperty("gameDisplay",gameDisplay); data.addProperty("dayTime",dayTime);
        return data;
    }
    /** 恢复存档及原生同步字段；旧识别器缺字段时使用未配置状态。 */
    public void load(String value) {
        if(value.isEmpty()) return; var data=JsonParser.parseString(value).getAsJsonObject();
        time=data.has("time")?data.get("time").getAsLong():System.currentTimeMillis()/1000;
        amount=data.has("amount")?data.get("amount").getAsString():"0";
        currency=data.has("currency")?data.get("currency").getAsString():"slcatcityfacilities:emerald";
        currencyName=data.has("currencyName")?data.get("currencyName").getAsString():"";
        gameDisplay=data.has("gameDisplay") && data.get("gameDisplay").getAsBoolean();
        dayTime=data.has("dayTime")?data.get("dayTime").getAsLong():0;
        exit=data.get("exit").getAsBoolean(); revision=data.get("revision").getAsLong();
        gate=data.has("gate")?BlockPos.of(data.get("gate").getAsLong()):null; gateId=data.get("gateId").getAsString();
        server=data.has("server")?BlockPos.of(data.get("server").getAsLong()):null; serverId=data.get("serverId").getAsString();
        recognition=data.has("recognition")?ParkingRegion.decode(data.getAsJsonObject("recognition")):null;
        safety=data.has("safety")?ParkingRegion.decode(data.getAsJsonObject("safety")):null;
        text=ParkingText.decode(data.getAsJsonArray("templates")); plate=data.get("plate").getAsString(); reason=data.get("reason").getAsString();
        resident=data.get("resident").getAsBoolean(); remaining=data.get("remaining").getAsInt(); capacity=data.get("capacity").getAsInt(); zone=data.get("zone").getAsString();
    }
    /** 对相同拒绝事件去重；离开区域或成功放行后允许下一次独立事件。 */
    public void rejection(ParkingLot lot, String value, String cause, String source) {
        String key=value+"\n"+cause;
        if(!key.equals(denied) && !value.isEmpty()) { lot.log(value,"denied_"+cause,source); denied=key; }
    }
    /** 清除一次识别事件的日志去重标记。 */
    public void resetEvent() { denied=""; }
    /** 按服务端快照中的时区与游戏时间展开客户端显示字段，返回模板参数映射，不修改停车状态。 */
    public Map<String,String> values() {
        var now=Instant.ofEpochSecond(time).atZone(ZoneId.of(zone)); Map<String,String> values=new HashMap<>();
        values.put("日期",now.format(DateTimeFormatter.ISO_LOCAL_DATE)); values.put("时间",now.format(DateTimeFormatter.ofPattern("HH:mm:ss")));
        if(gameDisplay) {
            long seconds=Math.floorMod(dayTime+6000L,24000L)*3600L/1000L;
            values.put("日期",Component.translatable("parking.slcatcityfacilities.game_day",Math.floorDiv(dayTime,24000)+1).getString());
            values.put("时间",String.format(java.util.Locale.ROOT,"%02d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60));
        }
        values.put("金额",amount); values.put("货币",currency.equals(ParkingCurrencies.EMERALD)?Component.translatable("item.minecraft.emerald").getString():currencyName);
        values.put("车牌",plate); values.put("车辆类型",plate.isEmpty()?"":translated(resident?"resident":"temporary"));
        values.put("余位",Integer.toString(remaining)); values.put("总容量",Integer.toString(capacity)); values.put("方向",translated(exit?"exit":"entry"));
        values.put("原因",reason.isEmpty()?"":translated(reason)); return values;
    }
    /** 只翻译内置业务枚举，用户车牌和模板始终按字面显示。 */
    private static String translated(String key) { return Component.translatable("parking.slcatcityfacilities."+key).getString(); }
}
