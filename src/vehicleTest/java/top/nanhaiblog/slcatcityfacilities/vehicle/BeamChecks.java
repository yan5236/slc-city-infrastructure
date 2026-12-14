package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.io.File;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** 在独立平坦世界复现侧窗逆光、车身外观和车灯遮挡，固定观察点以便逐像素比较。 */
final class BeamChecks {
    private static int frame;
    private static File shots;
    private static Car car;
    private static ServerPlayer guest;
    private static Cow cow;

    /** 日间先看同一辆车的两扇窗、两块牌托和后翼子板，夜间用远墙和道路接收投影。 */
    private static void setup(ServerLevel level,ServerPlayer viewer){
        level.setDayTime(1000);
        level.setWeatherParameters(12000,0,false,false);
        for(int z=-9;z<42;z++)for(int x=-11;x<=11;x++)
            level.setBlockAndUpdate(new BlockPos(x,-61,z),Blocks.GRAY_CONCRETE.defaultBlockState());
        for(int x=-10;x<=10;x++)for(int y=-60;y<-56;y++)
            level.setBlockAndUpdate(new BlockPos(x,y,19),Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState());
        car=new Car(Vehicles.CAR.get(),level);
        car.snapTo(.5,-60,.5,0,0);
        level.addFreshEntity(car);
        viewer.connection.teleport(.5,-60,6.7,180,14);
    }

    /** 在车灯前依次换入玩家、牛和多种方块，最后把车转九十度，检查影子随车灯改变方向。 */
    private static void scene(ServerLevel level,ServerPlayer viewer,int step){
        var pos=new BlockPos(0,-60,9);
        switch(step){
            case 1 -> setup(level,viewer);
            case 32 -> viewer.connection.teleport(.5,-60,-5.7,0,10);
            case 48 -> viewer.connection.teleport(-4.4,-60,-.55,-90,8);
            case 65 -> car.toggle(0);
            case 81 -> car.board(viewer,0);
            case 115 -> car.controls.request(Cabin.WINDOW,2);
            case 137 -> car.controls.request(Cabin.WINDOW,4);
            case 160 -> car.controls.request(Cabin.WINDOW,0);
            case 197 -> {
                viewer.stopRiding();
                viewer.setGameMode(GameType.SPECTATOR);
                viewer.connection.teleport(.5,-54.8,2,0,34);
                level.setDayTime(17500);
            }
            case 230 -> car.controls.request(Cabin.BEAM,2);
            case 250 -> guest=FilmSetup.player(level,-1.6,9.5);
            case 300 -> {
                level.removePlayerImmediately(guest,Entity.RemovalReason.DISCARDED);
                cow=new Cow(EntityType.COW,level);
                cow.setNoAi(true);
                cow.snapTo(.5,-60,9.5,90,0);
                level.addFreshEntity(cow);
            }
            case 320 -> {
                cow.discard();
                level.setBlockAndUpdate(pos,Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(pos.above(),Blocks.STONE.defaultBlockState());
            }
            case 340 -> {
                level.removeBlock(pos.above(),false);
                level.setBlockAndUpdate(pos,Blocks.STONE_SLAB.defaultBlockState());
            }
            case 360 -> level.setBlockAndUpdate(pos,Blocks.OAK_FENCE.defaultBlockState());
            case 380 -> {
                level.removeBlock(pos,false);
                for(int x=-6;x<=6;x++)for(int y=-60;y<-57;y++)
                    level.setBlockAndUpdate(new BlockPos(x,y,8),Blocks.STONE.defaultBlockState());
            }
            case 400 -> {
                for(int x=-6;x<=6;x++)for(int y=-60;y<-57;y++)
                    level.removeBlock(new BlockPos(x,y,8),false);
            }
            case 420 -> car.controls.request(Cabin.BEAM,1);
            case 440 -> level.setBlockAndUpdate(pos,Blocks.STONE.defaultBlockState());
            case 460 -> level.setBlockAndUpdate(pos,Blocks.GLASS.defaultBlockState());
            case 480 -> {
                for(int x=-6;x<=6;x++)for(int z=6;z<18;z++)
                    level.setBlockAndUpdate(new BlockPos(x,-60,z),Blocks.STONE_SLAB.defaultBlockState());
            }
            case 500 -> {
                for(int x=-6;x<=6;x++)for(int z=6;z<18;z++)level.removeBlock(new BlockPos(x,-60,z),false);
                car.snapTo(-8.5,-60,9.5,-90,0);
                car.controls.request(Cabin.BEAM,2);
            }
            case 520 -> level.setBlockAndUpdate(pos,Blocks.STONE.defaultBlockState());
        }
        if(step>=264&&step<296)guest.setPos(-1.6+(step-263)*.13,-60,9.5);
    }

    /** 只截取游戏主帧缓冲，记录关窗终点、行人横穿前后和方块替换后的稳定帧。 */
    static void tick(Minecraft mc){
        if(mc.player==null||mc.level==null||mc.screen!=null)return;
        int step=++frame;
        if(step==1){
            mc.options.hideGui=true;
            mc.options.fov().set(70);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.framerateLimit().set(100);
            shots=new File(mc.gameDirectory,"beam-"+R3Checks.WORLD);
            if(!shots.mkdirs())throw new AssertionError("beam folder");
            System.out.println("S7 BEAM IMAGES "+shots);
        }
        if(step==100||step==108||step==116){
            mc.player.setYRot(step==108?90:-90);
            mc.player.setXRot(-4);
        }
        if(step==104||step==112||step==194){
            if(!(mc.player.getVehicle() instanceof Car c)||c.controls.opening(0)!=0||c.controls.opening(1)!=0||c.open(0))
                throw new AssertionError("closed windows "+step);
        }
        String image=switch(step){
            case 31 -> "front"; case 47 -> "rear"; case 64 -> "side";
            case 107 -> "left"; case 114 -> "right"; case 136 -> "half"; case 159 -> "open"; case 194 -> "closed";
            case 229 -> "dark"; case 249 -> "clear"; case 263 -> "enter"; case 283 -> "cross"; case 299 -> "leave";
            case 319 -> "cow"; case 339 -> "column"; case 359 -> "slab"; case 379 -> "fence";
            case 399 -> "wall"; case 419 -> "restored"; case 439 -> "low"; case 459 -> "low-block"; case 479 -> "glass";
            case 499 -> "paving"; case 519 -> "turned"; case 539 -> "turned-block";
            default -> null;
        };
        if(image!=null)Screenshot.grab(shots,image+".png",mc.getMainRenderTarget(),1,msg->{});
        if(step==551){System.out.println("S7 BEAM END");mc.stop();return;}
        var server=mc.getSingleplayerServer();
        server.execute(()->scene(server.overworld(),server.getPlayerList().getPlayers().getFirst(),step));
    }
}
