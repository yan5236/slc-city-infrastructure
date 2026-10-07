package top.nanhaiblog.slcatcityfacilities.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.Blocks;
import top.nanhaiblog.slcatcityfacilities.NetworkFixture;
import top.nanhaiblog.slcatcityfacilities.RoadRaceServer;

/** 双客户端并发回归调用注入后的真实点选输入与既有编辑请求，不直接访问服务端领域图。 */
final class RoadRaceClient {
    private static int stage,ticks,delay;
    private static EditorSession session;
    private static boolean accepted,reported;
    /** 每个 JVM 独立保存自己的客户端进度。 */
    private RoadRaceClient() {}
    /** 实际点选两端、选择段、预览两百毫米并等待双方；第二连接明确验证旧修订失败。 */
    static boolean tick() throws Exception {
        var client=Minecraft.getInstance();if(client.level==null||client.player==null)return false;client.options.pauseOnLostFocus=false;
        boolean observer=Boolean.getBoolean("parkingNetworkObserver");
        if(stage==8){if(observer&&++ticks>60)client.stop();return true;}
        if(++ticks>2400)throw new AssertionError("Road concurrent client timed out at "+stage);
        if(stage==0){if(!observer)client.player.connection.sendCommand("road_race_ready");stage=1;}
        if(stage==1) {
            if(!client.level.getBlockState(RoadRaceServer.FLAG).is(Blocks.EMERALD_BLOCK)||Math.abs(client.player.getX()+2.5)>.05||Math.abs(client.player.getY()-83)>.05)return false;
            if(client.screen instanceof net.minecraft.client.gui.screens.PauseScreen)client.setScreen(null);
            if(client.screen!=null||client.getOverlay()!=null||RoadClient.hits().size()!=1)return false;
            click();stage=2;return false;
        }
        if(stage==2) {
            var field=RoadClient.class.getDeclaredField("draft");field.setAccessible(true);if(((java.util.List<?>)field.get(null)).size()!=1)return false;
            client.player.connection.sendCommand("road_race_first");stage=3;return false;
        }
        if(stage==3) {
            if(!client.level.getBlockState(RoadRaceServer.FLAG).is(Blocks.REDSTONE_BLOCK)||Math.abs(client.player.getX()-2.5)>.05)return false;
            if(RoadClient.hits().size()!=1)return false;click();stage=4;return false;
        }
        if(stage==4) {
            if(!(client.screen instanceof RoadScreen screen))return false;session=screen.session;
            var object=session.device.getAsJsonArray("objects").asList().stream().map(com.google.gson.JsonElement::getAsJsonObject).filter(p->p.get("kind").getAsString().equals("segment")).findFirst().orElseThrow();stage=5;
            session.request("road",EditorSession.object("op","object","object",object.get("id").getAsString()),data->{session.device=data;
                session.request("road",EditorSession.object("op","style","width",200,"dash",0,"gap",0),result->{session.device=result;client.player.connection.sendCommand("road_race_prepared");});
            });return false;
        }
        if(stage==5) {
            if(!session.error.isEmpty())throw new AssertionError("Concurrent preview failed: "+session.error);
            if(!client.level.getBlockState(RoadRaceServer.FLAG).is(Blocks.DIAMOND_BLOCK))return false;
            if(observer&&++delay<40)return false;stage=6;
            session.request("road",EditorSession.object("op","commit"),result->{accepted=true;session.device=result;});return false;
        }
        if(stage==6) {
            if(observer){if(session.error.isEmpty())return false;if(!session.error.equals("error.slcatcityfacilities.config_changed"))throw new AssertionError("Wrong concurrent rejection: "+session.error);if(accepted)throw new AssertionError("Stale client unexpectedly committed");}
            else {if(!session.error.isEmpty())throw new AssertionError("First concurrent commit failed: "+session.error);if(!accepted)return false;}
            client.player.connection.sendCommand("road_race_completed");stage=7;return false;
        }
        if(stage==7) {
            if(!client.level.getBlockState(RoadRaceServer.FLAG).is(Blocks.GOLD_BLOCK))return false;
            RoadClient.clearDraft();client.setScreen(null);stage=8;ticks=0;
            if(observer&&!reported){NetworkFixture.result("observer","PASS road race: actual second TCP client received stale-revision rejection; no partial update");reported=true;}
            return true;
        }
        return false;
    }
    /** 点选经当前玩家原生输入和服务器重新射线，测试不发送任意点 UUID。 */
    private static void click() throws Exception {var method=Minecraft.class.getDeclaredMethod("startUseItem");method.setAccessible(true);method.invoke(Minecraft.getInstance());}
}
