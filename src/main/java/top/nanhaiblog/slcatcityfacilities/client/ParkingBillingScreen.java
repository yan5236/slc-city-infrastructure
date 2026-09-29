package top.nanhaiblog.slcatcityfacilities.client;

import com.google.gson.*;
import java.math.BigDecimal;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import top.nanhaiblog.slcatcityfacilities.parking.ParkingCurrencies;

/** 收费设置使用分页草稿，金额按货币小数位精确转换；所有权与余额仍由服务端复核。 */
public final class ParkingBillingScreen extends ModernScreen {
    private final ParkingServerScreen parent;
    private final JsonObject rate;
    private final Map<String,String> fields = new HashMap<>();
    private final Map<String,JsonObject> currencies = new LinkedHashMap<>();
    private String currency, missing, proprietor;
    private boolean gameDisplay;
    private int page;

    /** 从服务端小快照创建编辑草稿，保留缺失经济模组的币种标识以便管理员查看。 */
    public ParkingBillingScreen(ParkingServerScreen parent, EditorSession session) {
        super(label("billing"),session); this.parent=parent; var d=session.device;
        rate=d.getAsJsonObject("rate").deepCopy();currency=d.get("currency").getAsString();missing=d.get("missing").getAsString();
        proprietor=d.get("proprietor").getAsString();gameDisplay=d.get("gameDisplay").getAsBoolean();
        d.getAsJsonArray("currencies").forEach(v->currencies.put(v.getAsJsonObject().get("id").getAsString(),v.getAsJsonObject()));
        for(String key:List.of("free","first","interval","grace")) fields.put(key,BigDecimal.valueOf(rate.get(key).getAsLong()).divide(BigDecimal.valueOf(60000),10,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString());
        for(String key:List.of("firstPrice","price","cap")) fields.put(key,money(rate.get(key).getAsLong()));
        fields.put("missingPrice",money(d.get("missingPrice").getAsLong()));
    }
    /** 每页最多四行，最小窗口内保留保存、返回及全部操作。 */
    @Override protected void init() {
        super.init();int w=(panelWidth-28)/5;
        for(int i=0;i<5;i++) {int p=i;button(label(List.of("billing","first_rate","renew_rate","exit_policy","income").get(i)),left+8+i*(w+3),top+31,w,page==i,()->{page=p;rebuildWidgets();});}
        if(page==0) {
            choice(0,label(rate.get("enabled").getAsBoolean()?"enabled":"disabled"),()->rate.addProperty("enabled",!rate.get("enabled").getAsBoolean()));
            choice(1,label(rate.get("clock").getAsString()),()->rate.addProperty("clock",next(List.of("runtime","real","game"),rate.get("clock").getAsString())));
            choice(2,label(gameDisplay?"display_game":"display_real"),()->gameDisplay=!gameDisplay);
            choice(3,Component.literal(currencyName(currency)),()->currency=next(new ArrayList<>(currencies.keySet()),currency));
        } else if(page==1) {
            input(0,"free");choice(1,label(rate.get("deductFree").getAsBoolean()?"deduct_free":"threshold_free"),()->rate.addProperty("deductFree",!rate.get("deductFree").getAsBoolean()));
            input(2,"first");input(3,"firstPrice");
        } else if(page==2) { input(0,"interval");input(1,"price");input(2,"cap"); }
        else if(page==3) {
            choice(0,label("missing_"+missing),()->missing=next(List.of("free","fixed","deny"),missing));input(1,"missingPrice");input(2,"grace");
        } else {
            button(label("withdraw"),left+10,top+92,panelWidth-20,true,()->mutate(EditorSession.object("op","withdraw")));
            if(session.device.get("admin").getAsBoolean()) {
                field(proprietor,left+10,top+127,panelWidth-92,36,v->proprietor=v);
                button(label("owner"),left+panelWidth-76,top+127,66,false,()->mutate(EditorSession.object("op","owner","proprietor",proprietor)));
            }
        }
        if(page<4)button(label("save"),left+10,footer,62,true,this::save);
        button(label("refresh"),left+82,footer,62,false,()->{if(!session.busy){session.busy=true;session.request("refresh",new JsonObject(),d->{session.device=d;session.busy=false;minecraft.setScreen(new ParkingBillingScreen(parent,session));});}});
        button(label("back"),left+panelWidth-72,footer,62,false,this::onClose);
    }
    /** 创建金额或分钟字段并保存未经截断的文本，最终解析失败时保留草稿。 */
    private void input(int row,String key) { field(fields.get(key),left+158,top+62+row*29,panelWidth-170,24,v->fields.put(key,v)); }
    /** 枚举按钮循环选择，任何变更仍需显式保存。 */
    private void choice(int row,Component text,Runnable change) { button(text,left+10,top+62+row*29,panelWidth-20,false,()->{change.run();rebuildWidgets();}); }
    /** 循环枚举或币种列表；已卸载币种仍可显示，用户选择下一项时才切换。 */
    private static String next(List<String> values,String value) { return values.get((values.indexOf(value)+1)%values.size()); }
    /** 分钟四舍五入到毫秒，货币精确转换为最小单位；请求不提交余额或已付金额。 */
    private void save() {
        try {
            JsonObject draft=rate.deepCopy();
            for(String key:List.of("free","first","interval","grace")) draft.addProperty(key,new BigDecimal(fields.get(key)).multiply(BigDecimal.valueOf(60000)).setScale(0,java.math.RoundingMode.HALF_UP).longValueExact());
            for(String key:List.of("firstPrice","price","cap")) draft.addProperty(key,new BigDecimal(fields.get(key)).movePointRight(decimals()).longValueExact());
            var data=EditorSession.object("op","billing","currency",currency,"missing",missing,"gameDisplay",gameDisplay,
                    "missingPrice",new BigDecimal(fields.get("missingPrice")).movePointRight(decimals()).longValueExact());data.add("rate",draft);mutate(data);
        } catch(IllegalArgumentException|ArithmeticException invalid) { session.error="error.slcatcityfacilities.invalid_config"; }
    }
    /** 带修订提交操作，服务端拒绝时保留草稿，成功后刷新实际余额和规则。 */
    private void mutate(JsonObject request) {
        if(session.busy)return;session.busy=true;request.addProperty("revision",session.device.get("revision").getAsLong());
        session.request("parking",request,d->{session.device=d;session.busy=false;rebuildWidgets();});
    }
    /** 绘制字段说明及账面余额，明确游戏分钟和现实宽限的不同口径。 */
    @Override public void render(GuiGraphics g,int x,int y,float delta) {
        super.render(g,x,y,delta);
        String[] keys=page==1?new String[]{"free","","first","firstPrice"}:page==2?new String[]{"interval","price","cap"}:page==3?new String[]{"","missingPrice","grace"}:new String[0];
        for(int i=0;i<keys.length;i++)if(!keys[i].isEmpty())g.drawString(font,label(keys[i]+(rate.get("clock").getAsString().equals("game") && List.of("free","first","interval").contains(keys[i])?"_game":"")),left+10,top+68+i*29,0xFFCCDDE0,false);
        if(page==4) {
            String actual=session.device.get("currency").getAsString();
            int scale=currencies.containsKey(actual)?currencies.get(actual).get("decimals").getAsInt():0;
            g.drawString(font,Component.translatable("parking.slcatcityfacilities.balance",BigDecimal.valueOf(session.device.get("balance").getAsLong(),scale).toPlainString(),currencyName(actual)),left+10,top+68,0xFFCCDDE0,false);
        }
        if(page==2)g.drawString(font,label(rate.get("clock").getAsString().equals("game")?"game_minutes":"real_minutes"),left+10,top+155,0xFFCCDDE0,false);
    }
    /** 金额格式化使用当前选择的小数位，绝不使用浮点运算。 */
    private String money(long value) { return BigDecimal.valueOf(value,decimals()).toPlainString(); }
    /** 读取同步元数据；缺失币种只展示最小单位，不猜测转换。 */
    private int decimals() { return currencies.containsKey(currency)?currencies.get(currency).get("decimals").getAsInt():0; }
    /** 内置绿宝石随客户端语言翻译，第三方名称按注册方字面值显示。 */
    private String currencyName(String id) { return id.equals(ParkingCurrencies.EMERALD)?Component.translatable("item.minecraft.emerald").getString():currencies.containsKey(id)?currencies.get(id).get("name").getAsString():id; }
    /** 返回父页复用会话，只有最外层关闭才释放服务端会话。 */
    @Override public void onClose() { minecraft.setScreen(parent); }
    /** 系统标签统一来自语言文件。 */
    private static Component label(String key) { return Component.translatable("parking.slcatcityfacilities."+key); }
}
