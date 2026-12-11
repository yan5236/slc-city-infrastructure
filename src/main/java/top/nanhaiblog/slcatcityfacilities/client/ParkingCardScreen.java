package top.nanhaiblog.slcatcityfacilities.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import top.nanhaiblog.slcatcityfacilities.client.ui.*;

/** 停车场卡片分页管理；发卡只改背包空白卡，注销前明确提示在场占位会被释放。 */
public final class ParkingCardScreen extends ModernScreen {
    private static final int ROW = 22;
    private final Screen parent;
    private JsonArray rows=new JsonArray();
    private int page,total,listTop,pageX;
    private boolean requested;

    /** 复用当前管理会话与服务器修订，返回时保留原页面。 */
    public ParkingCardScreen(Screen parent,EditorSession session){super(label("cards"),session);this.parent=parent;}
    /** 页眉卡片图标。 */
    @Override protected Icon icon(){return Icons.CARD;}

    /** 顶部发卡按钮与说明，中间卡片行带状态徽标和注销按钮，底栏翻页；初次打开只请求当前页。 */
    @Override protected void init(){
        super.init();
        button(label("card_issue"),Icons.PLUS,FlatButton.Style.PRIMARY,bodyLeft,bodyTop,Math.min(130,bodyWidth/2),()->mutate(EditorSession.object("op","card_issue")));
        listTop=bodyTop+Theme.CONTROL_HEIGHT+18;
        for(int i=0;i<Math.min(rows.size(),pageSize());i++){
            var row=rows.get(i).getAsJsonObject();String id=row.get("card").getAsString();
            int w=Math.max(48,font.width(label("card_revoke"))+Icon.SIZE+18);
            button(label("card_revoke"),Icons.TRASH,FlatButton.Style.DANGER,bodyLeft+bodyWidth-w-2,listTop+i*ROW+2,w,()->minecraft.setScreen(new ConfirmationScreen(this,
                    Component.translatable("parking.slcatcityfacilities.card_confirm",id),()->{
                        minecraft.setScreen(this);mutate(EditorSession.object("op","card_revoke","card",id,"confirmed",true));
                    })));
        }
        enabledWhen(footerIcon(Component.literal("<"),Icons.CHEVRON_LEFT,()->{if(!session.busy && page>0){page--;fetch();}}),()->page>0);
        pageX=footerReserve(40);
        enabledWhen(footerIcon(Component.literal(">"),Icons.CHEVRON_RIGHT,()->{if(!session.busy && (page+1)*pageSize()<total){page++;fetch();}}),()->(page+1)*pageSize()<total);
        footerIcon(label("refresh"),Icons.REFRESH,this::fetch);
        footerRight(Component.translatable("gui.back"),Icons.CHEVRON_LEFT,FlatButton.Style.SECONDARY,this::onClose);
        if(!requested){requested=true;fetch();}
    }

    /** 按窗口计算页长，所有返回记录都有可见的注销按钮。 */
    private int pageSize(){return Math.min(8,Math.max(1,(bodyTop+bodyHeight-(bodyTop+Theme.CONTROL_HEIGHT+18))/ROW));}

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

    /** 在注销按钮下层绘制绑卡说明、状态徽标与卡号；长卡号省略但确认页展示完整值。 */
    @Override protected void drawFrame(GuiGraphics g){
        super.drawFrame(g);
        Theme.icon(g,Icons.INFO,bodyLeft,bodyTop+Theme.CONTROL_HEIGHT+4,Theme.FAINT);
        g.drawString(font,Theme.elide(font,label("card_hint").getString(),bodyWidth-16),bodyLeft+15,bodyTop+Theme.CONTROL_HEIGHT+5,Theme.MUTED,false);
        int count=Math.min(rows.size(),pageSize());
        if(count==0)g.drawCenteredString(font,Component.translatable("parking.slcatcityfacilities.empty"),bodyLeft+bodyWidth/2,listTop+16,Theme.FAINT);
        for(int i=0;i<count;i++){
            var row=rows.get(i).getAsJsonObject();String id=row.get("card").getAsString();int rowY=listTop+i*ROW;
            boolean inside=row.get("time").getAsLong()>=0;
            Theme.soft(g,bodyLeft,rowY,bodyWidth,ROW-1,i%2==0?Theme.PANEL:0xFF1B2129);
            String badge=label(inside?"card_inside":"card_outside").getString();int bw=font.width(badge)+10;
            Theme.soft(g,bodyLeft+5,rowY+5,bw,ROW-11,inside?0xFF1F4D33:Theme.CONTROL);
            g.drawString(font,badge,bodyLeft+10,rowY+(ROW-8)/2,inside?Theme.SUCCESS:Theme.MUTED,false);
            g.drawString(font,Theme.elide(font,id,bodyWidth-bw-90),bodyLeft+bw+12,rowY+(ROW-8)/2,Theme.TEXT,false);
        }
        g.drawCenteredString(font,Component.literal((page+1)+" / "+Math.max(1,(total+pageSize()-1)/pageSize())),pageX+20,footer+5,Theme.MUTED);
    }

    /** 关闭子页回到原管理界面，继续使用同一个有效会话。 */
    @Override public void onClose(){minecraft.setScreen(parent);}

    /** 系统文字统一使用模组语言资源，卡号始终按字面显示。 */
    private static Component label(String key){return Component.translatable("parking.slcatcityfacilities."+key);}
}
