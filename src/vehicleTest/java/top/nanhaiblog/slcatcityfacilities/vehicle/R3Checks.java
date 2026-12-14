package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.input.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

/** 在独立平坦世界走原版保存、标题页重开及乘员控制路径，不访问玩家已有存档。 */
final class R3Checks {
    static final String WORLD="S7-"+System.currentTimeMillis();
    private static int frame,stage,wait;
    private static java.util.UUID vehicle;
    private static java.io.File shots;
    private static final boolean RECORD="1".equals(System.getenv("S7_R3_VIDEO"));
    private static final int DASH_START=338,DASH_TICKS=140;

    /** 断言失败打印实际座位与操作阶段，便于区分尚未骑乘和座位丢失。 */
    private static void check(boolean ok,String message){
        if(!ok)throw new AssertionError("S7 R3 "+stage+"/"+frame+" "+message);
        System.out.println("S7 R3 PASS "+message);
    }

    /** 经 GUI 实际缩放和按下、松开事件点击中控画布指定位置。 */
    private static void click(Minecraft mc,int x,int y){
        if(!(mc.screen instanceof DeckScreen d))throw new AssertionError("missing deck "+frame);
        double scale=Math.min(d.width*.926/1280,d.height*.89/600);
        var e=new MouseButtonEvent(d.width*.5+(x-640)*scale,d.height*.5+(y-300)*scale,new MouseButtonInfo(0,0));
        check(d.mouseClicked(e,false),"click "+x+" "+y);
        d.mouseReleased(e);
    }

    /** 搭建带路肩标线的夜间道路，除测试世界外不改动任何存档。 */
    private static void road(Minecraft mc){
        shots=new java.io.File(mc.gameDirectory,"r3-"+WORLD);
        check(shots.mkdirs(),"new screenshot folder");
        System.out.println("S7 R3 IMAGES "+shots);
        mc.options.guiScale().set(2);
        mc.options.framerateLimit().set(90);
        mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
        var server=mc.getSingleplayerServer();
        server.execute(()->{
            var level=server.overworld();
            level.setDayTime(17500);
            level.setWeatherParameters(12000,0,false,false);
            for(int z=-10;z<52;z++)for(int x=-9;x<=9;x++){
                var block=Math.abs(x)==7||x==0&&z%7>=4?Blocks.WHITE_CONCRETE:Blocks.GRAY_CONCRETE;
                level.setBlockAndUpdate(new BlockPos(x,-61,z),block.defaultBlockState());
            }
        });
    }

    /** 保存当前主帧缓冲原图，不在后期生成车辆或灯光。 */
    private static void shot(Minecraft mc,String name){
        Screenshot.grab(shots,name+".png",mc.getMainRenderTarget(),1,msg->{});
    }

    /** 可选实录只截取主驾操作片段。每秒记录测试实例的 OpenAL 文件偏移，方便按实际混音对齐声音。 */
    private static void record(Minecraft mc){
        if(!RECORD||stage!=1||frame<30||frame>=390+DASH_TICKS)return;
        int index=frame-30;
        shot(mc,"frame-%04d".formatted(index));
        if(index%20==0){
            var audio=new java.io.File(mc.gameDirectory,"s7-r3.wav");
            System.out.println("S7 R3 AUDIO "+index+" "+audio.length());
        }
    }

    /** 走改装器拖动入口将左前镜头转到车头，俯视角保持不变，用单开主驾门验证左右和遮挡。 */
    private static void front(Minecraft mc){
        var s=(TuningScreen)mc.screen;
        var e=new MouseButtonEvent(s.width*.25,s.height*.4,new MouseButtonInfo(0,0));
        double scale=Math.min(s.width*.965/TuningScreen.W,s.height*.965/TuningScreen.H);
        check(s.mouseClicked(e,false)&&s.mouseDragged(e,-58*scale/.41,0)&&s.mouseReleased(e),"orbit front");
    }

