package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.*;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.*;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

/** 只在专用测试客户端创建固定种子的独立世界，记录实际呈现的帧间隔。 */
@EventBusSubscriber(modid="slcatcityfacilities",value=Dist.CLIENT)
public final class RoadBench {
    private static int stage,ticks;
    private static long last;
    private static final List<Long> samples=new ArrayList<>();
    /** 双端录制跳过建档，单机用独立世界按选项进入灯影与车窗检查、重登检查、性能测试或驾驶回放。 */
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        if(Boolean.getBoolean("s7.console")||Boolean.getBoolean("s7.race"))return;
        var mc=Minecraft.getInstance();
        if(stage==0 && mc.getOverlay()==null && mc.screen!=null){
            mc.options.pauseOnLostFocus=false;mc.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
            mc.options.renderDistance().set(6);
            mc.options.simulationDistance().set(5);
            mc.options.enableVsync().set(false);
            mc.options.framerateLimit().set(260);
            org.lwjgl.glfw.GLFW.glfwSetWindowSize(mc.getWindow().handle(),1280,720);
            var settings=new LevelSettings("S7",GameType.CREATIVE,false,Difficulty.PEACEFUL,true,new GameRules(FeatureFlags.DEFAULT_FLAGS),WorldDataConfiguration.DEFAULT);
            stage=1;
            mc.createWorldOpenFlows().createFreshLevel(R3Checks.WORLD,settings,new WorldOptions(42,false,false),WorldPresets::createFlatWorldDimensions,mc.screen);
            return;
        }
        if(stage!=0&&Boolean.getBoolean("vehicle.s12")){S12Checks.step(mc);return;}
        if(stage!=0&&"1".equals(System.getenv("S7_LIGHT_TEST"))){BeamChecks.tick(mc);return;}
        if(stage!=0&&"1".equals(System.getenv("S7_R3"))){R3Checks.tick(mc);return;}
        if(stage==5||("1".equals(System.getenv("S7_FILM"))&&stage!=0)){
            if(stage==5&&DriveFilm.tick==0&&!CarClient.cars.isEmpty())return;
            if(DriveFilm.tick>0||mc.screen==null)DriveFilm.step(mc);
            return;
        }
        if(mc.level==null||mc.player==null||mc.screen!=null)return;
        if(stage==1){
            stage=2;
            var server=mc.getSingleplayerServer();
            server.execute(()->server.getPlayerList().getPlayers().getFirst().connection.teleport(.5,-60,-6,0,9));
        }
        ticks++;
        if(ticks==600||ticks==1200||ticks==1800){samples.clear();last=0;stage=3;}
        if(ticks==1040||ticks==1640){
            int count=ticks==1040?1:7;
            var server=mc.getSingleplayerServer();
            server.execute(()->{
                for(int i=0;i<count;i++){
                    Car c=new Car(Vehicles.CAR.get(),server.overworld());
                    c.setPos(count==1?.5:((i%4)-1.5)*4,-60,count==1?0:8+(i/4)*8);
                    c.paint(i%6);
                    server.overworld().addFreshEntity(c);
                }
            });
        }
        if(ticks==1150||ticks==1750)net.minecraft.client.Screenshot.grab(mc.gameDirectory,"bench-"+ticks+".png",mc.getMainRenderTarget(),1,msg->{});
        if(ticks==1000||ticks==1600||ticks==2200){
            stage=4;
            double avg=samples.stream().mapToLong(Long::longValue).average().orElseThrow();
            Collections.sort(samples);
            System.out.println("ROAD_BENCH cars="+CarClient.cars.size()+" "+mc.getWindow().getWidth()+"x"+mc.getWindow().getHeight()+" frames="+samples.size()+" fps="+1e9/avg+" p99_ms="+samples.get(samples.size()*99/100)/1e6);
            if(ticks==2200){
                if(!"after".equals(System.getenv("S7_FILM"))){mc.stop();return;}
                var server=mc.getSingleplayerServer();
                var ids=CarClient.cars.stream().map(Car::getId).toList();
                server.execute(()->{
                    for(int id:ids)if(server.overworld().getEntity(id) instanceof Car car)car.discard();
                });
                stage=5;
            }
        }
    }
    /** 在渲染帧结束时取样，跳过预热阶段和首个不完整间隔。 */
    @SubscribeEvent public static void frame(RenderFrameEvent.Post event){
        if(stage!=3)return;
        long now=System.nanoTime();
        if(last!=0)samples.add(now-last);
        last=now;
    }
}

