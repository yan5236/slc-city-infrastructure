package top.nanhaiblog.slcatcityfacilities.client;

import java.util.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.AbstractWidget;
import top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerParking;

/** 真实客户端创建停车页面，检查小窗口布局并提供实际帧缓冲截图夹具。 */
public final class ParkingClientChecks {
    /** 测试工厂不实例化。 */
    private ParkingClientChecks() {}
    /** 构建区域、模板、预览、服务器四页和工具确认页，不伪造联机证据。 */
    public static List<Screen> screens() {
        try {
            List<Screen> result=new ArrayList<>();var data=new RecognizerParking().encode();data.addProperty("pos",0L);data.addProperty("identity","fixture");data.addProperty("kind","recognizer");
            for(int tab=0;tab<3;tab++){var page=new RecognizerScreen(new EditorSession(UUID.randomUUID(),data));set(page,"tab",tab);result.add(page);}
            var server=EditorSession.object("kind","parking","pos",0L,"identity","fixture","revision",0,"capacity",100,"remaining",87,"present",13,"residents",5,"zone","Asia/Shanghai");
            server.add("rate",top.nanhaiblog.slcatcityfacilities.parking.ParkingRate.defaults().encode());
            server.addProperty("currency","slcatcityfacilities:emerald");server.addProperty("missing","free");server.addProperty("missingPrice",0);
            server.addProperty("balance",100);server.addProperty("proprietor",UUID.randomUUID().toString());server.addProperty("gameDisplay",false);server.addProperty("admin",true);
            var money=new com.google.gson.JsonArray();money.add(EditorSession.object("id","slcatcityfacilities:emerald","name","Emerald","decimals",0));server.add("currencies",money);
            for(int tab=0;tab<5;tab++) {
                var session=new EditorSession(UUID.randomUUID(),server);var page=new ParkingBillingScreen(new ParkingServerScreen(session),session);set(page,"page",tab);result.add(page);
            }
            for(int tab=0;tab<4;tab++) {
                var page=new ParkingServerScreen(new EditorSession(UUID.randomUUID(),server));set(page,"tab",tab);
                var rows=new com.google.gson.JsonArray();for(int i=0;i<3;i++)rows.add(EditorSession.object("plate","粤B1688"+i,"time",System.currentTimeMillis(),"resident",true,"result","entry","source","entry minecraft:overworld 12, 64, 28"));
                set(page,"rows",rows);set(page,"total",3);result.add(page);
            }
            result.add(new PlateScreen(new EditorSession(UUID.randomUUID(),EditorSession.object("kind","plate","pos",0L,"identity","fixture","plate","粤B16888","current","粤A12345","target",true))));
            data.addProperty("cardReader",true);result.add(new RecognizerScreen(new EditorSession(UUID.randomUUID(),data)));
            var cardsSession=new EditorSession(UUID.randomUUID(),server);
            var cards=new ParkingCardScreen(new ParkingServerScreen(cardsSession),cardsSession);set(cards,"requested",true);
            var cardRows=new com.google.gson.JsonArray();
            for(int i=0;i<4;i++)cardRows.add(EditorSession.object("card",UUID.randomUUID().toString(),"time",i%2==0?-1L:100L));
            set(cards,"rows",cardRows);set(cards,"total",4);result.add(cards);
            var modelData=EditorSession.object("pos",0L,"kind","model","identity","fixture","model",1,"revision",0);
            var modelNames=new com.google.gson.JsonArray();var previews=new com.google.gson.JsonArray();
            for(String name:List.of("classic","silver","orange"))modelNames.add("model.slcatcityfacilities.card."+name);
            for(String suffix:List.of("","_silver","_orange"))previews.add("slcatcityfacilities:textures/gui/models/parking_card_reader"+suffix+".png");
            modelData.add("models",modelNames);modelData.add("previews",previews);result.add(new ModelVariantScreen(new EditorSession(UUID.randomUUID(),modelData)));
            return result;
        }catch(ReflectiveOperationException error){throw new AssertionError(error);}
    }
    /** 核对真实客户端提示事件，再在最小窗口初始化控件并检查其完整落在可见区域内。 */
    public static void verify(){
        var card=new net.minecraft.world.item.ItemStack(top.nanhaiblog.slcatcityfacilities.registry.TrafficItems.PARKING_CARD.get());
        var bound=net.minecraft.network.chat.Component.translatable("parking.slcatcityfacilities.card_bound");
        var context=net.minecraft.world.item.Item.TooltipContext.EMPTY;
        var flag=net.minecraft.world.item.TooltipFlag.NORMAL;
        if(card.getTooltipLines(context,null,flag).contains(bound))throw new AssertionError("空白卡误显示绑定提示");
        top.nanhaiblog.slcatcityfacilities.item.PlateConfiguratorItem.value(card,"parkingCard","tooltip-test");
        if(card.getTooltipLines(context,null,flag).stream().filter(bound::equals).count()!=1)
            throw new AssertionError("客户端原生提示事件必须恰好追加一次绑定说明");
        for(var screen:screens()) {
            screen.init(320,240);
            for(var child:screen.children())if(child instanceof AbstractWidget w&&w.visible) {
                if(w.getX()<0||w.getY()<0||w.getX()+w.getWidth()>320||w.getY()+w.getHeight()>240)throw new AssertionError("Parking widget outside 320x240: "+screen.getClass()+" "+w.getMessage());
                if(w.getMessage().getString().startsWith("parking.slcat"))throw new AssertionError("Missing parking translation");
            }
        }
        System.out.println("PASS parking client: sixteen real screens at 320x240 including card reader, card management and model selection");
    }
    /** 检查实际帧缓冲中每个行内操作按钮的文字或图标像素，防止按钮存在但被后绘制的行背景覆盖。 */
    static void verifyCapture(Screen screen,java.nio.file.Path file,int scale){
        if(!(screen instanceof ParkingServerScreen)&&!(screen instanceof ParkingCardScreen))return;
        var actions=screen.children().stream().filter(net.minecraft.client.gui.components.Button.class::isInstance)
                .map(net.minecraft.client.gui.components.Button.class::cast).filter(w->w.visible&&w.active)
                .filter(w->java.util.List.of("remove","details","card_revoke").stream().anyMatch(key->w.getMessage().equals(net.minecraft.network.chat.Component.translatable("parking.slcatcityfacilities."+key)))).toList();
        if(actions.isEmpty())return;
        try {
            var image=javax.imageio.ImageIO.read(file.toFile());
            for(var action:actions){
                boolean visible=false;
                for(int y=action.getY()*scale;y<(action.getY()+action.getHeight())*scale&&!visible;y++)
                    for(int x=action.getX()*scale;x<(action.getX()+action.getWidth())*scale;x++){
                        int rgb=image.getRGB(x,y)&0xFFFFFF;
                        if(rgb==(top.nanhaiblog.slcatcityfacilities.client.ui.Theme.TEXT&0xFFFFFF)||rgb==(top.nanhaiblog.slcatcityfacilities.client.ui.Theme.DANGER&0xFFFFFF)){visible=true;break;}
                    }
                if(!visible)throw new AssertionError("Parking row action was covered in the actual screenshot: "+action.getMessage()+" "+file);
            }
            System.out.println("PASS parking capture: "+actions.size()+" visible row actions in "+file);
        }catch(java.io.IOException error){throw new AssertionError("Cannot inspect parking screenshot "+file,error);}
    }
    /** 仅测试夹具通过反射选择分页，不为截图增加生产 API。 */
    private static void set(Object target,String name,Object value)throws ReflectiveOperationException{
        var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);
    }
}
