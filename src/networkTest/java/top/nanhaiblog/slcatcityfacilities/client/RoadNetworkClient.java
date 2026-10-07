package top.nanhaiblog.slcatcityfacilities.client;

import java.util.Map;
import net.minecraft.client.Minecraft;
import top.nanhaiblog.slcatcityfacilities.NetworkFixture;

/** 真实客户端观察生产道路缓存与实际绘制网格，不调用接收器伪造同步。 */
public final class RoadNetworkClient {
    private static boolean ready, captured, done,sized;
    private static int ticks, settled;
    private static int inputStage=-1, inputWait;
    /** 单次客户端进程内运行，无业务状态。 */
    private RoadNetworkClient() {}
    /** 等服务器订阅经真实 TCP 到达并完成绘制；保存帧缓冲截图供人工核验，不以缓存计数冒充视觉验收。 */
    public static void tick() {
        var client=Minecraft.getInstance();client.options.pauseOnLostFocus=false;
        if(!sized&&client.level!=null){client.getWindow().setWindowed(1600,900);sized=true;}
        if(Boolean.getBoolean("parkingNetworkObserver")){try{RoadRaceClient.tick();}catch(Throwable failure){failure.printStackTrace();NetworkFixture.result("observer","FAIL road race: "+failure);client.stop();}return;}
        if(done){if(++settled>100)client.stop();return;}if(client.level==null||client.player==null)return;
        try {
            if(inputStage>=0){input();return;}
            if(!ready&&client.screen instanceof net.minecraft.client.gui.screens.PauseScreen)client.setScreen(null);
            if(!ready){if(client.screen!=null||client.getOverlay()!=null)return;client.player.connection.sendCommand("road_network_ready");ready=true;}
            if(++ticks>1200)throw new AssertionError("Road subscription or rendering timed out");
            int arrows=top.nanhaiblog.slcatcityfacilities.roadmarking.RoadArrows.Kind.values().length*top.nanhaiblog.slcatcityfacilities.roadmarking.RoadArrows.Size.values().length+top.nanhaiblog.slcatcityfacilities.roadmarking.RoadGraphics.Kind.values().length;
            if(cache("SYMBOLS").size()!=arrows||cache("SEGMENTS").size()!=2||cache("MESHES").size()<arrows+2)return;
            if(cache("TEXTS").size()!=3||cache("FONT_MESHES").size()!=3)return;
            if(cache("MESHES").values().stream().anyMatch(mesh->((java.util.List<?>)mesh).isEmpty()))return;
            var materials=new java.util.HashSet<Object>();
            for(var text:cache("FONT_MESHES").values()) {
                if(((java.util.List<?>)text).isEmpty())throw new AssertionError("Native text glyph mesh must not be empty");
                for(var quad:(java.util.List<?>)text){var method=quad.getClass().getDeclaredMethod("material");method.setAccessible(true);materials.add(method.invoke(quad));}
            }
            if(materials.size()<2)throw new AssertionError("Minecraft and Noto text must use distinct actual glyph atlases");
            long quads=cache("MESHES").values().stream().mapToLong(v->((java.util.List<?>)v).size()).sum();
            if(quads<100)throw new AssertionError("Road geometry unexpectedly empty: "+quads);
            if(++settled<60)return;
            client.options.hideGui=true;
            if(settled<80)return;
            if(!captured){
                captured=true;
                // 测试源不经 Stonecutter；只按实际目标的原生截图重载选择参数，不改生产兼容层。
                for(var method:net.minecraft.client.Screenshot.class.getMethods())if(method.getName().equals("grab")&&method.getParameterCount()>=4&&method.getParameterTypes()[1]==String.class){
                    java.util.function.Consumer<net.minecraft.network.chat.Component> saved=message->{
                        client.execute(()->{inputStage=Boolean.getBoolean("roadRaceRequired")?200:0;client.options.hideGui=false;if(inputStage==0)client.player.connection.sendCommand("road_input_0");});
                    };
                    if(method.getParameterCount()==5)method.invoke(null,new java.io.File("."),"roads.png",client.getMainRenderTarget(),1,saved);
                    else method.invoke(null,new java.io.File("."),"roads.png",client.getMainRenderTarget(),saved);
                    return;
                }
                throw new AssertionError("No supported native screenshot entry point");
            }
        }catch(Throwable error){done=true;error.printStackTrace();NetworkFixture.result("client","FAIL road network: "+error);client.stop();}
    }
    /** 调用注入后的原生输入验证连接、强拆和 1/16 格推拉；潜行状态先经真实玩家输入包同步。 */
    private static void input()throws ReflectiveOperationException {
        var client=Minecraft.getInstance();
        if(inputStage==200){try{if(RoadRaceClient.tick()){inputStage=0;inputWait=0;client.player.connection.sendCommand("road_input_0");}}catch(Exception error){throw new AssertionError(error);}return;}
        if(inputStage==100){try{RoadFontNetworkCheck.tick();if(RoadFontNetworkCheck.done())inputStage=101;}catch(Exception error){throw new AssertionError(error);}return;}
        if(inputStage==101){try{if(RoadTerrainClient.tick())inputStage=102;}catch(Exception error){throw new AssertionError(error);}return;}
        if(inputStage==102){try{if(RoadPressureClient.tick()){client.player.connection.sendCommand("road_network_seen");NetworkFixture.result("client","PASS road native inputs, font resource reload, stair treads/risers, 10000-object pressure and chunk exit/re-entry; idle meshes unchanged");done=true;}}catch(Exception error){throw new AssertionError(error);}return;}
        if(inputStage==99)return;
        if(++inputWait>600)throw new AssertionError("Native road input timed out at stage "+inputStage);
        if(inputWait<40)return;
        if(inputStage==21) {
            inputStage=2;inputWait=0;client.player.connection.sendCommand("road_input_2");return;
        }
        if(inputStage<3) {
            double x=inputStage==0?40.95:44.95;
            if(Math.abs(client.player.getX()-x)>.05)return;
            if(!(client.player.getMainHandItem().getItem() instanceof top.nanhaiblog.slcatcityfacilities.item.RoadToolItem tool)
                    ||!tool.tool.equals(inputStage==2?"remover":"white_solid"))return;
            if(RoadClient.hits().size()!=1)throw new AssertionError("Native input must hit full cube corner");
            if(inputStage==2)client.options.keyAttack.setDown(true);
            var method=Minecraft.class.getDeclaredMethod(inputStage==2?"startAttack":"startUseItem");method.setAccessible(true);method.invoke(client);
            inputStage+=10;inputWait=0;return;
        }
        if(inputStage==3||inputStage==4) {
            if(Math.abs(client.player.getX()-40.95)>.05)return;
            if(!(client.player.getMainHandItem().getItem() instanceof top.nanhaiblog.slcatcityfacilities.item.RoadToolItem tool)
                    ||!tool.tool.equals("marker"))return;
            client.options.keyShift.setDown(inputStage==4);
            if(inputWait<42)return;
            if(RoadClient.hits().size()!=1)throw new AssertionError("Marker nudge must hit one point");
            var method=Minecraft.class.getDeclaredMethod("startUseItem");method.setAccessible(true);method.invoke(client);
            inputStage+=10;inputWait=0;return;
        }
        if(inputStage>=10) {
            int prior=inputStage-10;
            if(prior==1&&cache("SEGMENTS").size()!=3)return;
            if(prior==2&&cache("SEGMENTS").size()!=2)return;
            if(prior==1) {
                client.pauseGame(false);
                if(client.screen!=null)throw new AssertionError("Native Escape must consume pending road selection");
                inputStage=21;inputWait=0;return;
            }
            if(prior==2)client.options.keyAttack.setDown(false);
            if(prior==4)client.options.keyShift.setDown(false);
            if(client.screen!=null)throw new AssertionError("Unambiguous native road input must not open a confirmation screen: stage="+prior+", screen="+client.screen.getClass().getName());
            inputStage=prior+1;inputWait=0;client.player.connection.sendCommand("road_input_"+inputStage);return;
        }
        if(Math.abs(client.player.getY()-86)>.05)return;
        // 第二张原生帧缓冲显示手持标记物品时的完整一米立方体外框。
        for(var method:net.minecraft.client.Screenshot.class.getMethods())if(method.getName().equals("grab")&&method.getParameterCount()>=4&&method.getParameterTypes()[1]==String.class){
            java.util.function.Consumer<net.minecraft.network.chat.Component> saved=message->client.execute(()->{
                inputStage=100;client.player.connection.sendCommand("road_input_6");
            });
            inputStage=99;
            if(method.getParameterCount()==5)method.invoke(null,new java.io.File("."),"road-markers.png",client.getMainRenderTarget(),1,saved);
            else method.invoke(null,new java.io.File("."),"road-markers.png",client.getMainRenderTarget(),saved);
            return;
        }
        throw new AssertionError("No supported screenshot entry point");
    }
    /** 只读检查私有生产缓存，避免为测试新增可写调试接口；名称变化让测试显式失败。 */
    private static Map<?,?> cache(String name)throws ReflectiveOperationException {
        var field=RoadClient.class.getDeclaredField(name);field.setAccessible(true);return (Map<?,?>)field.get(null);
    }
}
