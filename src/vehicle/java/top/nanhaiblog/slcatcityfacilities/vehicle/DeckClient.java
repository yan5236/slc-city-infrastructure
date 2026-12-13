package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.nio.ByteBuffer;
import java.util.*;
import java.util.concurrent.*;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.*;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.client.sounds.*;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.lwjgl.glfw.GLFW;

/** 客户端仅维护当前座位的音频和页面，收起交互界面后仍刷新车内屏幕。 */
@EventBusSubscriber(modid=Vehicles.ID,value=Dist.CLIENT)
public final class DeckClient {
    static final KeyMapping KEY=new KeyMapping("key.slcatcityfacilities.cockpit",GLFW.GLFW_KEY_C,KeyMapping.Category.GAMEPLAY);
    static Car car;
    static NavigableMap<Integer,String> lyrics=new TreeMap<>();
    static float volume=.65f;
    private static final Map<Integer,byte[]> received=new ConcurrentHashMap<>();
    private static MusicLibrary.Track local,pending;
    private static Speaker speaker;
    private static SoundInstance heldMusic;
    private static int sent,peer=-1;
    private static long syncAt;
    static int delivered;

    /** 原版选曲前核对本机座位与共享播放状态。换曲、定位和缓冲仍视为播放，避免背景音乐短暂穿插。 */
    public static boolean holdMusic(SoundInstance current){
        var player=Minecraft.getInstance().player;
        boolean playing=car!=null&&player!=null&&player.isAlive()&&player.getVehicle()==car
            &&!car.isRemoved()&&car.cabin.state.playing();
        heldMusic=playing?current:null;
        return playing;
    }

    /** 返回本刻由原版音乐管理器持有、车机需要暂停的那首配乐，空值表示没有待暂停的音源。 */
    public static SoundInstance heldMusic(){return heldMusic;}

