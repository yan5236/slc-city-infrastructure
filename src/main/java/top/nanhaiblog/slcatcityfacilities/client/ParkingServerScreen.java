package top.nanhaiblog.slcatcityfacilities.client;

import com.google.gson.*;
import top.nanhaiblog.slcatcityfacilities.client.ui.*;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.GuiGraphics;
import java.util.*;
import java.time.*;
import java.time.format.DateTimeFormatter;

/** 停车服务器设置与分页列表，不在客户端下载完整在场名单或日志。 */
public final class ParkingServerScreen extends ModernScreen {
    private static final int ROW = 20;
    private int tab,page,formScroll;
    private String capacity,zone,plate="";
    private JsonArray rows=new JsonArray();private int total;
    private int listTop,pageX;
    /** 初始化设置草稿，列表按当前页单独读取。 */
    public ParkingServerScreen(EditorSession session){super(label("server_config"),session);capacity=session.device.get("capacity").getAsString();zone=session.device.get("zone").getAsString();}
    /** 页眉显示汽车图标。 */
    @Override protected Icon icon(){return Icons.CAR;}
    /** 设置、常驻名单、在场车辆和日志四个带图标页签；内容区按页切换，底栏固定。 */
    @Override protected void init(){
        super.init();
        addRenderableWidget(new TabBar(bodyLeft,bodyTop,bodyWidth,Theme.CONTROL_HEIGHT,List.of(label("settings"),label("residents"),label("present"),label("logs")),
                List.of(Icons.GEAR,Icons.USER,Icons.CAR,Icons.CLOCK),tab,index->{tab=index;page=0;rows=new JsonArray();rebuildWidgets();if(tab>0)fetch();}));
        int contentTop=bodyTop+Theme.CONTROL_HEIGHT+6;
        if(tab==0)settings(contentTop);else list(contentTop);
        footerRight(Component.translatable("gui.cancel"),Icons.CLOSE,FlatButton.Style.SECONDARY,this::onClose);
    }
    /** 统计卡片、容量与时区字段，以及进入收费和卡片管理的入口。 */
    private void settings(int y){
        var form=form(bodyLeft,y+34,bodyWidth,bodyTop+bodyHeight-y-34,formScroll,v->formScroll=v);
        int labelWidth=Math.min(90,form.inner()/3),x=bodyLeft;
        form.section(label("settings"));
        int row=form.row(Theme.CONTROL_HEIGHT);
        form.label(label("capacity"),x,row+5,labelWidth-4,Theme.MUTED);
        form.add(field(capacity,x+labelWidth,row,form.inner()-labelWidth,7,v->capacity=v));
        row=form.row(Theme.CONTROL_HEIGHT);
        form.label(label("timezone"),x,row+5,labelWidth-4,Theme.MUTED);
        form.add(field(zone,x+labelWidth,row,form.inner()-labelWidth,80,v->zone=v));
        form.space(4);
        int half=(form.inner()-6)/2;row=form.row(Theme.CONTROL_HEIGHT);
        form.add(button(label("billing"),Icons.COIN,FlatButton.Style.SECONDARY,x,row,half,()->minecraft.setScreen(new ParkingBillingScreen(this,session))));
        form.add(button(label("cards"),Icons.CARD,FlatButton.Style.SECONDARY,x+half+6,row,half,()->minecraft.setScreen(new ParkingCardScreen(this,session))));
        form.finish();
        footerIcon(label("refresh"),Icons.REFRESH,this::refreshPrompt);
        footerRight(label("save"),Icons.CHECK,FlatButton.Style.PRIMARY,()->{
            try{mutate(EditorSession.object("op","settings","capacity",Integer.parseInt(capacity),"zone",zone));}
            catch(NumberFormatException invalid){session.error="error.slcatcityfacilities.invalid_config";}
        });
    }
    /** 常驻名单页顶部为车牌输入与添加；各页每行右侧为图标动作，底栏翻页。 */
    private void list(int y){
        if(tab==1){
            field(plate,bodyLeft,y,bodyWidth-70,32,v->plate=v).setHint(Component.translatable("parking.slcatcityfacilities.plate_hint"));
            button(label("add"),Icons.PLUS,FlatButton.Style.PRIMARY,bodyLeft+bodyWidth-66,y,66,()->mutate(EditorSession.object("op","resident_add","plate",plate)));
            y+=Theme.CONTROL_HEIGHT+6;
        }
        listTop=y;
        int visible=Math.min(rows.size(),pageSize());
        for(int i=0;i<visible;i++){
            var row=rows.get(i).getAsJsonObject();int rowY=listTop+i*ROW+1,actionX=bodyLeft+bodyWidth-22;
            if(tab==3)addRenderableWidget(new ToolbarButton(actionX,rowY,20,ROW-2,Component.translatable("parking.slcatcityfacilities.details"),Icons.INFO,()->minecraft.setScreen(new ParkingLogScreen(this,row,zone))));
            if(tab<3){String value=row.get("plate").getAsString();addRenderableWidget(new ToolbarButton(actionX,rowY,20,ROW-2,label("remove"),Icons.TRASH,()->minecraft.setScreen(new ConfirmationScreen(this,
                    Component.translatable("parking.slcatcityfacilities.confirm_remove",value),()->{minecraft.setScreen(this);mutate(EditorSession.object("op",tab==1?"resident_remove":"remove","plate",value));}))));}
        }
        enabledWhen(footerIcon(Component.literal("<"),Icons.CHEVRON_LEFT,()->{if(page>0){page--;fetch();}}),()->page>0);
        pageX=footerReserve(40);
        enabledWhen(footerIcon(Component.literal(">"),Icons.CHEVRON_RIGHT,()->{if((page+1)*pageSize()<total){page++;fetch();}}),()->(page+1)*pageSize()<total);
        footerIcon(label("refresh"),Icons.REFRESH,this::fetch);
    }
    /** 页大小按可见空间发送给服务器，避免小窗口隐藏已返回记录。 */
    private int pageSize(){int start=bodyTop+Theme.CONTROL_HEIGHT+6+(tab==1?Theme.CONTROL_HEIGHT+6:0);return Math.min(8,Math.max(1,(bodyTop+bodyHeight-start)/ROW));}
    /** 请求当前列表，页变化后只接受对应页结果。 */
    private void fetch(){
        if(session.busy)return;session.busy=true;int current=tab,index=page;
        session.request("parking",EditorSession.object("op","page","table",List.of("settings","residents","present","logs").get(tab),"page",page,"size",pageSize()),result->{
            session.busy=false;if(current!=tab||index!=page){if(tab>0)fetch();return;}rows=result.getAsJsonArray("rows");total=result.get("total").getAsInt();session.device.addProperty("revision",result.get("revision").getAsLong());rebuildWidgets();
        });
    }
    /** 写操作使用服务端最新修订，冲突时保留页面并要求刷新。 */
    private void mutate(JsonObject request){
        if(session.busy)return;request.addProperty("revision",session.device.get("revision").getAsLong());session.busy=true;
        session.request("parking",request,result->{session.device=result;session.busy=false;if(tab>0)fetch();else rebuildWidgets();});
    }
    /** 在控件下层绘制统计卡片、列表背景与文字，保证删除和详情按钮及其提示始终位于行背景上方。 */
    @Override protected void drawFrame(GuiGraphics g){
        super.drawFrame(g);
        int contentTop=bodyTop+Theme.CONTROL_HEIGHT+6;
        if(tab==0){
            int present=session.device.get("present").getAsInt(),remaining=session.device.get("remaining").getAsInt(),w=(bodyWidth-6)/2;
            stat(g,bodyLeft,contentTop,w,Icons.CAR,label("present").getString(),Integer.toString(present),Theme.ACCENT_TEXT);
            stat(g,bodyLeft+w+6,contentTop,w,Icons.TARGET,Component.translatable("parking.slcatcityfacilities.remaining").getString(),Integer.toString(remaining),remaining>0?Theme.SUCCESS:Theme.DANGER);
            return;
        }
        int visible=Math.min(rows.size(),pageSize());
        if(visible==0){g.drawCenteredString(font,Component.translatable("parking.slcatcityfacilities.empty"),bodyLeft+bodyWidth/2,listTop+16,Theme.FAINT);}
        for(int i=0;i<visible;i++){
            var row=rows.get(i).getAsJsonObject();String text=row.get("plate").getAsString();int rowY=listTop+i*ROW;
            Theme.soft(g,bodyLeft,rowY,bodyWidth,ROW-1,i%2==0?Theme.PANEL:0xFF1B2129);
            Icon icon=tab==1?Icons.USER:tab==2?Icons.CAR:Icons.CLOCK;
            Theme.icon(g,icon,bodyLeft+5,rowY+(ROW-Icon.SIZE)/2,Theme.MUTED);
            if(tab==3){String time=Instant.ofEpochMilli(row.get("time").getAsLong()).atZone(ZoneId.of(zone)).format(DateTimeFormatter.ofPattern("MM-dd HH:mm:ss"));
                text=time+"  "+text+"  "+label(row.get("resident").getAsBoolean()?"resident":"temporary").getString()+"  "+label(row.get("result").getAsString()).getString()+"  "+row.get("source").getAsString();}
            g.drawString(font,Theme.elide(font,text,bodyWidth-48),bodyLeft+21,rowY+(ROW-8)/2,Theme.TEXT,false);
        }
        g.drawCenteredString(font,Component.literal((page+1)+" / "+Math.max(1,(total+pageSize()-1)/pageSize())),pageX+20,footer+5,Theme.MUTED);
    }
    /** 统计卡片：图标、名称与大号数值。 */
    private void stat(GuiGraphics g,int x,int y,int w,Icon icon,String name,String value,int color){
        Theme.soft(g,x,y,w,28,Theme.PANEL);
        Theme.icon(g,icon,x+8,y+9,color);
        g.drawString(font,Theme.elide(font,name,w-60),x+24,y+10,Theme.MUTED,false);
        g.drawString(font,value,x+w-8-font.width(value),y+10,color,false);
    }
    /** 语言资源只用于系统标签，用户车牌始终按字面显示。 */
    private static Component label(String key){return Component.translatable("parking.slcatcityfacilities."+key);}
}
