package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** 隔离专服录像夹具。使用真实两个连接，安排上车后只观察由客户端网络操作产生的状态。 */
@EventBusSubscriber(modid=Vehicles.ID)
public final class ConsoleServer {
    private static Car car;
    private static final boolean FAMILY=Boolean.getBoolean("vehicle.duo");
    private static int tick;
    private static ServerPlayer driver,guest;
    /** 两端加载完成后在平地部署车辆，通过原有座位入口入座。没有测试开关时完全不运行。 */
    @SubscribeEvent public static void tick(ServerTickEvent.Post e){
        if(!Boolean.getBoolean("s7.console"))return;
        var server=e.getServer();
        var players=server.getPlayerList().getPlayers();
        if(car==null){
            if(players.size()!=2||players.stream().anyMatch(p->!p.connection.hasClientLoaded()))return;
            guest=players.stream().filter(p->p.getScoreboardName().equals("ParkingObserver")).findFirst().orElseThrow();
            driver=players.getFirst()==guest?players.getLast():players.getFirst();
            var level=server.overworld();
            level.setDayTime(11000);
            for(var player:players){
                player.setGameMode(GameType.CREATIVE);
                player.connection.teleport(player==driver?3:-3,-60,0,0,0);
            }
            car=new Car(Vehicles.CAR.get(),level);
            if(FAMILY)car.model(VehicleSpec.find("youli_s12"));
            car.setPos(0,-60,0);car.paint(0);
            level.addFreshEntity(car);car.toggle(0);car.toggle(FAMILY?5:1);
        }
        tick++;
        if(tick==45){
            car.board(driver,0);car.board(guest,FAMILY?4:1);
            if(!driver.isPassenger()||!guest.isPassenger())throw new AssertionError("S7 seats");
            System.out.println("S7 TCP SEATED "+driver.getScoreboardName()+" "+guest.getScoreboardName());
        }
        if(tick%20==0)System.out.println("S7 SERVER "+tick+" page="+car.cabin.state.page()+" playing="+car.cabin.state.playing()+" speed="+car.speed());
        if(tick==895&&car.cabin.state.owner()!=-1)throw new AssertionError("source left but music active");
    }
}
