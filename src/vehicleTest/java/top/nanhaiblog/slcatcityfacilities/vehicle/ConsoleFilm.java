package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import net.minecraft.client.*;
import net.minecraft.client.input.*;
import net.minecraft.sounds.Musics;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;

/** 双客户端回放通过原版映射和 Screen 的鼠标入口操作。每帧来自各自的主帧缓冲，不注入界面内容。 */
@EventBusSubscriber(modid=Vehicles.ID,value=Dist.CLIENT)
public final class ConsoleFilm {
    private static final boolean GUEST=Boolean.getBoolean("parkingNetworkObserver");
    private static int tick;
    private static boolean init;
    private static volatile com.mojang.blaze3d.audio.Channel background;
    private static com.mojang.blaze3d.audio.Channel original;
    private static float musicVolume;

    /** 记录由原版音乐管理器实际启用的流式通道，排除车机唱片声和引擎。 */
    @SubscribeEvent public static void music(PlayStreamingSourceEvent event){
        if(Boolean.getBoolean("s7.console")&&event.getSound().getSource()==SoundSource.MUSIC){
            background=event.getChannel();
            System.out.println("S7 BGM "+event.getSound().getSound().getPath());
        }
    }

    /** 用原版创造模式配乐检查同一通道的播放、暂停和续播，并确认音量选项从未被改写。 */
    private static void verifyMusic(Minecraft mc){
        if(tick==40){
            musicVolume=mc.options.getSoundSourceVolume(SoundSource.MUSIC);
            mc.getMusicManager().stopPlaying();
            mc.getMusicManager().startPlaying(Musics.CREATIVE);
        }
        if(tick==292)original=background;
        switch(tick){
            case 292,370,399,470,525,550,615,725,748,790,840 -> {
                boolean expected=tick==292||tick==470||tick==748||tick==840;
                check(original!=null&&original==background&&!original.stopped()&&original.playing()==expected
                    &&musicVolume>0&&mc.options.getSoundSourceVolume(SoundSource.MUSIC)==musicVolume,
                    "vanilla same channel "+(expected?"playing":"paused")+" volume="+musicVolume);
            }
        }
    }

    /** 将画布按钮坐标换算为 GUI 逻辑像素，经过真实点击、释放和命中检查。 */
    private static void click(Minecraft mc,int x,int y){
        if(!(mc.screen instanceof DeckScreen d))throw new AssertionError("missing screen "+tick);
        double scale=Math.min(d.width*.926/1280,d.height*.89/600);
        var event=new MouseButtonEvent(d.width*.5+(x-640)*scale,d.height*.5+(y-300)*scale,new MouseButtonInfo(0,0));
        check(d.mouseClicked(event,false),"click "+x+" "+y);
        d.mouseReleased(event);
    }

    /** 失败直接终止测试并记录座位和帧号，避免生成假阳性证据。 */
    private static void check(boolean ok,String label){
        if(!ok)throw new AssertionError("S7 "+GUEST+" "+tick+" "+label);
        System.out.println("S7 CHECK "+tick+" "+label);
    }

    /** 用当前绑定键打开或收起本机界面，收起时经 Screen 的按键入口。 */
    private static void toggle(Minecraft mc){
        if(mc.screen instanceof DeckScreen d)d.keyPressed(new KeyEvent(DeckClient.KEY.getKey().getValue(),0,0));
        else KeyMapping.click(DeckClient.KEY.getKey());
    }

    /** 模拟玩家把三个样本及歌词复制到由实际添加按钮创建的目录，验证无需重开界面。 */
    private static void importSongs(Minecraft mc){
        var root=mc.gameDirectory.toPath();
        var dir=root.resolve("Vehicle-Music");
        check(Files.isDirectory(dir)&&MusicLibrary.songs.isEmpty(),"add created empty directory");
        try(var files=Files.list(root.resolve("demo"))){
            for(var file:files.toList())Files.copy(file,dir.resolve(file.getFileName()));
        }catch(IOException e){throw new AssertionError(e);}
    }

