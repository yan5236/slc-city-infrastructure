package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.network.*;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** 每辆车独立的座舱会话。只向当前乘员发送状态，歌曲、播放位置和页面均不写存档。 */
final class Cabin {
    static final int HOME=0, MUSIC=1, LIBRARY=2, APPS=3, LIGHTS=4;
    static final int PAGE=0, PANEL=1, SELECT=2, PAUSE=3, SEEK=4, SYNC=5, CLOSE_ALL=6;
    static final int SIGNAL=7, BEAM=8, WINDOW=9, SEAT=10;
    static final int MAX_BLOCKS=12000, BLOCK_BYTES=3208, MAX_LRC=8000;
    private static final State EMPTY=new State(-1,HOME,-1,0,0,0,0,false,0,"","");
    State state=EMPTY;
    private int lastBlock=-1;
    private final long[][] lastInput=new long[5][9];

    /** 本机离座时抹去乘车快照，再次乘坐必须重新获取服务端数据。 */
    void clearView(){state=EMPTY;}

    /** 仅选歌请求带文本，禁止使用网络输入作为本机文件路径。 */
    record Request(int car,int action,int value,long token,String title,String lyrics) implements CustomPacketPayload {
        static final Type<Request> TYPE=new Type<>(Identifier.fromNamespaceAndPath(Vehicles.ID,"cabin_input"));
        /** 返回服务端控制请求的通道。 */
        public Type<Request> type(){return TYPE;}
        /** 写入定长操作信息，限制玩家可提交的曲名和歌词长度。 */
        private static void write(FriendlyByteBuf b,Request r){
            b.writeInt(r.car);b.writeByte(r.action);b.writeInt(r.value);b.writeLong(r.token);
            if(r.action==SELECT){b.writeUtf(r.title,96);b.writeUtf(r.lyrics,MAX_LRC);}
        }
        /** 只为选歌读取附加信息，过长文本由缓冲区拒绝。 */
        private static Request read(FriendlyByteBuf b){
            int id=b.readInt(),a=b.readUnsignedByte(),v=b.readInt();
            long token=b.readLong();
            return new Request(id,a,v,token,a==SELECT?b.readUtf(96):"",a==SELECT?b.readUtf(MAX_LRC):"");
        }
    }

    /** 以世界刻为共同时间基准，每块 100 毫秒。修订号用于丢弃跳转前在途的声音。 */
    record State(int car,int page,int owner,long token,int blocks,int start,long at,boolean playing,
                 int revision,String title,String lyrics) implements CustomPacketPayload {
        static final Type<State> TYPE=new Type<>(Identifier.fromNamespaceAndPath(Vehicles.ID,"cabin_state"));
        /** 乘员状态只允许从服务端下发。 */
        public Type<State> type(){return TYPE;}
        /** 计算当前块序号，播放预缓冲期间、暂停和结束时均保持定值。 */
        int position(long now){return (int)Math.min(blocks,start+(playing?Math.max(0,now-at)/2:0));}
        /** 编码当前快照，新乘员无需获取整首歌曲即可跟上播放。 */
        private static void write(FriendlyByteBuf b,State s){
            b.writeInt(s.car);b.writeByte(s.page);b.writeInt(s.owner);b.writeLong(s.token);
            b.writeInt(s.blocks);b.writeInt(s.start);b.writeLong(s.at);b.writeBoolean(s.playing);
            b.writeInt(s.revision);b.writeUtf(s.title,96);b.writeUtf(s.lyrics,MAX_LRC);
        }
        /** 读取含灯窗页的页面编号，将时长与起始位置限制在可播放区间。 */
        private static State read(FriendlyByteBuf b){
            int id=b.readInt(),page=Math.min(LIGHTS,b.readUnsignedByte()),owner=b.readInt();
            long token=b.readLong();
            int count=Math.clamp(b.readInt(),0,MAX_BLOCKS);
            return new State(id,page,owner,token,count,Math.clamp(b.readInt(),0,count),b.readLong(),
                b.readBoolean(),b.readInt(),b.readUtf(96),b.readUtf(MAX_LRC));
        }
    }

    /** 仅传固定尺寸的双声道采样块，接收方不解析来自其他玩家的媒体文件。 */
    record Audio(int car,int revision,int index,byte[] bytes) implements CustomPacketPayload {
        static final Type<Audio> TYPE=new Type<>(Identifier.fromNamespaceAndPath(Vehicles.ID,"cabin_audio"));
        /** 音频双向复用同一协议，服务端负责检查来源与目标。 */
        public Type<Audio> type(){return TYPE;}
        /** 为每块添加车辆、播放版本与绝对索引。 */
        private static void write(FriendlyByteBuf b,Audio a){
            b.writeInt(a.car);b.writeInt(a.revision);b.writeInt(a.index);b.writeByteArray(a.bytes);
        }
        /** 严格限制分配大小，短包在接收处直接忽略。 */
        private static Audio read(FriendlyByteBuf b){
            return new Audio(b.readInt(),b.readInt(),b.readInt(),b.readByteArray(BLOCK_BYTES));
        }
    }

    /** 在公共端声明收发方向，音频和页面的客户端处理器由客户端事件单独绑定。 */
    static void register(PayloadRegistrar registrar){
        registrar.playToServer(Request.TYPE,StreamCodec.of(Request::write,Request::read),
            (r,ctx)->{if(ctx.player() instanceof ServerPlayer player&&seated(player,r.car) instanceof Car c)c.cabin.act(c,player,r);});
        registrar.playToClient(State.TYPE,StreamCodec.of(State::write,State::read));
        registrar.playBidirectional(Audio.TYPE,StreamCodec.of(Audio::write,Audio::read),
            (a,ctx)->{if(ctx.player() instanceof ServerPlayer player&&seated(player,a.car) instanceof Car c)c.cabin.forward(c,player,a);});
    }

