package top.nanhaiblog.slcatcityfacilities.client;

import com.google.gson.*;
import java.math.BigDecimal;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import top.nanhaiblog.slcatcityfacilities.client.ui.*;
import top.nanhaiblog.slcatcityfacilities.parking.ParkingCurrencies;

/** 收费设置使用分页草稿，金额按货币小数位精确转换；所有权与余额仍由服务端复核。 */
public final class ParkingBillingScreen extends ModernScreen {
    private final ParkingServerScreen parent;
    private final JsonObject rate;
    private final Map<String,String> fields = new HashMap<>();
    private final Map<String,JsonObject> currencies = new LinkedHashMap<>();
    private String currency, missing, proprietor;
    private boolean gameDisplay;
    private int page, formScroll;
    private Form form;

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
    /** 页眉硬币图标。 */
    @Override protected Icon icon() { return Icons.COIN; }
    /** 五个页签切换分组；每组为可滚动表单，最小窗口内保留保存、返回及全部操作。 */
    @Override protected void init() {
        super.init();
        addRenderableWidget(new TabBar(bodyLeft,bodyTop,bodyWidth,Theme.CONTROL_HEIGHT,
                List.of(label("billing"),label("first_rate"),label("renew_rate"),label("exit_policy"),label("income")),page,p->{page=p;formScroll=0;rebuildWidgets();}));
        form=form(bodyLeft,bodyTop+Theme.CONTROL_HEIGHT+6,bodyWidth,bodyHeight-Theme.CONTROL_HEIGHT-6,formScroll,v->formScroll=v);
        if(page==0) {
            choice(label(rate.get("enabled").getAsBoolean()?"enabled":"disabled"),()->rate.addProperty("enabled",!rate.get("enabled").getAsBoolean()));
            choice(label(rate.get("clock").getAsString()),()->rate.addProperty("clock",next(List.of("runtime","real","game"),rate.get("clock").getAsString())));
            choice(label(gameDisplay?"display_game":"display_real"),()->gameDisplay=!gameDisplay);
            choice(Component.literal(currencyName(currency)),()->currency=next(new ArrayList<>(currencies.keySet()),currency));
        } else if(page==1) {
            input("free");choice(label(rate.get("deductFree").getAsBoolean()?"deduct_free":"threshold_free"),()->rate.addProperty("deductFree",!rate.get("deductFree").getAsBoolean()));
            input("first");input("firstPrice");
        } else if(page==2) { input("interval");input("price");input("cap");
            form.space(2);int y=form.row(10);form.label(label(rate.get("clock").getAsString().equals("game")?"game_minutes":"real_minutes"),bodyLeft,y,form.inner(),Theme.FAINT);
        } else if(page==3) {
            choice(label("missing_"+missing),()->missing=next(List.of("free","fixed","deny"),missing));input("missingPrice");input("grace");
        } else {
            form.space(34);
            int y=form.row(Theme.CONTROL_HEIGHT);
            form.add(button(label("withdraw"),Icons.COIN,FlatButton.Style.PRIMARY,bodyLeft,y,form.inner(),()->mutate(EditorSession.object("op","withdraw"))));
            if(session.device.get("admin").getAsBoolean()) {
                form.space(4);form.section(label("owner"));
                y=form.row(Theme.CONTROL_HEIGHT);
                form.add(field(proprietor,bodyLeft,y,form.inner()-80,36,v->proprietor=v));
                form.add(button(label("owner"),Icons.USER,FlatButton.Style.SECONDARY,bodyLeft+form.inner()-76,y,76,()->mutate(EditorSession.object("op","owner","proprietor",proprietor))));
            }
        }
        form.finish();
        footerIcon(label("refresh"),Icons.REFRESH,()->{if(!session.busy){session.busy=true;session.request("refresh",new JsonObject(),d->{session.device=d;session.busy=false;minecraft.setScreen(new ParkingBillingScreen(parent,session));});}});
        footerRight(label("back"),Icons.CHEVRON_LEFT,FlatButton.Style.SECONDARY,this::onClose);
        if(page<4)footerRight(label("save"),Icons.CHECK,FlatButton.Style.PRIMARY,this::save);
    }
    /** 金额或分钟字段：左侧名称（游戏计费时标注游戏分钟），右侧输入；保存未经截断的文本，最终解析失败时保留草稿。 */
    private void input(String key) {
        int y=form.row(Theme.CONTROL_HEIGHT),labelWidth=Math.min(150,form.inner()/2);
        boolean game=rate.get("clock").getAsString().equals("game")&&List.of("free","first","interval").contains(key);
        form.label(label(key+(game?"_game":"")),bodyLeft,y+5,labelWidth-6,Theme.MUTED);
        form.add(field(fields.get(key),bodyLeft+labelWidth,y,form.inner()-labelWidth,24,v->fields.put(key,v)));
    }
    /** 枚举字段使用循环取值控件，任何变更仍需显式保存。 */
    private void choice(Component text,Runnable change) {
        int y=form.row(Theme.CONTROL_HEIGHT);
        form.add(cycle(text,null,text,bodyLeft,y,form.inner(),()->{change.run();rebuildWidgets();}));
    }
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
    /** 收入页绘制账面余额卡片；字段名称由表单绘制。 */
    @Override public void render(GuiGraphics g,int x,int y,float delta) {
        super.render(g,x,y,delta);
        if(page==4&&formScroll==0) {
            String actual=session.device.get("currency").getAsString();
            int scale=currencies.containsKey(actual)?currencies.get(actual).get("decimals").getAsInt():0,top=bodyTop+Theme.CONTROL_HEIGHT+6;
            Theme.soft(g,bodyLeft,top,form.inner(),28,Theme.PANEL);Theme.icon(g,Icons.COIN,bodyLeft+8,top+9,Theme.WARNING);
            g.drawString(font,Theme.elide(font,Component.translatable("parking.slcatcityfacilities.balance",BigDecimal.valueOf(session.device.get("balance").getAsLong(),scale).toPlainString(),currencyName(actual)).getString(),form.inner()-32),bodyLeft+24,top+10,Theme.TEXT,false);
        }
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
