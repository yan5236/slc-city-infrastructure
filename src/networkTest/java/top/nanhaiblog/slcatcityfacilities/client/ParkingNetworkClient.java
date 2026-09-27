package top.nanhaiblog.slcatcityfacilities.client;

import net.minecraft.client.Minecraft;
import top.nanhaiblog.slcatcityfacilities.NetworkFixture;

/** 通过生产页面会话和网络通道验证停车写入、分页、模板及界面打开。 */
public final class ParkingNetworkClient {
    private static int stage,ticks,finishTicks;
    /** 专用客户端回归无实例。 */
    private ParkingNetworkClient() {}
    /** 顺序等待真实响应；任何超时或服务端拒绝均报告失败，不模拟回调结果。 */
    public static void tick() {
        var client=Minecraft.getInstance();if(stage==4){
            if(++finishTicks==20){NetworkFixture.result("client","PASS network: signal chunks plus parking settings, resident pagination and recognizer template round trip");client.stop();}return;
        }
        try{
            if(++ticks>1800)throw new AssertionError("Parking TCP round trip timeout: stage="+stage+" screen="+client.screen);
            if(stage==0){client.player.connection.sendCommand("parking_network_1");stage=1;}
            if(!(client.screen instanceof ModernScreen screen))return;
            if(!screen.session.error.isEmpty())throw new AssertionError(screen.session.error);
            if(stage==1 && screen instanceof ParkingServerScreen){stage=2;var s=screen.session;
                s.request("parking",EditorSession.object("op","settings","revision",s.device.get("revision").getAsLong(),"capacity",7,"zone","UTC"),saved->{
                    s.device=saved;s.request("parking",EditorSession.object("op","resident_add","revision",saved.get("revision").getAsLong(),"plate","NETWORK-1"),added->{
                        s.device=added;s.request("parking",EditorSession.object("op","page","table","residents","page",0,"size",8),page->{
                            if(page.get("total").getAsInt()!=1||!page.getAsJsonArray("rows").get(0).getAsJsonObject().get("plate").getAsString().equals("NETWORK-1"))throw new AssertionError("Resident page mismatch");
                            client.player.connection.sendCommand("parking_network_2");
                        });
                    });
                });
            }else if(stage==2 && screen instanceof RecognizerScreen){stage=3;var s=screen.session;var data=s.device.deepCopy();
                data.addProperty("op","recognizer_save");data.addProperty("exit",true);
                data.getAsJsonArray("templates").get(1).getAsJsonArray().get(0).getAsJsonObject().addProperty("color",0x123456);
                s.request("parking",data,saved->{
                    if(!saved.get("exit").getAsBoolean()||saved.getAsJsonArray("templates").get(1).getAsJsonArray().get(0).getAsJsonObject().get("color").getAsInt()!=0x123456)throw new AssertionError("Template response mismatch");
                    client.player.connection.sendCommand("parking_network_3");stage=4;

                });
            }
        }catch(Throwable error){stage=4;error.printStackTrace();NetworkFixture.result("client","FAIL parking network: "+error);client.stop();}
    }
}
