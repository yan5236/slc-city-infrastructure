package top.nanhaiblog.slcatcityfacilities.client;

import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.GuiGraphics;
import top.nanhaiblog.slcatcityfacilities.client.ui.*;

/** 车牌配置器编辑及绑定确认页，载具旧牌由服务端复核避免覆盖并发变化。 */
public final class PlateScreen extends ModernScreen {
    private String plate;
    /** 工具草稿由物品快照初始化，绑定目标在本次会话固定。 */
    public PlateScreen(EditorSession session){super(Component.translatable("item.slcatcityfacilities.plate_configurator"),session);plate=session.device.get("plate").getAsString();}
    /** 小窗口即可容纳车牌。 */
    @Override protected int preferredWidth(){return 360;}
    /** 车牌页高度。 */
    @Override protected int preferredHeight(){return 170;}
    /** 页眉汽车图标。 */
    @Override protected Icon icon(){return Icons.CAR;}
    /** 空气交互编辑待绑定车牌，目标交互明确展示替换与清除按钮。 */
    @Override protected void init(){
        super.init();boolean target=session.device.get("target").getAsBoolean();
        if(!target)field(plate,bodyLeft,bodyTop+bodyHeight/2-Theme.CONTROL_HEIGHT/2+6,bodyWidth,32,v->plate=v);
        footerRight(Component.translatable("gui.cancel"),Icons.CLOSE,FlatButton.Style.SECONDARY,this::onClose);
        footerRight(label(target?"bind":"save"),Icons.CHECK,FlatButton.Style.PRIMARY,()->send(target?"bind":"plate_save"));
        if(target)footerLeft(label("clear"),Icons.TRASH,FlatButton.Style.DANGER,()->send("clear"));
    }
    /** 服务端确认成功后关闭，不提前显示成功或修改客户端实体标签。 */
    private void send(String op){
        if(session.busy)return;session.busy=true;
        session.request("parking",EditorSession.object("op",op,"plate",plate,"current",session.device.get("current").getAsString()),ignored->minecraft.setScreen(null));
    }
    /** 绑定目标时以“旧牌 → 新牌”两块车牌样式对比展示；编辑时在输入框上方显示说明。 */
    @Override public void render(GuiGraphics g,int x,int y,float delta){
        super.render(g,x,y,delta);
        if(session.device.get("target").getAsBoolean()){
            int w=(bodyWidth-30)/2,plateY=bodyTop+bodyHeight/2-14;
            plate(g,bodyLeft,plateY,w,label("current_plate_label").getString(),session.device.get("current").getAsString(),false);
            Theme.iconCentered(g,Icons.CHEVRON_RIGHT,bodyLeft+w,plateY+10,30,20,Theme.MUTED);
            plate(g,bodyLeft+w+30,plateY,w,label("new_plate_label").getString(),plate,true);
        }else g.drawString(font,label("plate_hint"),bodyLeft,bodyTop+bodyHeight/2-Theme.CONTROL_HEIGHT/2-6,Theme.MUTED,false);
    }
    /** 蓝底白字的车牌卡片，空车牌显示破折号。 */
    private void plate(GuiGraphics g,int x,int y,int w,String caption,String value,boolean accent){
        g.drawString(font,Theme.elide(font,caption,w),x,y,Theme.MUTED,false);
        Theme.soft(g,x,y+11,w,22,accent?0xFF1D4ED8:0xFF2A3A5C);Theme.outline(g,x+2,y+13,w-4,18,0xCCFFFFFF);
        String shown=value.isEmpty()?"—":value;
        g.drawCenteredString(font,Theme.elide(font,shown,w-10),x+w/2,y+18,0xFFFFFFFF);
    }
    /** 工具页自动续期且允许移动；实体范围由服务端请求验证，离开世界时关闭。 */
    @Override public void tick(){if(minecraft.player==null||minecraft.level==null)onClose();else session.keepAlive();}
    /** 翻译操作标签。 */
    private static Component label(String key){return Component.translatable("parking.slcatcityfacilities."+key);}
}
