package top.nanhaiblog.slcatcityfacilities.client;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import top.nanhaiblog.slcatcityfacilities.client.ui.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** 单条日志详情完整展示来源和时间，不因列表省略号丢失可查询信息。 */
public final class ParkingLogScreen extends ModernScreen {
    private final ParkingServerScreen parent;
    private final List<Component[]> fields;
    /** 固定当前行副本，翻译系统枚举并保留原车牌和操作者文字。 */
    public ParkingLogScreen(ParkingServerScreen parent,JsonObject row,String zone) {
        super(Component.translatable("parking.slcatcityfacilities.logs"),parent.session);this.parent=parent;
        String time=Instant.ofEpochMilli(row.get("time").getAsLong()).atZone(ZoneId.of(zone)).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z"));
        fields=List.of(
                new Component[]{label("log_time"),Component.literal(time)},
                new Component[]{label("log_plate"),Component.literal(row.get("plate").getAsString())},
                new Component[]{label("log_kind"),label(row.get("resident").getAsBoolean()?"resident":"temporary")},
                new Component[]{label("log_result"),label(row.get("result").getAsString())},
                new Component[]{label("log_source"),Component.literal(row.get("source").getAsString())});
    }
    /** 详情窗口较窄。 */
    @Override protected int preferredWidth(){return 420;}
    /** 页眉时钟图标。 */
    @Override protected Icon icon(){return Icons.CLOCK;}
    /** 返回入口始终固定在底栏，详情没有变更动作。 */
    @Override protected void init(){super.init();footerRight(Component.translatable("gui.back"),Icons.CHEVRON_LEFT,FlatButton.Style.SECONDARY,this::onClose);}
    /** 键值表格：左列名称，右列内容自动换行，完整展示一条有界日志。 */
    @Override public void render(GuiGraphics g,int x,int y,float delta){
        super.render(g,x,y,delta);
        int keyWidth=Math.min(80,bodyWidth/3),rowY=bodyTop;
        for(var field:fields){
            var lines=font.split(field[1],bodyWidth-keyWidth-8);int h=Math.max(1,lines.size())*10+8;
            if(rowY+h>bodyTop+bodyHeight)break;
            Theme.soft(g,bodyLeft,rowY,bodyWidth,h-2,Theme.PANEL);
            g.drawString(font,Theme.elide(font,field[0].getString(),keyWidth-8),bodyLeft+6,rowY+4,Theme.MUTED,false);
            for(int i=0;i<lines.size();i++)g.drawString(font,lines.get(i),bodyLeft+keyWidth,rowY+4+i*10,Theme.TEXT,false);
            rowY+=h;
        }
    }
    /** 返回原列表保留页码，不关闭编辑会话。 */
    @Override public void onClose(){minecraft.setScreen(parent);}
    /** 日志字段名称来自语言文件。 */
    private static Component label(String key){return Component.translatable("parking.slcatcityfacilities."+key);}
}
