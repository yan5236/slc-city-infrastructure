package top.nanhaiblog.slcatcityfacilities.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import top.nanhaiblog.slcatcityfacilities.client.ui.Theme;

/** 停车场卡片分页管理；发卡只改背包空白卡，注销前明确提示在场占位会被释放。 */
public final class ParkingCardScreen extends ModernScreen {
    private final Screen parent;
    private JsonArray rows=new JsonArray();
    private int page,total;
    private boolean requested;

    /** 复用当前管理会话与服务器修订，返回时保留原页面。 */
    public ParkingCardScreen(Screen parent,EditorSession session){super(label("cards"),session);this.parent=parent;}

    /** 在最小窗口保留发卡、列表、分页与底栏，初次打开只请求当前页。 */
    @Override protected void init(){
        super.init();
        button(label("card_issue"),left+10,top+31,110,true,()->mutate(EditorSession.object("op","card_issue")));
        for(int i=0;i<Math.min(rows.size(),pageSize());i++){
            var row=rows.get(i).getAsJsonObject();String id=row.get("card").getAsString();
            button(label("card_revoke"),left+panelWidth-66,top+81+i*22,56,false,()->minecraft.setScreen(new ConfirmationScreen(this,
                    Component.translatable("parking.slcatcityfacilities.card_confirm",id),()->{
                        minecraft.setScreen(this);mutate(EditorSession.object("op","card_revoke","card",id,"confirmed",true));
                    })));
        }
        button(Component.literal("<"),left+10,footer,24,false,()->{if(!session.busy && page>0){page--;fetch();}});
        button(Component.literal(">"),left+40,footer,24,false,()->{if(!session.busy && (page+1)*pageSize()<total){page++;fetch();}});
        button(label("refresh"),left+72,footer,62,false,this::fetch);
        button(Component.translatable("gui.back"),left+panelWidth-66,footer,56,false,this::onClose);
        if(!requested){requested=true;fetch();}
    }

    /** 按窗口计算页长，所有返回记录都有可见的注销按钮。 */
    private int pageSize(){return Math.min(8,Math.max(1,(footer-top-88)/22));}

    /** 分页响应只更新本页与修订；异步返回后重新布局，不拉取完整登记册。 */
    private void fetch(){
        if(session.busy)return;session.busy=true;
        session.request("parking",EditorSession.object("op","page","table","cards","page",page,"size",pageSize()),result->{
            rows=result.getAsJsonArray("rows");total=result.get("total").getAsInt();
            session.device.addProperty("revision",result.get("revision").getAsLong());session.busy=false;rebuildWidgets();
        });
    }

    /** 发卡和注销都带当前修订，服务端拒绝越权、重复请求及旧页面覆盖。 */
    private void mutate(JsonObject request){
        if(session.busy)return;request.addProperty("revision",session.device.get("revision").getAsLong());session.busy=true;
        session.request("parking",request,result->{session.device=result;session.busy=false;fetch();});
    }

    /** 显示卡号、在场状态与背包绑卡说明，长卡号省略但确认页展示完整值。 */
    @Override public void render(GuiGraphics g,int x,int y,float delta){
        super.render(g,x,y,delta);
        g.drawString(font,Theme.elide(font,label("card_hint").getString(),panelWidth-20),left+10,top+62,0xFFCCDDE0,false);
        for(int i=0;i<Math.min(rows.size(),pageSize());i++){
            var row=rows.get(i).getAsJsonObject();String id=row.get("card").getAsString();
            String text=label(row.get("time").getAsLong()>=0?"card_inside":"card_outside").getString()+" "+id;
            g.drawString(font,Theme.elide(font,text,panelWidth-88),left+10,top+86+i*22,0xFFCCDDE0,false);
        }
        g.drawString(font,Component.literal((page+1)+" / "+Math.max(1,(total+pageSize()-1)/pageSize())),left+142,footer+5,0xFFCCDDE0,false);
    }

    /** 关闭子页回到原管理界面，继续使用同一个有效会话。 */
    @Override public void onClose(){minecraft.setScreen(parent);}

    /** 系统文字统一使用模组语言资源，卡号始终按字面显示。 */
    private static Component label(String key){return Component.translatable("parking.slcatcityfacilities."+key);}
}
