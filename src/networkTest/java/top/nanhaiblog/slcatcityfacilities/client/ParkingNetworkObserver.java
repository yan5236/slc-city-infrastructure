package top.nanhaiblog.slcatcityfacilities.client;

import net.minecraft.client.Minecraft;
import top.nanhaiblog.slcatcityfacilities.NetworkFixture;
import top.nanhaiblog.slcatcityfacilities.ParkingNetworkServer;
import top.nanhaiblog.slcatcityfacilities.recognizer.RecognizerEntity;

/** 第二个真实客户端只观察原生方块实体同步，不共享主客户端配置会话。 */
public final class ParkingNetworkObserver {
    private static boolean ready,done,sawDefault;
    private static int ticks;
    /** 独立观察客户端无实例。 */
    private ParkingNetworkObserver() {}
    /** 进入世界后等待另一玩家保存的方向和颜色到达本机实体，超时明确失败。 */
    public static void tick() {
        var client=Minecraft.getInstance();if(done||client.player==null||client.level==null)return;
        try {
            if(!ready){if(client.screen!=null||client.getOverlay()!=null)return;client.player.connection.sendCommand("parking_observer_ready");ready=true;}
            if(++ticks>1200)throw new AssertionError("Observer sync timeout");
            if(!sawDefault && client.level.getBlockEntity(ParkingNetworkServer.READER) instanceof RecognizerEntity reader && !reader.parking.exit){
                sawDefault=true;client.player.connection.sendCommand("parking_observer_saw_reader");
            }
            if(sawDefault && client.level.getBlockEntity(ParkingNetworkServer.READER) instanceof RecognizerEntity reader && reader.parking.exit && reader.parking.text.color(1,0)==0xFF123456){
                done=true;NetworkFixture.result("observer","PASS multiplayer: second client received recognizer direction and template color");client.stop();
            }
        }catch(Throwable error){done=true;error.printStackTrace();NetworkFixture.result("observer","FAIL multiplayer: "+error);client.stop();}
    }
}
