package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.nio.file.*;
import java.io.IOException;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** 仅在隔离的上海赛道专服生效。发车后两台车都由真实载人实体完成整圈运动。 */
@EventBusSubscriber(modid=Vehicles.ID)
public final class RaceServer {
    private static final ShanghaiCircuit MAIN=new ShanghaiCircuit(false),RIVAL=new ShanghaiCircuit(true);
    private static ServerPlayer driver,guest;
    private static Car blue,orange;
    private static MotorPool snapshot;
    private static long voucher;
    private static int stage,elapsed,age;
    private static int first,second;
    private static long startAt;
    static final Tune BUILD=Tune.RACE.adjust(0,-1).adjust(1,1);

    /** 将联网玩家放到发车位，只有陪跑车由夹具提前创建。主车必须从客户端选色、改装、回收再部署。 */
    private static void grid(ServerLevel level){
        var players=level.getServer().getPlayerList().getPlayers();
        guest=players.stream().filter(p->p.getScoreboardName().equals("ParkingObserver")).findFirst().orElseThrow();
        driver=players.getFirst()==guest?players.getLast():players.getFirst();
        level.setDayTime(1500);level.setWeatherParameters(12000,0,false,false);
        for(var p:players)p.setGameMode(GameType.CREATIVE);
        driver.connection.teleport(-27,-60,21.6525,0,10);
        guest.connection.teleport(-14,-60,36,90,12);
        driver.getInventory().setItem(0,new net.minecraft.world.item.ItemStack(Vehicles.SPAWN.get()));
        driver.getInventory().setItem(1,new net.minecraft.world.item.ItemStack(Vehicles.TUNER.get()));
        driver.getInventory().setItem(2,new net.minecraft.world.item.ItemStack(Vehicles.REMOVE.get()));
        driver.inventoryMenu.broadcastChanges();
        blue=new Car(Vehicles.CAR.get(),level);
        blue.setPos(-17,-60,36);blue.paint(1);blue.tune(Tune.RACE);blue.owner=guest.getStringUUID();
        if(!CarMotion.fits(blue)||!level.addFreshEntity(blue))throw new AssertionError("grid blocked");
        blue.toggle(0);
        stage=1;
        System.out.println("S7 RACE GRID "+driver.getScoreboardName());
    }

    /** 只向每位驾驶员提供原版七键输入。使用服务端的当前位置闭环选键，不施加速度或传送。 */
    private static void steer(ServerPlayer p,Car car,ShanghaiCircuit ai){
        var key=ai.control(car.getX(),car.getZ(),car.getYRot(),car.speed(),car.steer(),car.slip());
        p.setLastClientInput(new Input(key.gas()>0,key.gas()<0,key.turn()<0,key.turn()>0,key.handbrake(),false,false));
        if(elapsed%20==0||Math.abs(car.slip())>6)
            System.out.printf("S7 LAP %d %s %d %.2f %.2f %.2f %d %.1f %.1f%n",elapsed,ai.rival?"B":"A",ai.progress,
                car.getX(),car.getY(),car.getZ(),CarPose.kmh(car.speed()),car.slip(),ai.error);
        if(ai.error>17||car.getY()<-60.5||car.getY()>-58||!car.isAlive()||p.getVehicle()!=car)
            throw new AssertionError("off circuit "+ai.progress+" "+car.position()+" "+ai.error);
    }

    /** 通过正式 NBT 编解码器往返车库，验证跨车主、已使用凭据和被占车位都不会凭空生成或丢车。 */
    private static void verifyStorage(){
        String id=driver.getStringUUID();
        var pool=MotorPool.get(driver);
        if(snapshot==null&&pool.list(id).size()==1){
            var ops=net.minecraft.nbt.NbtOps.INSTANCE;
            var tag=MotorPool.CODEC.encodeStart(ops,pool).getOrThrow();
            snapshot=MotorPool.CODEC.parse(ops,tag).getOrThrow();
            voucher=pool.list(id).getFirst().key();
            if(!snapshot.list(id).equals(pool.list(id))||!snapshot.list(guest.getStringUUID()).isEmpty()||snapshot.deploy(guest,voucher))
                throw new AssertionError("private roster");
            System.out.println("S7 RACE PRIVATE ROSTER PASS");
        }else if(snapshot!=null&&pool.list(id).isEmpty()&&voucher!=0){
            if(pool.deploy(driver,voucher)||snapshot.deploy(driver,voucher)||snapshot.list(id).size()!=1)
                throw new AssertionError("duplicate or blocked vehicle");
            System.out.println("S7 RACE BLOCKED AND REPLAY PASS");voucher=0;
        }
    }

    /** 检查私人车库和重部署后的参数。两位玩家实际入座后用报名起点的世界时间统计圈速，最后等两车停稳、验证成绩并通知录制端。 */
    @SubscribeEvent public static void tick(ServerTickEvent.Pre event){
        if(!Boolean.getBoolean("s7.race")||stage==4)return;
        var server=event.getServer();var level=server.overworld();
        if(stage==0){
            var players=server.getPlayerList().getPlayers();
            if(players.size()==2&&players.stream().allMatch(p->p.connection.hasClientLoaded()))grid(level);
            return;
        }
        if(++age==24){
            blue.board(guest,0);
            if(guest.getVehicle()!=blue)throw new AssertionError("second client");
        }
        if(stage==1){
            verifyStorage();
            if(!(driver.getVehicle() instanceof Car car))return;
            orange=car;
            if(snapshot==null||!car.tune().equals(BUILD)||car.paint()!=0||!MotorPool.get(driver).list(driver.getStringUUID()).isEmpty())
                throw new AssertionError("garage restore");
            System.out.println("S7 GARAGE RESTORE PASS "+car.tune()+" "+car.position());
            stage=2;
        }
        if(stage==2){
            if(++elapsed>320)throw new AssertionError("race enrollment");
            if(orange.run==null||blue.run==null)return;
            if(orange.run.heat!=blue.run.heat)throw new AssertionError("separate races");
            if(level.getGameTime()<orange.run.heat.start)return;
            startAt=orange.run.heat.start;elapsed=0;stage=3;
            System.out.println("S7 BOTH ENTERED PASS");
        }
        elapsed++;
        steer(driver,orange,MAIN);steer(guest,blue,RIVAL);
        if(first==0&&orange.run==null)first=(int)(level.getGameTime()-startAt);
        if(second==0&&blue.run==null)second=(int)(level.getGameTime()-startAt);
        if(first!=0&&MAIN.progress<5180||second!=0&&RIVAL.progress<5180)throw new AssertionError("early finish");
        if(elapsed>3000)throw new AssertionError("lap timeout");
        if(first*second==0||blue.moving()||orange.moving())return;
        if(MAIN.peak<250||RIVAL.peak<230||MAIN.slides<10)throw new AssertionError("speed or drift");
        String result="S7 SHANGHAI PASS ticks="+first+","+second+" peak="+MAIN.peak+","+RIVAL.peak+
            " driftTicks="+MAIN.slides+" maxDeviation="+MAIN.error+","+RIVAL.error;
        System.out.println(result);
        if(!MAIN.finished()||!RIVAL.finished())throw new AssertionError("incomplete lap");
        try{Files.writeString(Path.of("../finish.txt"),result);}catch(IOException ex){throw new AssertionError(ex);}
        stage=4;
    }
}
