package top.nanhaiblog.slcatcityfacilities.client;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import java.time.*;
import java.time.format.DateTimeFormatter;

/** 单条日志详情完整展示来源和时间，不因列表省略号丢失可查询信息。 */
public final class ParkingLogScreen extends ModernScreen {
    private final ParkingServerScreen parent;
    private final Component detail;
    /** 固定当前行副本，翻译系统枚举并保留原车牌和操作者文字。 */
    public ParkingLogScreen(ParkingServerScreen parent,JsonObject row,String zone) {
        super(Component.translatable("parking.slcatcityfacilities.logs"),parent.session);this.parent=parent;
        String time=Instant.ofEpochMilli(row.get("time").getAsLong()).atZone(ZoneId.of(zone)).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z"));
        detail=Component.literal(time+"\n"+row.get("plate").getAsString()+"\n")
                .append(Component.translatable("parking.slcatcityfacilities."+(row.get("resident").getAsBoolean()?"resident":"temporary"))).append("\n")
                .append(Component.translatable("parking.slcatcityfacilities."+row.get("result").getAsString())).append("\n"+row.get("source").getAsString());
    }
    /** 返回入口始终固定在底栏，详情没有变更动作。 */
    @Override protected void init(){super.init();button(Component.translatable("gui.back"),left+10,footer,80,false,this::onClose);}
    /** 对长维度或操作者身份自动换行，完整展示一条有界日志。 */
    @Override public void render(GuiGraphics g,int x,int y,float delta){super.render(g,x,y,delta);g.drawWordWrap(font,detail,left+10,top+42,panelWidth-20,0xFFCCDDE0);}
    /** 返回原列表保留页码，不关闭编辑会话。 */
    @Override public void onClose(){minecraft.setScreen(parent);}
}