    /** 驾驶员展示首页、开尾厢、应用动画、选歌、进度跳转和行驶时的服务端锁止。 */
    private static void drive(Minecraft mc,Car c){
        switch(tick){
            case 50,386,460,563 -> toggle(mc);
            case 95 -> click(mc,1120,309);
            case 117 -> check(c.open(3)&&c.opening[3]>.99f,"trunk open");
            case 155 -> check(!c.open(3)&&c.open(1),"guest panels");
            case 164 -> click(mc,1005,425);
            case 195 -> click(mc,1209,550);
            case 230 -> click(mc,640,250);
            case 247 -> click(mc,1131,106);
            case 270 -> importSongs(mc);
            case 319 -> {check(MusicLibrary.songs.size()==3,"library rescanned");click(mc,773,117);}
            case 372 -> check(c.cabin.state.playing()&&!DeckClient.lyrics.isEmpty(),"driver MP3 + LRC");
            case 483 -> check(!c.cabin.state.playing(),"passenger paused");
            case 495 -> click(mc,809,436);
            case 530 -> click(mc,772,348);
            case 556 -> click(mc,83,552);
            case 578 -> mc.options.keyUp.setDown(true);
            case 610 -> {
                check(c.moving(),"moving");
                DeckClient.command(Cabin.PANEL,7);
            }
            case 624 -> {
                check(!c.open(3),"server rejected moving trunk");
                mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(true);
            }
            case 654 -> {mc.options.keyJump.setDown(false);toggle(mc);}
            case 666 -> click(mc,217,545);
            case 694,750 -> click(mc,947,433);
            case 726 -> check(c.cabin.state.title().startsWith("Lumen")&&c.cabin.state.playing(),"OGG played");
            case 748 -> check(!c.cabin.state.playing()&&c.cabin.state.start()==c.cabin.state.blocks(),"natural end");
            case 793 -> check(c.cabin.state.title().startsWith("Sol")&&c.cabin.state.playing(),"WAV played");
            case 810 -> {toggle(mc);mc.options.keyShift.setDown(true);}
            case 817 -> mc.options.keyShift.setDown(false);
        }
    }

    /** 空曲库的副驾检查实际收到的音频、歌词和车门，并从自己的屏幕反向控制车辆及音乐。 */
    private static void watch(Minecraft mc,Car c){
        switch(tick){
            case 110,180,405,590,651 -> toggle(mc);
            case 122 -> {check(c.open(3),"driver opened trunk");click(mc,1000,423);}
            case 136 -> click(mc,1112,189);
            case 215 -> check(c.cabin.state.page()==Cabin.APPS,"apps synced");
            case 376 -> check(DeckClient.delivered>=12&&c.cabin.state.playing()&&!DeckClient.lyrics.isEmpty(),"received MP3 + LRC");
            case 430 -> check(MusicLibrary.songs.isEmpty(),"empty passenger library");
            case 450 -> click(mc,811,434);
            case 476 -> check(!c.cabin.state.playing(),"paused");
            case 550 -> check(c.cabin.state.position(c.level().getGameTime())>=130,"seek synced");
            case 736 -> check(c.cabin.state.title().startsWith("Lumen")&&DeckClient.lyrics.isEmpty(),"OGG synced without lyrics");
            case 792 -> check(c.cabin.state.title().startsWith("Sol"),"WAV synced");
            case 837 -> check(c.cabin.state.owner()==-1,"leave stops audio");
        }
    }

    /** 两个真实连接各自提交操作，验证驾驶员快捷键、副驾中控、共享页面、两窗和灯光均可双向改变。 */
    private static void controls(Minecraft mc){
        var car=DeckClient.car;
        if(tick==12&&!GUEST){
            KeyMapping.click(Dashboard.LIGHT.getKey());
            KeyMapping.click(Dashboard.HAZARD.getKey());
        }
        if(tick==25&&GUEST)toggle(mc);
        if(tick==46){
            check(car.controls.signal()==3&&car.controls.beam()==1,"driver hazard + low");
            if(GUEST)click(mc,1100,94);
        }
        if(tick==66&&GUEST)click(mc,1145,168);
        if(tick==74&&GUEST)click(mc,1195,349);
        if(tick==82&&GUEST)click(mc,1107,441);
        if(tick==125){
            check(car.cabin.state.page()==Cabin.LIGHTS&&car.controls.beam()==2,"guest lights page + high");
            check(car.controls.opening(0)==1&&Math.abs(car.controls.opening(1)-.75f)<.001,"guest windows 100/75");
            check((mc.screen instanceof DeckScreen)==GUEST,"independent screens");
            Screenshot.grab(mc.gameDirectory,"controls.png",mc.getMainRenderTarget(),1,msg->{});
        }
        if(tick==141&&!GUEST){
            KeyMapping.click(Dashboard.LEFT.getKey());
            KeyMapping.click(Dashboard.DRIVER.getKey());
        }
        if(tick==192){
            check(car.controls.signal()==1&&car.controls.opening(0)==0&&car.controls.target(1)==3,"driver left signal + left glass");
            System.out.println("S7 CONTROLS PASS guest="+GUEST);
        }
        if(tick==210)mc.stop();
    }

