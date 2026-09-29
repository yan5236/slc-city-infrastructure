package top.nanhaiblog.slcatcityfacilities.client;

import com.google.gson.*;
import top.nanhaiblog.slcatcityfacilities.client.ui.Theme;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.GuiGraphics;
import java.util.*;
import java.time.*;
import java.time.format.DateTimeFormatter;

/** 停车服务器设置与分页列表，不在客户端下载完整在场名单或日志。 */
public final class ParkingServerScreen extends ModernScreen {
    private int tab,page;
    private String capacity,zone,plate="";
    private JsonArray rows=new JsonArray();private int total;
    /** 初始化设置草稿，列表按当前页单独读取。 */
    public ParkingServerScreen(EditorSession session){super(label("server_config"),session);capacity=session.device.get("capacity").getAsString();zone=session.device.get("zone").getAsString();}
    /** 设置、常驻名单、在场车辆和日志共用小窗口可访问布局。 */
    @Override protected void init(){
        super.init();int w=(panelWidth-26)/4;
        for(int i=0;i<4;i++){int index=i;button(label(List.of("settings","residents","present","logs").get(i)),left+8+i*(w+3),top+31,w,tab==i,()->{tab=index;page=0;rows=new JsonArray();rebuildWidgets();if(tab>0)fetch();});}
        if(tab==0){
            field(capacity,left+112,top+70,panelWidth-124,7,v->capacity=v);
            field(zone,left+112,top+106,panelWidth-124,80,v->zone=v);
            button(label("save"),left+10,footer,62,true,()->{
                try{mutate(EditorSession.object("op","settings","capacity",Integer.parseInt(capacity),"zone",zone));}
                catch(NumberFormatException invalid){session.error="error.slcatcityfacilities.invalid_config";}
            });
            button(label("refresh"),left+80,footer,62,false,this::refreshPrompt);
            button(label("billing"),left+10,top+169,(panelWidth-26)/2,true,()->minecraft.setScreen(new ParkingBillingScreen(this,session)));
            button(label("cards"),left+16+(panelWidth-26)/2,top+169,(panelWidth-26)/2,true,()->minecraft.setScreen(new ParkingCardScreen(this,session)));
        }else{
            if(tab==1){field(plate,left+10,top+58,panelWidth-92,32,v->plate=v);button(label("add"),left+panelWidth-74,top+58,64,true,()->mutate(EditorSession.object("op","resident_add","plate",plate)));}
            int visible=Math.min(rows.size(),Math.max(1,(footer-top-(tab==1?104:78))/20));
            for(int i=0;i<visible;i++){
                var row=rows.get(i).getAsJsonObject();int y=top+(tab==1?86:59)+i*20;
                if(tab==3)button(Component.literal("…"),left+panelWidth-34,y,24,false,()->minecraft.setScreen(new ParkingLogScreen(this,row,zone)));
                if(tab<3){String value=row.get("plate").getAsString();button(label("remove"),left+panelWidth-64,y,54,false,()->minecraft.setScreen(new ConfirmationScreen(this,
                        Component.translatable("parking.slcatcityfacilities.confirm_remove",value),()->{minecraft.setScreen(this);mutate(EditorSession.object("op",tab==1?"resident_remove":"remove","plate",value));})));}
            }
            button(Component.literal("<"),left+10,footer,24,false,()->{if(page>0){page--;fetch();}});
            button(Component.literal(">"),left+40,footer,24,false,()->{if((page+1)*pageSize()<total){page++;fetch();}});
            button(label("refresh"),left+74,footer,62,false,this::fetch);
        }
        button(Component.translatable("gui.cancel"),left+panelWidth-70,footer,62,false,this::onClose);
    }
    /** 页大小按可见空间发送给服务器，避免小窗口隐藏已返回记录。 */
    private int pageSize(){return Math.min(8,Math.max(1,(footer-top-(tab==1?104:78))/20));}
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
    /** 绘制设置标签与紧凑列表；日志显示统一时区时间、车牌、分类、结果和来源。 */
    @Override public void render(GuiGraphics g,int x,int y,float delta){
        super.render(g,x,y,delta);
        if(tab==0){g.drawString(font,label("capacity"),left+10,top+76,0xFFCCDDE0,false);g.drawString(font,label("timezone"),left+10,top+112,0xFFCCDDE0,false);
            g.drawString(font,Component.translatable("parking.slcatcityfacilities.counts",session.device.get("present").getAsInt(),session.device.get("remaining").getAsInt()),left+10,top+148,0xFFCCDDE0,false);
        }else{
            for(int i=0;i<Math.min(rows.size(),pageSize());i++){
                var row=rows.get(i).getAsJsonObject();String text=row.get("plate").getAsString();
                if(tab==3){String time=Instant.ofEpochMilli(row.get("time").getAsLong()).atZone(ZoneId.of(zone)).format(DateTimeFormatter.ofPattern("MM-dd HH:mm:ss"));
                    text=time+" "+text+" "+label(row.get("resident").getAsBoolean()?"resident":"temporary").getString()+" "+label(row.get("result").getAsString()).getString()+" "+row.get("source").getAsString();}
                int rowY=top+(tab==1?90:63)+i*20;
                g.drawString(font,Theme.elide(font,text,panelWidth-(tab==3?48:84)),left+10,rowY,0xFFCCDDE0,false);
            }
            g.drawString(font,Component.literal((page+1)+" / "+Math.max(1,(total+pageSize()-1)/pageSize())),left+145,footer+5,0xFFCCDDE0,false);
        }
    }
    /** 语言资源只用于系统标签，用户车牌始终按字面显示。 */
    private static Component label(String key){return Component.translatable("parking.slcatcityfacilities."+key);}
}
