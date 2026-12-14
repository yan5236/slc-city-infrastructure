package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.io.File;
import net.minecraft.client.*;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** 集成服内的操作回放，镜头切换使用测试玩家传送，交互经过原版输入事件与实际网络包。 */
public final class DriveFilm {
    static int tick,frame,extra;
    static File dir;
    /** 给本机测试玩家换工具，测试世界以外不会调用。 */
    private static void hand(Minecraft mc,ItemStack stack){
        var server=mc.getSingleplayerServer();
        server.execute(()->server.getPlayerList().getPlayers().getFirst().setItemInHand(InteractionHand.MAIN_HAND,stack));
    }
    /** 将玩家移至指定世界坐标，给常规回放与座舱细节回放提供同一个服务端机位入口。 */
    static void camera(Minecraft mc,double x,double y,double z,float yaw,float pitch){
        var server=mc.getSingleplayerServer();
        server.execute(()->server.getPlayerList().getPlayers().getFirst().connection.teleport(x,y,z,yaw,pitch));
    }
    /** 通过绑定键触发一次原版使用动作并输出选中部位，便于查证误触。 */
    private static void use(Minecraft mc){
        System.out.println("S7 USE "+tick+" "+CarUse.target(mc.player)+" item="+mc.player.getMainHandItem());
        KeyMapping.click(mc.options.keyUse.getKey());
    }
    /** 在真实车库选中跑车并进入世界预览，不能直接生成车辆。 */
    private static void choose(Minecraft mc){
        if(!(mc.screen instanceof Garage g))throw new AssertionError("missing garage "+tick);
        g.click(320,380,false);g.click(1180,720,false);
    }
    /** 创建一格高度的测试路面，驶过后检查车身高度。 */
    private static void road(Minecraft mc){
        var server=mc.getSingleplayerServer();
        server.execute(()->{
            var l=server.overworld();
            for(int z=12;z<290;z++)for(int x=-7;x<=7;x++)
                l.setBlockAndUpdate(new BlockPos(x,-60,z),(x==6||x==-6||x==0&&z%6<3?Blocks.WHITE_CONCRETE:Blocks.GRAY_CONCRETE).defaultBlockState());
        });
    }
    /** 先验证 Esc、切槽取消和再次使用部署，驾驶回放默认逐刻保存帧缓冲，S7_CHECK_ONLY 仅运行断言，S7_DETAIL 追加仪表、转向和停车开门检查。 */
    static void step(Minecraft mc){
        if(mc.player==null||mc.level==null)return;
        var p=mc.player;
        var o=mc.options;
        if(tick==0){
            dir=new File(mc.gameDirectory,"film-"+System.currentTimeMillis());
            dir.mkdirs();
            System.out.println("S7 FILM "+dir);
            o.framerateLimit().set(90);
            o.guiScale().set(2);mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            camera(mc,.5,-60,-6,0,10);
            hand(mc,new net.minecraft.world.item.ItemStack(Vehicles.SPAWN.get()));
            road(mc);
        }
        // 原厂新动力曲线需要更长的加速和刹车窗口，后续镜头继续沿用原来的操作时点。
        if((tick==661&&extra<78)||(tick==713&&extra<130))extra++;
        else tick++;
        if("1".equals(System.getenv("S7_DETAIL")))PoseChecks.frame(mc,tick);
        if(tick>=4&&tick<=1160&&!"1".equals(System.getenv("S7_CHECK_ONLY")))
            Screenshot.grab(dir,String.format("%04d.png",frame++),mc.getMainRenderTarget(),1,msg->{});
        if(tick%20==0){
            System.out.println("S7 SOUND "+tick+" "+new File(mc.gameDirectory,"../../../../.local/s7-game.wav").length());
            System.out.println("S7 STATE "+tick+" screen="+mc.screen+" preview="+(CarClient.preview()!=null)+" at="+p.position()+" riding="+p.isPassenger());
            for(Car c:CarClient.cars)System.out.println("S7 CAR "+c.position()+" speed="+c.speed()+" seats="+c.seat(0)+","+c.seat(1)+" panels="+java.util.Arrays.toString(c.opening));
        }
        switch(tick){
            case 95,145,220 -> {if(mc.screen!=null||CarClient.preview()==null||CarClient.preview().paint()!=0||!CarClient.cars.isEmpty())throw new AssertionError("preview missing");}
            case 108,156 -> {if(CarClient.preview()!=null||mc.screen!=null)throw new AssertionError("failed cancel");}
            case 250 -> {if(CarClient.cars.size()!=1)throw new AssertionError("deployment");}
            case 331,402,482,575 -> {
                Car c=CarClient.cars.iterator().next();
                int panel=tick==331?3:tick==402?2:tick==482?1:0;
                if(c.opening[panel]<.99f)throw new AssertionError("panel "+panel);
            }
            case 514 -> {if(!(p.getVehicle() instanceof Car c)||c.seat(1)!=p.getId()||c.seat(0)!=-1||c.open(1))throw new AssertionError("passenger seat");}
            case 608 -> {if(!(p.getVehicle() instanceof Car c)||c.seat(0)!=p.getId()||c.seat(1)<0||c.open(0))throw new AssertionError("two seats");}
            case 694 -> {if(!(p.getVehicle() instanceof Car c)||c.getY()<-59.1||c.speed()*72<116)throw new AssertionError("step or top speed");}
            case 722 -> {if(((Car)p.getVehicle()).moving())throw new AssertionError("brake");}
            case 755 -> {if(((Car)p.getVehicle()).speed()>=0)throw new AssertionError("reverse");}
            case 830 -> {if(p.isPassenger()||p.getY()>-58.8)throw new AssertionError("dismount");}
            case 960 -> {if(!CarClient.cars.isEmpty())throw new AssertionError("recycle");System.out.println("S7 PASS");}
            case 5 -> FilmSetup.inventory(mc);
            case 42 -> mc.setScreen(null);
            case 531 -> FilmSetup.guest(mc,0);
            case 548 -> FilmSetup.guest(mc,1);
            case 818 -> FilmSetup.guest(mc,2);
            case 55,116,175,236,310,342,382,414,460,492,550,582,938 -> use(mc);
            case 81,132,193 -> choose(mc);
            case 99 -> mc.pauseGame(false);
            case 148 -> p.getInventory().setSelectedSlot(1);
            case 159 -> p.getInventory().setSelectedSlot(0);
            case 254 -> hand(mc,ItemStack.EMPTY);
            case 265 -> camera(mc,5,-60,-5,45,8);
            case 294 -> camera(mc,.5,-60,-5.8,0,13);
            case 365 -> camera(mc,.5,-60,4.6,180,13);
            case 445 -> camera(mc,-3.1,-60,-.8,-90,14);
            case 478 -> camera(mc,-3.1,-60,-.88,-90,15);
            case 507 -> o.setCameraType(CameraType.THIRD_PERSON_FRONT);
            case 521 -> o.keyShift.setDown(true);
            case 527 -> {o.keyShift.setDown(false);o.setCameraType(CameraType.FIRST_PERSON);}
            case 535 -> camera(mc,4.1,-60,-.8,90,14);
            case 569 -> camera(mc,4.1,-60,-.88,90,15);
            case 600 -> {o.keyInventory.setDown(true);KeyMapping.click(o.keyInventory.getKey());KeyMapping.click(o.keyHotbarSlots[3].getKey());}
            case 603 -> {o.keyInventory.setDown(false);if(mc.screen!=null||p.getInventory().getSelectedSlot()!=0)throw new AssertionError("inventory not locked");}
            case 611 -> o.keyUp.setDown(true);
            case 655 -> o.keyShift.setDown(true);
            case 659 -> {o.keyShift.setDown(false);if(!p.isPassenger())throw new AssertionError("moving dismount");}
            case 663 -> o.setCameraType(CameraType.THIRD_PERSON_BACK);
            case 675 -> o.keyRight.setDown(true);
            case 679 -> {o.keyRight.setDown(false);o.keyLeft.setDown(true);}
            case 685 -> o.keyLeft.setDown(false);
            case 695 -> {o.keyUp.setDown(false);o.keyJump.setDown(true);}
            case 725 -> {o.keyJump.setDown(false);o.keyDown.setDown(true);}
            case 760 -> {o.keyDown.setDown(false);o.keyJump.setDown(true);}
            case 775 -> {o.keyJump.setDown(false);o.setCameraType(CameraType.THIRD_PERSON_FRONT);}
            case 801 -> {o.setCameraType(CameraType.FIRST_PERSON);o.keyShift.setDown(true);}
            case 813 -> o.keyShift.setDown(false);
            case 835,900 -> {
                if(!CarClient.cars.isEmpty()){
                    var c=CarClient.cars.iterator().next();
                    Vec3 q=c.position().add(Car.offset(tick==835?-3.2:-2.6,0,tick==835?-3.7:0,c.getYRot()));
                    camera(mc,q.x,q.y,q.z,c.getYRot()+(tick==835?139:90),10);
                }
            }
            case 889 -> hand(mc,new net.minecraft.world.item.ItemStack(Vehicles.REMOVE.get()));
            // 加长直道已超出旧碰撞场的加载距离，先让玩家返回附近，等区块恢复实体跟踪后再布置。
            case 961 -> camera(mc,32,-60,10,60,8);
            case 974 -> {hand(mc,ItemStack.EMPTY);ImpactChecks.setup(mc);}
            case 1000 -> ImpactChecks.board(mc);
            case 1018 -> {o.setCameraType(CameraType.THIRD_PERSON_BACK);o.keyUp.setDown(true);}
            case 1095 -> {o.keyUp.setDown(false);ImpactChecks.verify(mc);}
            case 1110 -> {ImpactChecks.finish();o.setCameraType(CameraType.FIRST_PERSON);}
            case 1140 -> o.keyShift.setDown(true);
            case 1150 -> o.keyShift.setDown(false);
            case 1185 -> mc.stop();
        }
    }
}