    /** 在控制设置内注册车机、方向灯、主灯和电窗快捷键。 */
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent event){event.register(KEY);Dashboard.register(event);}

    /** 在物理客户端注册两个下行通道，专服无需加载声音与图形类。 */
    @SubscribeEvent public static void handlers(RegisterClientPayloadHandlersEvent event){
        event.register(Cabin.State.TYPE,(state,context)->update(state));
        event.register(Cabin.Audio.TYPE,(packet,context)->receive(packet));
    }

    /** 乘员发送当前车号和操作；只有本机明确选中的曲目使用独立的选歌请求。 */
    static void command(int action,int value){
        if(car!=null)ClientPacketDistributor.sendToServer(new Cabin.Request(car.getId(),action,value,car.cabin.state.token(),"",""));
    }

    /** 保留现有播放到服务端确认换曲，防止选歌与暂停乱序时误用上首歌。 */
    static void select(MusicLibrary.Track track){
        pending=track;
        String label=track.song().artist()+" - "+track.song().title();
        ClientPacketDistributor.sendToServer(new Cabin.Request(car.getId(),Cabin.SELECT,track.blocks().size(),
            track.token(),label.substring(0,Math.min(label.length(),96)),track.lrc()));
    }

    /** 上下首只访问本机歌单；无歌时带到添加入口，远端无权翻阅共享者的目录。 */
    static void skip(int delta){
        var songs=MusicLibrary.songs;
        if(songs.isEmpty()){command(Cabin.PAGE,Cabin.LIBRARY);return;}
        int i=local==null?-1:songs.indexOf(local.song());
        MusicLibrary.play(songs.get(i<0?0:Math.floorMod(i+delta,songs.size())));
    }

    /** 处理换曲、暂停及拖动定位；单纯翻页不会中断音乐和预缓冲。 */
    private static void update(Cabin.State state){
        var mc=Minecraft.getInstance();
        if(car==null||car.getId()!=state.car()||mc.player==null||mc.player.getVehicle()!=car)return;
        var old=car.cabin.state;
        if(state.revision()!=old.revision()||state.token()!=old.token()){
            silence();
            if(state.owner()!=mc.player.getId())local=null;
            else if(pending!=null&&state.token()==pending.token()){
                local=pending;pending=null;
            }
            if(local!=null&&state.token()!=local.token())local=null;
            if(state.token()!=old.token())lyrics=MusicLibrary.parse(state.lyrics());
        }
        car.cabin.state=state;
    }

    /** 接收窗口只覆盖正在听的车和播放版本，每个块位置仅保留一份。 */
    private static void receive(Cabin.Audio audio){
        if(car==null||car.getId()!=audio.car()||audio.bytes().length!=Cabin.BLOCK_BYTES)return;
        var s=car.cabin.state;
        int pos=s.position(car.level().getGameTime());
        if(!s.playing()||s.revision()!=audio.revision()||audio.index()<pos-3||audio.index()>pos+22)return;
        received.put(audio.index(),audio.bytes());
        delivered++;
    }

    /** 取得最近一个音频块的五段振幅，用于界面播放指示。 */
    static int levels(){return speaker==null||volume==0?0:speaker.levels;}

    /** 停止游戏声音通道并清理旧缓冲，令音频线程下次读取时立即停止。 */
    private static void silence(){
        if(speaker!=null){speaker.close();Minecraft.getInstance().getSoundManager().stop(speaker);}
        speaker=null;received.clear();sent=-1;peer=-1;
    }

    /** 换车或断线立即清理音乐和目录选择，等待座位同步到达后再请求完整状态。 */
    private static void switchSeat(Minecraft mc,Car next){
        if(mc.screen instanceof DeckScreen)mc.setScreen(null);
        silence();MusicLibrary.cancel();
        if(car!=null)car.cabin.clearView();
        car=next;local=null;pending=null;lyrics.clear();syncAt=0;delivered=0;
        DeckTexture.reset();
    }

    /** 在更新本机座位后消费灯窗和车机键，同步两人共享状态，展开界面只影响自己。 */
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        var p=mc.player;
        Car next=p!=null&&p.isAlive()&&p.getVehicle() instanceof Car c&&!c.isRemoved()?c:null;
        if(next!=car)switchSeat(mc,next);
        Dashboard.tick(mc,car);
        while(KEY.consumeClick())if(car!=null&&mc.screen==null)mc.setScreen(new DeckScreen());
        if(car==null)return;
        long now=car.level().getGameTime();
        var s=car.cabin.state;
        if(s.car()!=car.getId()&&now>=syncAt){
            command(Cabin.SYNC,0);syncAt=now+10;
        }
        if(mc.screen instanceof DeckScreen)MusicLibrary.scan();
        if(!s.playing())return;
        int pos=s.position(now);
        if(pos>=s.blocks())return;
        int other=car.seat(car.seat(0)==p.getId()?1:0);
        if(local!=null&&s.owner()==p.getId()&&local.token()==s.token()&&other>=0){
            if(peer!=other){peer=other;sent=pos;}
            sent=Math.max(sent,pos);
            int end=Math.min(Math.min(s.blocks(),local.blocks().size()),pos+14);
            for(int i=0;i<4&&sent<end;i++,sent++)
                ClientPacketDistributor.sendToServer(new Cabin.Audio(car.getId(),s.revision(),sent,local.blocks().get(sent)));
        }else peer=-1;
        received.keySet().removeIf(i->i<pos-4);
        if(now<s.at())return;
        if(speaker!=null&&(!mc.getSoundManager().isActive(speaker)||Math.abs(speaker.cursor-pos-4)>6)){
            mc.getSoundManager().stop(speaker);speaker=null;
        }
        if(speaker==null&&(local!=null||received.containsKey(pos))&&volume>0){
            speaker=new Speaker(pos,s.blocks(),local);
            mc.getSoundManager().play(speaker);
        }
    }

    /** 使用游戏自身的唱片音量、暂停和输出设备。短块保持低延迟，音频线程从不等待网络或磁盘。 */
    private static final class Speaker extends AbstractTickableSoundInstance implements AudioStream {
        private static final AudioFormat FORMAT=new AudioFormat(CabinCodec.RATE,16,2,true,false);
        private final MusicLibrary.Track track;
        private final int count;
        private volatile int cursor;
        private volatile int levels;
        private volatile boolean closed;
        /** 从公共时钟所在块开始，唱片声相对听者居中，不向车外广播。 */
        Speaker(int pos,int blocks,MusicLibrary.Track audio){
            super(CarAudio.sound("music"),SoundSource.RECORDS,SoundInstance.createUnseededRandom());
            relative=true;attenuation=Attenuation.NONE;cursor=pos;count=blocks;track=audio;
            volume=DeckClient.volume;
        }
        /** 仅本机音量受控，静音不会影响另一位乘员。 */
        public void tick(){volume=DeckClient.volume;if(closed||speaker!=this||volume==0)stop();}
        /** 将模组提供的内存流交给游戏混音器，跳过资源包默认音频读取。 */
        public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers,Sound sound,boolean looping){
            return CompletableFuture.completedFuture(this);
        }
        /** 返回固定的立体声 16 位小端采样格式。 */
        public AudioFormat getFormat(){return FORMAT;}
        /** 读取一个独立压缩块，丢失时补等长静音；稀疏采样五段振幅，打包后交给渲染线程。 */
        public ByteBuffer read(int size){
            int i=cursor++;
            if(closed||i>=count)return ByteBuffer.allocateDirect(0);
            byte[] bytes=track==null?received.get(i):i<track.blocks().size()?track.blocks().get(i):null;
            ByteBuffer samples=CabinCodec.pcm(bytes);
            int packed=0;
            for(int k=0;k<5;k++){
                int sum=0;
                for(int j=0;j<2560;j+=32)sum+=Math.abs((int)samples.getShort(k*2560+j));
                packed=(packed<<5)|Math.min(26,sum/19000);
            }
            levels=packed;
            return samples;
        }
        /** 游戏重载音源或音轨停止后令旧流失效。 */
        public void close(){closed=true;}
    }
}