    /** 服务端仅接受活着、实际骑乘并已分配本车座位的玩家，防止换车后旧请求作用到新车。 */
    private static net.minecraft.world.entity.Entity seated(ServerPlayer player,int id){
        if(!player.isAlive()||player.isSpectator()||!(player.getVehicle() instanceof Car c)||!c.isAlive()||c.getId()!=id)return null;
        return c.seatOf(player.getId())>=0?c:null;
    }

    /** 车门和盖板限停车操作，灯窗行驶中可用。同步、主灯、转向、两侧车窗分别限流，避免重登同步吞掉首次点击。 */
    private void act(Car c,ServerPlayer player,Request r){
        int seat=c.seatOf(player.getId());
        long now=c.level().getGameTime();
        int channel=switch(r.action){
            case SIGNAL -> 1;
            case BEAM -> 2;
            case WINDOW -> 3+Math.clamp(r.value/5,0,3);
            case SYNC -> 7;
            case SEAT -> 8;
            default -> 0;
        };
        if(lastInput[seat][channel]==now+1)return;
        lastInput[seat][channel]=now+1;
        State s=state;
        int pos=s.position(now);
        switch(r.action){
            case SEAT -> {c.switchSeat(player,r.value);return;}
            case SYNC -> {PacketDistributor.sendToPlayer(player,snapshot(c));return;}
            case SIGNAL,BEAM,WINDOW -> {c.controls.request(r.action,r.value);return;}
            case PAGE -> {
                if(r.value<HOME||r.value>LIGHTS||s.page==r.value)return;
                state=new State(c.getId(),r.value,s.owner,s.token,s.blocks,s.start,s.at,s.playing,s.revision,s.title,s.lyrics);
            }
            case PANEL,CLOSE_ALL -> {
                if(c.moving()||r.value<0||r.value>=2*c.spec().panels())return;
                for(int i=0;i<c.spec().panels();i++){
                    if(r.action==PANEL&&i!=r.value%c.spec().panels())continue;
                    boolean target=r.action==PANEL&&r.value>=c.spec().panels();
                    if(c.open(i)!=target)c.toggle(i);
                }
                return;
            }
            case SELECT -> {
                if(r.value<=0||r.value>MAX_BLOCKS||r.title.isBlank()||r.token==0)return;
                state=new State(c.getId(),MUSIC,player.getId(),r.token,r.value,0,now+16,true,s.revision+1,
                    r.title.replaceAll("\\p{Cntrl}",""),r.lyrics);
            }
            case PAUSE,SEEK -> {
                if(s.blocks==0||s.token!=r.token)return;
                boolean play=r.action==PAUSE?!s.playing:s.playing;
                if(r.action==SEEK)pos=Math.clamp(r.value,0,s.blocks-1);
                else if(pos>=s.blocks)pos=0;
                state=new State(c.getId(),s.page,s.owner,s.token,s.blocks,pos,now+16,play,s.revision+1,s.title,s.lyrics);
            }
            default -> {return;}
        }
        if(s.revision!=state.revision)lastBlock=-1;
        publish(c);
    }

    /** 仅允许点歌者在小幅预缓冲窗口中按序上传，没有其他乘员时不向任何连接转发。 */
    private void forward(Car c,ServerPlayer from,Audio a){
        State s=state;
        int pos=s.position(c.level().getGameTime());
        if(!s.playing||from.getId()!=s.owner||a.revision!=s.revision||a.bytes.length!=BLOCK_BYTES||
            a.index<=lastBlock||a.index<pos-2||a.index>pos+18||a.index>=s.blocks)return;
        lastBlock=a.index;
        for(var e:c.getPassengers())if(e instanceof ServerPlayer p&&p!=from&&listening(p,c))
            PacketDistributor.sendToPlayer(p,a);
    }

    /** 无播放记录时也携带正确车辆编号，使新上车的乘员能核实快照来源。 */
    private State snapshot(Car c){
        if(state==EMPTY)state=new State(c.getId(),HOME,-1,0,0,0,0,false,0,"","");
        return state;
    }

    /** 只向仍有网络通道的乘员推送，避免离线中的玩家或无连接模拟玩家中断整车广播。 */
    private static boolean listening(ServerPlayer player,Car car){
        return player.connection!=null&&player.connection.getConnection().isConnected()&&seated(player,car.getId())==car;
    }

    /** 仅当前乘员接收页面和曲目信息，周围观看者不订阅。 */
    private void publish(Car c){
        for(var e:c.getPassengers())if(e instanceof ServerPlayer p&&listening(p,c))
            PacketDistributor.sendToPlayer(p,snapshot(c));
    }

    /** 断开点歌者时停止共享；空车清空界面，保留递增版本以隔离上一段会话。 */
    void depart(Car c,int player){
        State s=state;
        if(!c.isVehicle()||s.owner==player){
            state=new State(c.getId(),c.isVehicle()?s.page:HOME,-1,0,0,0,0,false,s.revision+1,"","");
            lastBlock=-1;
            publish(c);
        }
    }

    /** 到结尾时只广播一次停止，允许乘员再次从开头播放。 */
    void tick(Car c){
        State s=state;
        if(s.playing&&s.position(c.level().getGameTime())>=s.blocks){
            state=new State(c.getId(),s.page,s.owner,s.token,s.blocks,s.blocks,0,false,s.revision+1,s.title,s.lyrics);
            publish(c);
        }
    }
}