    /** 用服务端正常开门和入座逻辑准备司机或副驾，客户端保持连接以接收同步。 */
    private static void board(Minecraft mc,int seat,boolean create){
        var server=mc.getSingleplayerServer();
        server.execute(()->{
            var level=server.overworld();
            var p=server.getPlayerList().getPlayers().getFirst();
            if(create){
                p.connection.teleport(.5,-60,-5,0,5);
                var c=new Car(Vehicles.CAR.get(),level);
                c.setPos(.5,-60,.5);
                level.addFreshEntity(c);
                c.toggle(0);
            }else{
                var car=(Car)level.getEntity(vehicle);
                car.board(p,seat);
            }
        });
    }

    /** 保存并正常退出，下一次标题界面稳定后只重开本次测试的世界。 */
    private static void reload(Minecraft mc){
        frame=0;stage++;wait=1;
        mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
    }

    /** 在客户端逐刻驱动独立存档，重进时先检查乘坐关系和实际座位，再点击车门验证服务器能接受输入。 */
    static void tick(Minecraft mc){
        if(wait>0){
            if(++wait>1600)throw new AssertionError("reload timeout "+mc.screen);
            if(mc.screen instanceof TitleScreen&&mc.getOverlay()==null){
                wait=0;
                mc.createWorldOpenFlows().openWorld(WORLD,()->{throw new AssertionError("open "+WORLD);});
            }
            return;
        }
        if(mc.player==null||mc.level==null||frame==0&&mc.screen!=null)return;
        frame++;
        record(mc);
        var car=mc.player.getVehicle() instanceof Car c?c:null;
        if(stage==0){
            switch(frame){
                case 2 -> {PoseChecks.verify();road(mc);}
                case 8 -> board(mc,0,true);
                case 29 -> {mc.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(Vehicles.SPAWN.get()));mc.setScreen(new Garage());vehicle=CarClient.cars.iterator().next().getUUID();}
                case 38 -> {shot(mc,"garage");mc.setScreen(new TuningScreen(CarClient.cars.iterator().next()));}
                case 58 -> {shot(mc,"tuner-left");front(mc);}
                case 78 -> {shot(mc,"tuner-front");mc.setScreen(null);board(mc,0,false);}
                case 104 -> {
                    check(car!=null&&car.seat(0)==mc.player.getId(),"driver before save");
                    KeyMapping.click(Dashboard.LIGHT.getKey());
                    KeyMapping.click(Dashboard.DRIVER.getKey());
                }
                case 115 -> check(car.controls.opening(0)>0&&car.controls.opening(0)<1,"window in transit");
                case 123 -> reload(mc);
            }
            return;
        }
        switch(frame){
            case 25 -> {
                check(car!=null&&car.getUUID().equals(vehicle),"same vehicle after reload");
                System.out.println("S7 R3 seat="+car.seat(0)+","+car.seat(1)+" player="+mc.player.getId()+" deck="+car.cabin.state.car());
                KeyMapping.click(DeckClient.KEY.getKey());
            }
            case 38 -> click(mc,890,180);
            case 54 -> {
                check(car.open(0),"server accepted door click after reload");
                check(car.seat(stage-1)==mc.player.getId()&&car.cabin.state.car()==car.getId(),"seat and deck restored "+stage);
                if(stage==2){
                    check(car.seat(0)<0&&car.controls.opening(1)==.5f,"passenger restored without driver");
                    shot(mc,"passenger-reloaded");
                }
            }
            case 62 -> {
                if(stage==2){mc.stop();return;}
                check(car.controls.beam()==1&&car.controls.opening(0)==1&&car.controls.opening(1)==0,"lamp and window travelled across save");
                shot(mc,"deck-left");
                click(mc,1100,95);
            }
            default -> {if(stage==1&&frame>62)drive(mc,car);}
        }
    }

    /** 第一人称隐藏游戏界面，在同一位置对照实体仪表的亮灭两拍、前照灯背光及回正熄灭。 */
    private static void dashboard(Minecraft mc,Car car,int tick){
        var o=mc.options;
        var c=car.controls;
        switch(tick){
            case 1 -> {o.hideGui=true;KeyMapping.click(Dashboard.LIGHT.getKey());}
            case 16 -> {
                check(c.beam()==0&&c.signal()==0&&o.hideGui,"cluster off, HUD hidden");
                shot(mc,"cluster-off");
                KeyMapping.click(Dashboard.LEFT.getKey());
            }
            case 22 -> {check(c.flash()==1,"cluster left");shot(mc,"cluster-left");}
            case 30 -> {check(c.flash()==0&&c.signal()==1,"cluster between flashes");shot(mc,"cluster-dark");}
            case 38 -> KeyMapping.click(Dashboard.LIGHT.getKey());
            case 47 -> o.keyLeft.setDown(true);
            case 54 -> {check(c.flash()==1&&c.beam()==1,"cluster low and left");shot(mc,"cluster-low-left");}
            case 59 -> o.keyLeft.setDown(false);
            case 73 -> {
                check(c.signal()==0&&c.beam()==1,"cluster cancelled, low remains");
                shot(mc,"cluster-low");
                KeyMapping.click(Dashboard.RIGHT.getKey());
            }
            case 79 -> {check(c.flash()==2,"cluster right");shot(mc,"cluster-right");}
            case 95 -> KeyMapping.click(Dashboard.LIGHT.getKey());
            case 101 -> {check(c.beam()==2,"cluster high");shot(mc,"cluster-high");}
            case 104 -> KeyMapping.click(Dashboard.HAZARD.getKey());
            case 110 -> {check(c.flash()==3&&c.beam()==2,"cluster high and hazard");shot(mc,"cluster-hazard");}
            case 133 -> KeyMapping.click(Dashboard.HAZARD.getKey());
            case DASH_TICKS -> {check(c.signal()==0,"cluster hazard off");o.hideGui=false;}
        }
    }

    /** 真实点击灯窗档位，验证侧窗独立、回正取消、双闪保持、实体仪表、倒车和制动，再切到另一侧座位重登。 */
    private static void drive(Minecraft mc,Car car){
        var o=mc.options;
        var c=car==null?null:car.controls;
        if(frame>DASH_START&&frame<=DASH_START+DASH_TICKS){
            dashboard(mc,car,frame-DASH_START);
            return;
        }
        switch(frame>DASH_START?frame-DASH_TICKS:frame){
            case 72 -> click(mc,1145,168);
            case 78 -> click(mc,859,239);
            case 84 -> click(mc,920,351);
            case 90 -> click(mc,1014,439);
            case 116 -> {
                check(c.signal()==1&&c.beam()==2,"left signal and high beam");
                check(Math.abs(c.opening(0)-.25f)<.001&&c.opening(1)==.5f,"independent glass 25 and 50");
                shot(mc,"lights");
                click(mc,860,93);
            }
            case 124 -> click(mc,1011,419);
            case 142 -> {check(!car.open(0),"panels closed");mc.screen.onClose();o.setCameraType(CameraType.THIRD_PERSON_BACK);}
            case 148 -> o.keyLeft.setDown(true);
            case 150 -> o.keyLeft.setDown(false);
            case 158 -> {check(c.signal()==1,"light steering keeps signal");o.keyRight.setDown(true);}
            case 168 -> o.keyRight.setDown(false);
            case 179 -> {check(c.signal()==1,"opposite correction keeps signal");o.keyLeft.setDown(true);}
            case 191 -> {check(c.signal()==1&&car.steer()<-.52f,"armed left");o.keyLeft.setDown(false);}
            case 204 -> {check(c.signal()==0,"left cancelled on return");KeyMapping.click(Dashboard.RIGHT.getKey());}
            case 209 -> {check(c.signal()==2,"right shortcut");o.keyRight.setDown(true);}
            case 220 -> o.keyRight.setDown(false);
            case 235 -> {check(c.signal()==0,"right cancelled on return");KeyMapping.click(Dashboard.HAZARD.getKey());o.keyLeft.setDown(true);}
            case 245 -> o.keyLeft.setDown(false);
            case 258 -> {check(c.signal()==3,"hazard survives steering");KeyMapping.click(Dashboard.HAZARD.getKey());}
            case 266 -> {
                var rig=VehicleRig.capture(car,1,false);
                check(c.signal()==0&&rig.visible(VehicleRig.TAIL)&&rig.visible(VehicleRig.BRAKE)&&!rig.visible(VehicleRig.CENTER)&&rig.brightness(VehicleRig.BRAKE)<1,"red position lamps");
                shot(mc,"tail");
                KeyMapping.click(Dashboard.LEFT.getKey());
                o.keyJump.setDown(true);
            }
            case 272 -> {
                var rig=VehicleRig.capture(car,1,false);
                check(c.braking()&&rig.visible(VehicleRig.CENTER)&&rig.brightness(VehicleRig.BRAKE)==1,"braking brighter");
                check(rig.visible(VehicleRig.FRONT_L)&&rig.visible(VehicleRig.REPEAT_L)&&rig.visible(VehicleRig.REAR_L)&&!rig.visible(VehicleRig.REAR_R),"three synchronized lamps");
                shot(mc,"brake-left");
                o.keyJump.setDown(false);o.setCameraType(CameraType.THIRD_PERSON_FRONT);
            }
            case 280 -> {check(c.flash()==0&&c.signal()==1,"dark half of flash");shot(mc,"front-high");}
            case 288 -> {shot(mc,"front");KeyMapping.click(Dashboard.LEFT.getKey());KeyMapping.click(Dashboard.LIGHT.getKey());}
            case 300 -> {check(c.signal()==0&&c.beam()==0,"manual cancel and lights off");shot(mc,"front-off");o.setCameraType(CameraType.THIRD_PERSON_BACK);}
            case 312 -> {shot(mc,"road-off");KeyMapping.click(Dashboard.LIGHT.getKey());}
            case 325 -> {shot(mc,"road-low");KeyMapping.click(Dashboard.LIGHT.getKey());}
            case DASH_START -> {shot(mc,"road-high");o.setCameraType(CameraType.FIRST_PERSON);}
            case 347 -> {shot(mc,"cockpit");o.setCameraType(CameraType.THIRD_PERSON_BACK);o.keyDown.setDown(true);}
            case 353 -> {
                KeyMapping.click(Dashboard.PASSENGER.getKey());
                DeckClient.command(Cabin.PANEL,6);
            }
            case 357 -> {
                check(car.speed()<0&&VehicleRig.capture(car,1,false).visible(VehicleRig.REVERSE),"reverse");
                shot(mc,"reverse");o.keyDown.setDown(false);o.keyUp.setDown(true);
            }
            case 359 -> o.keyUp.setDown(false);
            case 368 -> {
                check(!car.open(2)&&c.target(1)==0,"moving window allowed but hood locked");
                o.keyJump.setDown(true);KeyMapping.click(Dashboard.DRIVER.getKey());
                DeckClient.command(Cabin.WINDOW,7);
            }
            case 380 -> {
                o.keyJump.setDown(false);
                check(!car.moving(),"stop");
                DeckClient.command(Cabin.PANEL,5);
                DeckClient.command(Cabin.SIGNAL,4);
                DeckClient.command(Cabin.WINDOW,10);
                DeckClient.command(Cabin.BEAM,-1);
            }
            case 390 -> check(c.signal()==0&&c.target(1)==2&&c.beam()==2,"invalid commands rejected");
            case 399 -> {check(car.open(1)&&c.opening(0)==0,"driver window closed and right door open");o.keyShift.setDown(true);}
            case 406 -> {o.keyShift.setDown(false);check(car==null,"driver left");o.setCameraType(CameraType.FIRST_PERSON);board(mc,1,false);}
            case 428 -> {check(car!=null&&car.seat(1)==mc.player.getId(),"right seat before save");reload(mc);}
        }
    }
}
