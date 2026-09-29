package top.nanhaiblog.slcatcityfacilities.client;

import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.GuiGraphics;

/** 车牌配置器编辑及绑定确认页，载具旧牌由服务端复核避免覆盖并发变化。 */
public final class PlateScreen extends ModernScreen {
    private String plate;
    /** 工具草稿由物品快照初始化，绑定目标在本次会话固定。 */
    public PlateScreen(EditorSession session){super(Component.translatable("item.slcatcityfacilities.plate_configurator"),session);plate=session.device.get("plate").getAsString();}
    /** 空气交互编辑待绑定车牌，目标交互明确展示替换与清除按钮。 */
    @Override protected void init(){
        super.init();boolean target=session.device.get("target").getAsBoolean();
        if(!target)field(plate,left+10,top+66,panelWidth-20,32,v->plate=v);
        button(label(target?"bind":"save"),left+10,footer,78,true,()->send(target?"bind":"plate_save"));
        if(target)button(label("clear"),left+96,footer,62,false,()->send("clear"));
        button(Component.translatable("gui.cancel"),left+panelWidth-70,footer,62,false,this::onClose);
    }
    /** 服务端确认成功后关闭，不提前显示成功或修改客户端实体标签。 */
    private void send(String op){
        if(session.busy)return;session.busy=true;
        session.request("parking",EditorSession.object("op",op,"plate",plate,"current",session.device.get("current").getAsString()),ignored->minecraft.setScreen(null));
    }
    /** 显示旧牌和将要绑定的新牌，按钮点击即作为覆盖或清除的明确确认。 */
    @Override public void render(GuiGraphics g,int x,int y,float delta){
        super.render(g,x,y,delta);
        if(session.device.get("target").getAsBoolean()){
            g.drawString(font,Component.translatable("parking.slcatcityfacilities.current_plate",session.device.get("current").getAsString()),left+10,top+60,0xFFCCDDE0,false);
            g.drawString(font,Component.translatable("parking.slcatcityfacilities.new_plate",plate),left+10,top+96,0xFFCCDDE0,false);
        }
    }
    /** 工具页自动续期且允许移动；实体范围由服务端请求验证，离开世界时关闭。 */
    @Override public void tick(){if(minecraft.player==null||minecraft.level==null)onClose();else session.keepAlive();}
    /** 翻译操作标签。 */
    private static Component label(String key){return Component.translatable("parking.slcatcityfacilities."+key);}
}
