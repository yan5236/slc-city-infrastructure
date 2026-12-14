package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.client.*;
import net.minecraft.client.input.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import java.util.List;
import java.util.ArrayList;

/** 离屏专用测试。只向游戏界面发送逻辑事件，使用独立平坦世界、实际服务端验证和原版截图。 */
final class S12Checks {
    private static final boolean DIAL_SWEEP="1".equals(System.getenv("S12_DIAL_SWEEP"));
    private static int tick;
    private static final List<ServerPlayer> guests=new ArrayList<>();
    private static Car car;
    private static net.minecraft.world.phys.Vec3 expected;

    /** 断言失败附带操作时刻，避免误报缺图或超时为通过。 */
    private static void check(boolean ok,String name){
        if(!ok)throw new AssertionError("S12 "+tick+" "+name);
        System.out.println("S12 PASS "+tick+" "+name);
    }
    /** 只读取当前游戏的帧缓冲，不获取系统桌面图像。 */
    private static void shot(Minecraft mc,String name){
        Screenshot.grab(mc.gameDirectory,name+".png",mc.getMainRenderTarget(),1,msg->{});
    }
    /** 在主驾每隔两刻换一次观察方向并恢复视角。换座返回后用实际按键逐一检查左转、右转、双闪与取消，并保留亮灯帧供颜色复核。 */
    private static void inspectDials(Minecraft mc){
        switch(tick){
            case 290 -> KeyMapping.click(Dashboard.LEFT.getKey());
            case 300 -> KeyMapping.click(Dashboard.RIGHT.getKey());
            case 310,320 -> KeyMapping.click(Dashboard.HAZARD.getKey());
            case 295,305,315,325 -> {
                int expectedFlash=switch(tick){
                    case 295 -> CarControls.LEFT;
                    case 305 -> CarControls.RIGHT;
                    case 315 -> CarControls.HAZARD;
                    default -> CarControls.OFF;
                };
                var controls=DeckClient.car.controls;
                check(controls.signal()==expectedFlash&&controls.flash()==expectedFlash,"indicator phase "+expectedFlash);
                shot(mc,"signal-"+expectedFlash);
            }
            case 421 -> shot(mc,"signal-deck");
        }
        if(tick<194||tick>212||tick%2!=0)return;
        int view=(tick-194)/2;
        if(view>0)shot(mc,"dial-"+(view-1));
        float yaw=DeckClient.car.getYRot()+(view==9?0:(view-4)*4);
        float pitch=view==9?5:24-Math.abs(view-4)*2;
        mc.player.setYRot(yaw);
        mc.player.yRotO=yaw;
        mc.player.setXRot(pitch);
        mc.player.xRotO=pitch;
    }
    /** 走实际画布坐标换算和鼠标处理函数；不调用 GLFW 鼠标接口。 */
    private static void click(Minecraft mc,int x,int y){
        var s=mc.screen;
        int w=s instanceof Garage?1440:s instanceof SeatScreen?920:1280,h=s instanceof DeckScreen?600:800;
        double scale=s instanceof VehicleScreen?Math.min(s.width*.94/w,s.height*.92/h):Math.min(s.width*.926/w,s.height*.89/h);
        var e=new MouseButtonEvent(s.width*.5+(x-w*.5)*scale,s.height*.5+(y-h*.5)*scale,new MouseButtonInfo(0,0));
        check(s.mouseClicked(e,false),"click "+x+" "+y);
        s.mouseReleased(e);
    }
    /** 在原版平坦世界布置停车位，通过服务端同步部署器，先验证库存和原车型动力。 */
    private static void prepare(Minecraft mc){
        TuneChecks.main(new String[0]);PoseChecks.verify();
        mc.options.guiScale().set(2);mc.options.framerateLimit().set(48);
        mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
        var server=mc.getSingleplayerServer();
        server.execute(()->{
            var level=server.overworld();
            var p=server.getPlayerList().getPlayers().getFirst();
            level.setDayTime(2000);level.setWeatherParameters(12000,0,false,false);
            for(int x=-10;x<=10;x++)for(int z=-12;z<30;z++)
                level.setBlockAndUpdate(new BlockPos(x,-61,z),(Math.abs(x)==7?Blocks.WHITE_CONCRETE:Blocks.GRAY_CONCRETE).defaultBlockState());
            p.connection.teleport(.5,-60,-6,0,9);
            p.setItemInHand(InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(Vehicles.SPAWN.get()));
        });
    }
    /** 校验虚影落点并布置上车、换座和行车场景，最后让驾驶员下车到空车位，供回收车再次部署。 */
    private static void server(Minecraft mc,int frame){
        var server=mc.getSingleplayerServer();
        server.execute(()->{
            var level=server.overworld();
            var driver=server.getPlayerList().getPlayers().getFirst();
            if(frame==98){
                Workshop.order(driver,new Workshop.Order("unknown","jade"));
                Workshop.order(driver,new Workshop.Order("youli_s12","unknown"));
            }
            if(frame==140){
                car=(Car)level.getEntity(CarClient.cars.iterator().next().getId());
                check(car!=null&&car.spec().id().equals("youli_s12")&&car.paint()==4,"deployed model and jade paint");
                check(car.position().distanceToSqr(expected)<.0001,"actual position matches preview");
                check(car.tune().power()==145&&car.tune().top()==105&&car.tune().sprint()>Tune.STOCK.sprint(),"family calibration");
                driver.setItemInHand(InteractionHand.MAIN_HAND,net.minecraft.world.item.ItemStack.EMPTY);
                var mirror=car.position().add(Car.offset(-1.32,0,-1.09,car.getYRot()));
                driver.connection.teleport(mirror.x,mirror.y,mirror.z,car.getYRot()+132,7);
                for(int i=0;i<3;i++)guests.add(FilmSetup.player(level,-8,10+i));
                var sports=new Car(Vehicles.CAR.get(),level);
                sports.setPos(-5.8,-60,-1);level.addFreshEntity(sports);
            }
            if(frame==149)car.controls.request(Cabin.SIGNAL,CarControls.LEFT);
            if(frame==157){
                car.controls.request(Cabin.SIGNAL,CarControls.OFF);
                var front=car.position().add(Car.offset(-2.93,0,-2.42,car.getYRot()));
                driver.connection.teleport(front.x,front.y,front.z,car.getYRot()+127,6);
            }
            if(frame==171){
                car.toggle(0);car.toggle(1);car.toggle(4);
                var right=guests.get(2);
                var start=car.position().add(Car.offset(1.87,0,.82,car.getYRot()));
                right.snapTo(start.x,start.y,start.z,car.getYRot()-90,12);
                var handle=CarUse.target(right);
                check(handle!=null&&handle.car()==car&&handle.part()==5,"right rear door ray");
                CarUse.act(right,-1);
                check(car.open(5),"right rear door opened from outside");
            }
            if(frame==188){
                car.board(driver,0);
                car.board(guests.get(0),1);car.board(guests.get(1),2);
                var right=guests.get(2);
                var seat=CarUse.target(right);
                check(seat!=null&&seat.car()==car&&seat.part()==10,"right rear seat ray");
                CarUse.act(right,-1);
                check(car.seat(4)==right.getId()&&!car.open(5),"right rear seated and door closed");
                check(car.occupied()==4&&car.getPassengers().size()==4,"four riders");
                check(!car.switchSeat(driver,4)&&!car.switchSeat(driver,-1)&&!car.switchSeat(driver,5),"occupied and invalid seats rejected");
            }
            if(frame==557){
                driver.stopRiding();
                driver.connection.teleport(3.5,-60,-10,0,9);
                driver.setItemInHand(InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(Vehicles.SPAWN.get()));
            }
            if(frame==528){
                check(car.moving()&&!car.switchSeat(driver,3),"cannot leave driver seat while moving");
            }
            if(frame==287){
                guests.add(FilmSetup.player(level,4,3));
                check(car.seat(0)==driver.getId(),"driver authority restored");
                car.toggle(4);
            }
            if(frame==306){
                car.board(guests.get(3),3);
                check(car.occupied()==5&&car.getPassengers().size()==5,"five occupied seats");
                for(int i=0;i<5;i++)check(car.seat(i)>=0,"rider "+i);
                car.controls.request(Cabin.WINDOW,20);
                check(car.controls.target(3)==0,"invalid rear window rejected");
            }
            if(frame==480){
                var guest=guests.get(3);
                guest.stopRiding();
                check(car.seat(3)<0&&car.occupied()==4,"leaving frees only that seat");
                check(car.controls.target(3)==4&&car.controls.target(2)==0,"independent rear windows");
                check(car.controls.opening(3)>.99f,"rear glass reached stop");
                car.controls.request(Cabin.SIGNAL,0);
                car.tune(Tune.STREET.forCar(car.spec()));
                var pool=MotorPool.get(driver);
                check(pool!=null&&pool.store(car),"garage record");
                var record=pool.list(driver.getStringUUID()).getFirst();
                check(record.model().equals(car.spec().id())&&record.paint()==4&&record.kit()==Tune.STREET.bits(),"garage identity");
            }
        });
    }
    /** 逐刻验证部署、五座、车机、灯光及改装车重新部署。设 S12_DIAL_SWEEP=1 时额外检查九个驾驶位角度和转向灯，无需操作系统窗口焦点。 */
    static void step(Minecraft mc){
        if(mc.player==null||mc.level==null||tick==0&&mc.screen!=null)return;
        ++tick;
        if(DIAL_SWEEP)inspectDials(mc);
        if(tick%40==0)System.out.println("S12 FRAME "+tick+" sound="+new java.io.File(mc.gameDirectory,"sound.wav").length());
        switch(tick){
            case 1 -> prepare(mc);
            case 35 -> {
                check(mc.player.getMainHandItem().is(Vehicles.SPAWN.get()),"deployer");
                KeyMapping.click(mc.options.keyUse.getKey());
            }
            case 44 -> {click(mc,320,380);click(mc,1150,724);}
            case 52 -> {
                check(mc.screen==null&&CarClient.preview()!=null&&CarClient.preview().model()==VehicleSpec.DEFAULT&&CarClient.cars.isEmpty(),"sports preview in world");
                shot(mc,"00-sport-preview");
                mc.pauseGame(false);
            }
            case 55 -> {
                check(mc.screen==null&&CarClient.preview()==null&&CarClient.cars.isEmpty(),"Esc cancels preview without pausing");
                KeyMapping.click(mc.options.keyUse.getKey());
            }
            case 59 -> {click(mc,992,394);click(mc,1150,724);mc.player.getInventory().setSelectedSlot(1);}
            case 63 -> {
                check(mc.screen==null&&CarClient.preview()==null&&CarClient.cars.isEmpty(),"slot change cancels placement");
                mc.player.getInventory().setSelectedSlot(0);
            }
            case 65 -> {
                KeyMapping.click(mc.options.keyUse.getKey());
            }
            case 70 -> shot(mc,"01-catalog");
            case 74 -> click(mc,992,394);
            case 79 -> click(mc,1150,522);
            case 98 -> {
                check(CarClient.cars.isEmpty()&&CarClient.preview()==null&&mc.screen instanceof Garage,"no deployment on selection");
                server(mc,tick);shot(mc,"02-paint");
                var s=(Garage)mc.screen;
                var e=new MouseButtonEvent(s.width*.32,s.height*.44,new MouseButtonInfo(0,0));
                check(s.mouseClicked(e,false)&&s.mouseDragged(e,s.w*.175,0)&&s.mouseReleased(e),"orbit");
            }
            case 116 -> shot(mc,"03-orbit");
            case 122 -> {
                check(CarClient.cars.isEmpty(),"unknown model and paint rejected");
                click(mc,1150,724);
            }
            case 124 -> mc.player.setYRot(-18);
            case 127 -> {
                var preview=CarClient.preview();
                check(mc.screen==null&&CarClient.cars.isEmpty()&&preview!=null&&preview.model().id().equals("youli_s12")
                    &&preview.paint()==4&&preview.saved()==null,"jade family preview with garage closed");
                shot(mc,"03a-preview");
                expected=CarUse.placement(mc.player);
                mc.player.setYRot(0);
            }
            case 132 -> {
                var landing=CarUse.placement(mc.player);
                check(landing!=null&&landing.distanceToSqr(expected)>1&&CarClient.cars.isEmpty(),"preview follows turn");
                expected=landing;
                KeyMapping.click(mc.options.keyUse.getKey());
            }
            case 137 -> {
                check(CarClient.preview()==null&&CarClient.cars.size()==1,"single use consumes preview once");
                mc.options.hideGui=true;
            }
            case 140,149,157,171,188,287,306,480 -> server(mc,tick);
            case 148 -> shot(mc,"mirror-off");
            case 154 -> shot(mc,"mirror-on");
            case 169 -> shot(mc,"04-exterior");
            case 185 -> shot(mc,"05-doors");
            case 216 -> {
                check(DeckClient.car!=null&&DeckClient.car.occupied()==4,"synced occupants");
                shot(mc,"06-driver");KeyMapping.click(Dashboard.SEATS.getKey());
            }
            case 219 -> mc.options.hideGui=false;
            case 229 -> {shot(mc,"07-seats");click(mc,401,496);}
            case 234 -> {check(DeckClient.car.seat(0)==mc.player.getId(),"occupied kept driver");click(mc,285,496);}
            case 251 -> {
                check(DeckClient.car.seat(3)==mc.player.getId()&&DeckClient.car.seat(0)<0,"rear center switch");
                shot(mc,"08-rear");KeyMapping.click(Dashboard.SEATS.getKey());
            }
            case 267 -> {shot(mc,"09-rear-map");click(mc,183,326);}
            case 326 -> {check(DeckClient.car.occupied()==5,"five seats synced");KeyMapping.click(Dashboard.SEATS.getKey());}
            case 338 -> {shot(mc,"10-full");mc.screen.onClose();}
            case 342 -> KeyMapping.click(DeckClient.KEY.getKey());
            case 363 -> {shot(mc,"11-cockpit");click(mc,805,349);}
            case 382 -> {check(DeckClient.car.open(4),"rear panel from deck");shot(mc,"12-rear-door");click(mc,1110,96);}
            case 396 -> {check(!DeckClient.car.open(4),"close all panels");click(mc,324,551);}
            case 408 -> click(mc,1204,459);
            case 416 -> click(mc,794,199);
            case 425 -> click(mc,985,140);
            case 446 -> {check(DeckClient.car.controls.signal()==1&&DeckClient.car.controls.beam()==1,"turn and low beams");shot(mc,"13-windows");click(mc,504,548);}
            case 461 -> {check(DeckClient.car.cabin.state.page()==Cabin.MUSIC,"music page");shot(mc,"14-player");click(mc,659,550);}
            case 475 -> {check(DeckClient.car.cabin.state.page()==Cabin.LIBRARY,"library page");shot(mc,"15-library");click(mc,108,550);}
            case 485 -> mc.screen.onClose();
            case 493 -> shot(mc,"15a-driver-hud");
            case 499 -> {mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.options.keyUp.setDown(true);}
            case 528 -> {
                server(mc,tick);check(DeckClient.car.speed()>0,"driving");shot(mc,"16-drive");mc.options.keyUp.setDown(false);
                mc.options.keyJump.setDown(true);
            }
            case 557 -> {mc.options.keyJump.setDown(false);server(mc,tick);}
            case 572,601 -> KeyMapping.click(mc.options.keyUse.getKey());
            case 581,610 -> {
                click(mc,340,131);click(mc,320,380);click(mc,1180,720);
                var preview=CarClient.preview();
                check(mc.screen==null&&preview!=null&&preview.saved()!=null&&preview.saved().kit()==Tune.STREET.bits()
                    &&preview.paint()==4&&preview.model().id().equals("youli_s12"),"saved preview preserves tuned vehicle");
            }
            case 593 -> {shot(mc,"17-saved-preview");mc.pauseGame(false);}
            case 617 -> {
                check(CarClient.cars.size()==2,"cancelled preview leaves garage record intact");
                KeyMapping.click(mc.options.keyUse.getKey());
            }
            case 631 -> {
                check(CarClient.preview()==null&&CarClient.cars.size()==3&&CarClient.cars.stream().anyMatch(c->
                    c.distanceToSqr(mc.player)<40&&c.spec().id().equals("youli_s12")&&c.paint()==4&&c.tune().bits()==Tune.STREET.bits()),
                    "saved vehicle restored only on use");
                System.out.println("S12 ALL PASS");mc.stop();
            }
        }
    }
}
