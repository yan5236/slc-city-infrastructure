package top.nanhaiblog.slcatcityfacilities.client;

import com.google.gson.*;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import top.nanhaiblog.slcatcityfacilities.parking.ParkingText;
import top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerParking;

/** 识别器配置分为区域、四态模板和预览，使用既有原生输入控件与配置会话。 */
public final class RecognizerScreen extends ModernScreen {
    private final JsonObject draft;
    private int tab,state,parameter,row;
    private EditBox activeText;
    private final Map<String,String> numbers=new HashMap<>();
    private final Map<Integer,String> colors=new HashMap<>();
    private final List<Runnable> paints=new ArrayList<>();
    private GuiGraphics graphics;
    /** 保留独立草稿，切换状态或调整窗口不会丢失已输入文字。 */
    public RecognizerScreen(EditorSession session) {
        super(label(session.device.has("cardReader") && session.device.get("cardReader").getAsBoolean()?"card_config":"recognizer_config"),session);draft=session.device.deepCopy();
        for(int s=0;s<4;s++)for(int i=0;i<4;i++)colors.put(s*4+i,String.format("%06X",draft.getAsJsonArray("templates").get(s).getAsJsonArray().get(i).getAsJsonObject().get("color").getAsInt()));
        for(String key:List.of("recognition","safety")) {
            var region=draft.has(key)?draft.getAsJsonObject(key):null;
            numbers.put(key+"Offset",region==null?"0":region.get("offset").getAsString());numbers.put(key+"Height",region==null?"4":region.get("height").getAsString());
        }
    }
    /** 按窗口分配固定底栏，四行文字编辑在最小窗口也可完整访问。 */
    @Override protected void init() {
        super.init();paints.clear();activeText=null;
        int w=(panelWidth-28)/3;
        for(int i=0;i<(cardReader()?1:3);i++){int index=i;button(label(List.of("regions","templates","preview").get(i)),left+8+i*(w+6),top+31,w,tab==i,()->{tab=index;rebuildWidgets();});}
        if(tab==0)regions();else if(tab==1)templates();else preview();
        button(label("save"),left+8,footer,62,true,this::save);
        button(label("refresh"),left+76,footer,62,false,this::refreshPrompt);
        button(Component.translatable("gui.cancel"),left+panelWidth-70,footer,62,false,this::onClose);
    }
    /** 展示方向、两类选区及高度，选点开始后由服务器关闭配置流程。 */
    private void regions() {
        boolean exit=draft.get("exit").getAsBoolean();
        button(label(exit?"exit":"entry"),left+10,top+57,88,false,()->{draft.addProperty("exit",!exit);rebuildWidgets();});
        for(int i=0;i<2;i++) {
            String key=i==0?"recognition":"safety";int y=top+87+i*44;
            button(label(cardReader() && i==0?"passage":key),left+10,y,88,false,()->select(key.equals("safety")));
            paint(label("offset"),left+108,y-10);field(numbers.get(key+"Offset"),left+108,y,55,4,v->numbers.put(key+"Offset",v));
            paint(label("height"),left+172,y-10);field(numbers.get(key+"Height"),left+172,y,55,3,v->numbers.put(key+"Height",v));
            paint(label(draft.has(key)?"configured":"not_configured"),left+10,y+23);
        }
    }
    /** 每个状态固定四行，颜色输入接受六位 RGB，参数按钮插入当前选中行。 */
    private void templates() {
        stateButtons();var rows=draft.getAsJsonArray("templates").get(state).getAsJsonArray();
        for(int i=0;i<4;i++) {
            int index=i,y=top+80+i*22;var line=rows.get(i).getAsJsonObject();
            EditBox input=field(line.get("text").getAsString(),left+10,y,panelWidth-92,128,v->line.addProperty("text",v));
            if(i==row)activeText=input;
            button(Component.literal(Integer.toString(i+1)),left+panelWidth-77,y,18,false,()->{row=index;activeText=input;setFocused(input);});
            int colorKey=state*4+i;
            field(colors.get(colorKey),left+panelWidth-55,y,45,6,v->colors.put(colorKey,v));
        }
        button(Component.literal("{"+ParkingText.PARAMETERS.get(parameter)+"}"),left+10,top+169,88,false,()->{parameter=(parameter+1)%ParkingText.PARAMETERS.size();rebuildWidgets();});
        button(label("insert"),left+104,top+169,60,false,()->{if(activeText!=null)activeText.insertText("{"+ParkingText.PARAMETERS.get(parameter)+"}");});
    }
    /** 四状态选择只切换编辑视图，不向服务器修改运行状态。 */
    private void stateButtons() {
        int w=(panelWidth-26)/4;
        for(int i=0;i<4;i++){int index=i;button(label(List.of("idle","allowed","denied","waiting").get(i)),left+8+i*(w+3),top+57,w,state==i,()->{state=index;rebuildWidgets();});}
    }
    /** 用同一参数展开器预览当前草稿，屏幕业务状态保持服务端控制。 */
    private void preview() {
        stateButtons();paints.add(()->{
            try {
                var model=new RecognizerParking();model.load(session.device.toString());model.plate=state==0?"":"粤B16888";
                for(var entry:colors.entrySet())if(entry.getValue().matches("[0-9a-fA-F]{6}"))draft.getAsJsonArray("templates").get(entry.getKey()/4).getAsJsonArray().get(entry.getKey()%4).getAsJsonObject().addProperty("color",Integer.parseInt(entry.getValue(),16));
                model.text=ParkingText.decode(draft.getAsJsonArray("templates"));
                graphics.fill(left+10,top+86,left+panelWidth-10,footer-18,0xFF080B0A);
                for(int i=0;i<4;i++)graphics.drawCenteredString(font,model.text.line(state,i,model.values()),left+panelWidth/2,top+94+i*20,model.text.color(state,i));
            }catch(RuntimeException invalid){session.error="error.slcatcityfacilities.invalid_template";}
        });
    }
    /** 在切换到地面选区前先保存当前草稿，防止方向和模板编辑丢失。 */
    private void select(boolean safety) {submit(()->session.request("parking",EditorSession.object("op","select","revision",session.device.get("revision").getAsLong(),"safety",safety),ignored->minecraft.setScreen(null)));}
    /** 提交全部已验证草稿，服务器确认后退出编辑器。 */
    private void save(){submit(()->minecraft.setScreen(null));}
    /** 数字解析失败保留输入；成功响应更新修订后再执行后续动作。 */
    private void submit(Runnable success) {
        if(session.busy)return;
        try {
            for(var entry:colors.entrySet()) {
                if(!entry.getValue().matches("[0-9a-fA-F]{6}"))throw new IllegalArgumentException();
                draft.getAsJsonArray("templates").get(entry.getKey()/4).getAsJsonArray().get(entry.getKey()%4).getAsJsonObject().addProperty("color",Integer.parseInt(entry.getValue(),16));
            }
            JsonObject request=draft.deepCopy();request.addProperty("op","recognizer_save");request.addProperty("revision",session.device.get("revision").getAsLong());
            for(var entry:numbers.entrySet())request.addProperty(entry.getKey(),Integer.parseInt(entry.getValue()));
            ParkingText.decode(request.getAsJsonArray("templates"));session.busy=true;
            session.request("parking",request,result->{session.device=result;session.busy=false;success.run();});
        }catch(RuntimeException invalid){session.error="error.slcatcityfacilities.invalid_config";}
    }
    /** 添加不参与输入的标签，避免文字压在编辑框内。 */
    private void paint(Component text,int x,int y){paints.add(()->graphics.drawString(font,text,x,y,0xFFCCDDE0,false));}
    /** 表单与预览使用同一背景和底栏错误样式。 */
    @Override public void render(GuiGraphics g,int x,int y,float delta){super.render(g,x,y,delta);graphics=g;paints.forEach(Runnable::run);}
    /** 页面业务词统一交给语言资源。 */
    private static Component label(String key){return Component.translatable("parking.slcatcityfacilities."+key);}
    /** 读卡器仅显示有业务效果的区域设置，保留共用协议中的原模板数据。 */
    private boolean cardReader(){return draft.has("cardReader") && draft.get("cardReader").getAsBoolean();}
}