    /** 优立专服测试从底栏选择曲库，右后排零曲库接收音频与歌词，换到中座后从底栏暂停并控制车窗。 */
    private static void family(Minecraft mc){
        var c=DeckClient.car;
        int id=mc.player.getId();
        if(tick==15)check(c!=null&&c.spec().id().equals("youli_s12")&&c.seat(GUEST?4:0)==id,"initial seat");
        if(tick==26&&!GUEST)toggle(mc);
        if(tick==55&&!GUEST)click(mc,659,549);
        if(tick==87&&!GUEST){
            check(MusicLibrary.songs.size()==3,"shared folder scanned");
            click(mc,698,116);
        }
        if(tick==149){
            check(c.cabin.state.playing()&&!DeckClient.lyrics.isEmpty(),"MP3 lyrics");
            if(GUEST){
                check(MusicLibrary.songs.isEmpty()&&DeckClient.delivered>=12,"empty library received audio");
                DeckClient.command(Cabin.SEAT,3);
            }
        }
        if(tick==180){
            check(c.seat(4)<0&&c.seat(3)>=0&&c.cabin.state.playing(),"switch during song");
            if(GUEST){
                check(c.seat(3)==id&&DeckClient.delivered>=24,"rear center playback");
                toggle(mc);
            }
        }
        if(tick==210)Screenshot.grab(mc.gameDirectory,"playing.png",mc.getMainRenderTarget(),1,msg->{});
        if(tick==225&&GUEST)click(mc,1170,550);
        if(tick==246&&GUEST)click(mc,321,548);
        if(tick==266&&GUEST)click(mc,1201,460);
        if(tick==320){
            check(!c.cabin.state.playing()&&c.controls.opening(3)==1,"rear paused and opened window");
            System.out.println("S12 DUO PASS guest="+GUEST);
        }
        if(tick==333)mc.stop();
    }

    /** 调整测试窗口和镜头，灯窗检查单独运行；音乐模式核对原版音源并记录 OpenAL 时间戳。 */
    @SubscribeEvent public static void frame(ClientTickEvent.Post event){
        if(!Boolean.getBoolean("s7.console"))return;
        var mc=Minecraft.getInstance();
        var o=mc.options;
        if(!init){
            init=true;o.pauseOnLostFocus=false;o.enableVsync().set(false);o.guiScale().set(2);
            o.framerateLimit().set(60);o.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
            o.renderDistance().set(5);o.simulationDistance().set(5);o.fov().set(42);
            o.hideGui=true;
            GLFW.glfwSetWindowSize(mc.getWindow().handle(),1280,720);
        }
        if(mc.player==null||mc.level==null)return;
        if(tick==0&&(DeckClient.car==null||mc.screen!=null))return;
        tick++;
        if(Boolean.getBoolean("vehicle.duo")){family(mc);return;}
        if(Boolean.getBoolean("s7.controls")){controls(mc);return;}
        verifyMusic(mc);
        var p=mc.player;
        if(tick<580||tick>650){
            p.setYRot(GUEST?-34:34);p.yRotO=p.getYRot();p.setXRot(29);p.xRotO=29;
        }else{p.setYRot(0);p.yRotO=0;p.setXRot(10);p.xRotO=10;}
        if(tick>=6&&tick<=845)
            Screenshot.grab(mc.gameDirectory,"%04d.png".formatted(tick),mc.getMainRenderTarget(),1,msg->{});
        Car car=DeckClient.car;
        if(tick%10==0){
            long bytes=new File(mc.gameDirectory,"sound.wav").length();
            System.out.println("S7 FRAME "+tick+" "+bytes+" "+System.currentTimeMillis()+" packets="+DeckClient.delivered
                +" page="+(car==null?-1:car.cabin.state.page())+" pos="+(car==null?-1:car.cabin.state.position(mc.level.getGameTime())));
        }
        if(GUEST)watch(mc,car);else drive(mc,car);
        if(tick==865){System.out.println("S7 FILM PASS guest="+GUEST);mc.stop();}
    }
}
