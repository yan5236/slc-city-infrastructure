package top.nanhaiblog.slcatcityfacilities.client;

import com.google.gson.*;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import top.nanhaiblog.slcatcityfacilities.client.ui.*;
import top.nanhaiblog.slcatcityfacilities.parking.ParkingText;
import top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerParking;

/** 识别器配置分为区域、四态模板和预览，使用既有原生输入控件与配置会话。 */
public final class RecognizerScreen extends ModernScreen {
    private final JsonObject draft;
    private int tab,state,parameter,row,formScroll;
    private EditBox activeText;
    private final Map<String,String> numbers=new HashMap<>();
    private final Map<Integer,String> colors=new HashMap<>();
    private int contentTop;
    /** 保留独立草稿，切换状态或调整窗口不会丢失已输入文字。 */
    public RecognizerScreen(EditorSession session) {
        super(label(session.device.has("cardReader") && session.device.get("cardReader").getAsBoolean()?"card_config":"recognizer_config"),session);draft=session.device.deepCopy();
        for(int s=0;s<4;s++)for(int i=0;i<4;i++)colors.put(s*4+i,String.format("%06X",draft.getAsJsonArray("templates").get(s).getAsJsonArray().get(i).getAsJsonObject().get("color").getAsInt()));
        for(String key:List.of("recognition","safety")) {
            var region=draft.has(key)?draft.getAsJsonObject(key):null;
            numbers.put(key+"Offset",region==null?"0":region.get("offset").getAsString());numbers.put(key+"Height",region==null?"4":region.get("height").getAsString());
        }
    }
    /** 读卡器与识别器使用不同页眉图标。 */
    @Override protected Icon icon(){return cardReader()?Icons.CARD:Icons.TARGET;}
    /** 顶部页签（读卡器只有区域页）；各页内容区可滚动，底栏固定刷新、保存与取消。 */
    @Override protected void init() {
        super.init();
        contentTop=bodyTop;
        if(!cardReader()){
            addRenderableWidget(new TabBar(bodyLeft,bodyTop,bodyWidth,Theme.CONTROL_HEIGHT,List.of(label("regions"),label("templates"),label("preview")),
                    List.of(Icons.TARGET,Icons.TEXT,Icons.EYE),tab,index->{tab=index;formScroll=0;rebuildWidgets();}));
            contentTop+=Theme.CONTROL_HEIGHT+6;
        }
        if(tab==0)regions();else if(tab==1)templates();else preview();
        footerIcon(label("refresh"),Icons.REFRESH,this::refreshPrompt);
        footerRight(Component.translatable("gui.cancel"),Icons.CLOSE,FlatButton.Style.SECONDARY,this::onClose);
        footerRight(label("save"),Icons.CHECK,FlatButton.Style.PRIMARY,this::save);
    }
    /** 方向切换与两类区域卡片：每张卡片显示状态、底部偏移与高度，以及进入地面选区的按钮。 */
    private void regions() {
        var form=form(bodyLeft,contentTop,bodyWidth,bodyTop+bodyHeight-contentTop,formScroll,v->formScroll=v);
        boolean exit=draft.get("exit").getAsBoolean();int w=form.inner(),half=(w-6)/2;
        int y=form.row(Theme.CONTROL_HEIGHT);
        form.add(choice(label("entry"),Icons.CHEVRON_RIGHT,!exit,bodyLeft,y,half,()->{draft.addProperty("exit",false);rebuildWidgets();}));
        form.add(choice(label("exit"),Icons.CHEVRON_LEFT,exit,bodyLeft+half+6,y,half,()->{draft.addProperty("exit",true);rebuildWidgets();}));
        for(int i=0;i<2;i++) {
            String key=i==0?"recognition":"safety";
            form.space(4);form.section(label(cardReader() && i==0?"passage":key));
            y=form.row(Theme.CONTROL_HEIGHT);
            boolean configured=draft.has(key);
            form.label(label(configured?"configured":"not_configured"),bodyLeft+12,y+5,half-12,configured?Theme.SUCCESS:Theme.FAINT);
            form.swatch(bodyLeft,y+5,8,()->configured?Theme.SUCCESS:Theme.FAINT);
            form.add(button(label("select_region"),Icons.TARGET,FlatButton.Style.SECONDARY,bodyLeft+half+6,y,half,()->select(key.equals("safety"))));
            y=form.row(Theme.CONTROL_HEIGHT);
            int labelW=Math.min(70,half/2);
            form.label(label("offset"),bodyLeft,y+5,labelW-4,Theme.MUTED);form.add(field(numbers.get(key+"Offset"),bodyLeft+labelW,y,half-labelW,4,v->numbers.put(key+"Offset",v)));
            form.label(label("height"),bodyLeft+half+6,y+5,labelW-4,Theme.MUTED);form.add(field(numbers.get(key+"Height"),bodyLeft+half+6+labelW,y,half-labelW,3,v->numbers.put(key+"Height",v)));
        }
        form.finish();
    }
    /** 四个状态分段选择；每状态四行文字，行首序号可设为参数插入目标，行尾为六位颜色与色块。 */
    private void templates() {
        stateButtons();var rows=draft.getAsJsonArray("templates").get(state).getAsJsonArray();
        var form=form(bodyLeft,contentTop+Theme.CONTROL_HEIGHT+6,bodyWidth,bodyTop+bodyHeight-contentTop-Theme.CONTROL_HEIGHT-6,formScroll,v->formScroll=v);
        int w=form.inner(),colorW=Math.min(64,w/5);
        for(int i=0;i<4;i++) {
            int index=i,y=form.row(Theme.CONTROL_HEIGHT);var line=rows.get(i).getAsJsonObject();
            form.add(choice(Component.literal(Integer.toString(i+1)),null,i==row,bodyLeft,y,18,()->{row=index;rebuildWidgets();}));
            EditBox input=form.add(field(line.get("text").getAsString(),bodyLeft+22,y,w-22-colorW-Theme.CONTROL_HEIGHT-8,128,v->line.addProperty("text",v)));
            if(i==row)activeText=input;
            int colorKey=state*4+i;
            form.add(field(colors.get(colorKey),bodyLeft+w-colorW-Theme.CONTROL_HEIGHT-4,y,colorW,6,v->colors.put(colorKey,v)));
            form.swatch(bodyLeft+w-Theme.CONTROL_HEIGHT,y,Theme.CONTROL_HEIGHT,()->color(colorKey));
        }
        form.space(4);
        int y=form.row(Theme.CONTROL_HEIGHT),half=(w-6)/2;
        form.add(cycle(Component.literal("{"+ParkingText.PARAMETERS.get(parameter)+"}"),label("parameter"),Component.literal("{"+ParkingText.PARAMETERS.get(parameter)+"}"),bodyLeft,y,half,()->{parameter=(parameter+1)%ParkingText.PARAMETERS.size();rebuildWidgets();}));
        form.add(button(label("insert"),Icons.INSERT,FlatButton.Style.SECONDARY,bodyLeft+half+6,y,half,()->{if(activeText!=null)activeText.insertText("{"+ParkingText.PARAMETERS.get(parameter)+"}");}));
        form.finish();
    }
    /** 六位颜色有效时返回不透明色值，无效时显示暗红提示色。 */
    private int color(int key){var v=colors.get(key);return v.matches("[0-9a-fA-F]{6}")?0xFF000000|Integer.parseInt(v,16):Theme.DANGER_SOFT;}
    /** 四状态选择只切换编辑视图，不向服务器修改运行状态。 */
    private void stateButtons() {
        int w=(bodyWidth-9)/4;
        for(int i=0;i<4;i++){int index=i;choice(label(List.of("idle","allowed","denied","waiting").get(i)),null,state==i,bodyLeft+i*(w+3),contentTop,w,()->{state=index;rebuildWidgets();});}
    }
    /** 预览页只有状态选择，屏幕内容在渲染时用同一参数展开器生成。 */
    private void preview() { stateButtons(); }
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
    /** 预览页绘制模拟显示屏：黑底、细边框和四行居中彩色文字。 */
    @Override public void render(GuiGraphics g,int x,int y,float delta){
        super.render(g,x,y,delta);
        if(tab!=2)return;
        try {
            var model=new RecognizerParking();model.load(session.device.toString());model.plate=state==0?"":"粤B16888";
            for(var entry:colors.entrySet())if(entry.getValue().matches("[0-9a-fA-F]{6}"))draft.getAsJsonArray("templates").get(entry.getKey()/4).getAsJsonArray().get(entry.getKey()%4).getAsJsonObject().addProperty("color",Integer.parseInt(entry.getValue(),16));
            model.text=ParkingText.decode(draft.getAsJsonArray("templates"));
            int top=contentTop+Theme.CONTROL_HEIGHT+8,bottom=bodyTop+bodyHeight,screenH=Math.min(bottom-top,96),screenW=Math.min(bodyWidth,screenH*2+40),sx=bodyLeft+(bodyWidth-screenW)/2;
            Theme.soft(g,sx-3,top-3,screenW+6,screenH+6,0xFF3A424D);Theme.soft(g,sx,top,screenW,screenH,0xFF050706);
            int lineH=Math.max(10,(screenH-8)/4);
            for(int i=0;i<4;i++)g.drawCenteredString(font,model.text.line(state,i,model.values()),sx+screenW/2,top+4+i*lineH+(lineH-8)/2,model.text.color(state,i));
        }catch(RuntimeException invalid){session.error="error.slcatcityfacilities.invalid_template";}
    }
    /** 页面业务词统一交给语言资源。 */
    private static Component label(String key){return Component.translatable("parking.slcatcityfacilities."+key);}
    /** 读卡器仅显示有业务效果的区域设置，保留共用协议中的原模板数据。 */
    private boolean cardReader(){return draft.has("cardReader") && draft.get("cardReader").getAsBoolean();}
}
