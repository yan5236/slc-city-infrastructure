package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import javax.sound.sampled.*;
import javazoom.jl.decoder.*;
//? if >=1.21.1 {
import net.minecraft.client.sounds.JOrbisAudioStream;
//?} else {
/*import com.mojang.blaze3d.audio.OggAudioStream;
*///?}

/** 在后台将本机单/双声道音乐转换为独立的 100ms IMA ADPCM 块。每声道一个预测器，可随机定位。 */
final class CabinCodec {
    static final int RATE=32000;
    private static final int[] DELTA={-1,-1,-1,-1,2,4,6,8};
    private static final int[] STEP={7,8,9,10,11,12,13,14,16,17,19,21,23,25,28,31,34,37,41,45,50,55,60,
        66,73,80,88,97,107,118,130,143,157,173,190,209,230,253,279,307,337,371,408,449,494,544,598,
        658,724,796,876,963,1060,1166,1282,1411,1552,1707,1878,2066,2272,2499,2749,3024,3327,3660,
        4026,4428,4871,5358,5894,6484,7132,7845,8630,9493,10442,11487,12635,13899,15289,16818,
        18500,20350,22385,24623,27086,29794,32767};
    private final List<byte[]> blocks=new ArrayList<>();
    private final Channel left=new Channel(),right=new Channel();
    private int offset,phase,prevL,prevR,rate;
    private byte[] block;

    private static final class Channel {
        int value,index;
        /** 以同一套饱和运算恢复单个样本，防止恶意码字造成索引越界。 */
        short advance(int code){
            int step=STEP[index],delta=step>>3;
            if((code&1)!=0)delta+=step>>2;
            if((code&2)!=0)delta+=step>>1;
            if((code&4)!=0)delta+=step;
            value=net.minecraft.util.Mth.clamp(value+((code&8)!=0?-delta:delta),-32768,32767);
            index=net.minecraft.util.Mth.clamp(index+DELTA[code&7],0,88);
            return (short)value;
        }
        /** 将一个有符号样本量化为四位差分，并同步本地预测器。 */
        int encode(int v){
            int d=v-value;
            int code=(d<0?8:0)|Math.min(7,Math.abs(d)*4/STEP[index]);
            advance(code);
            return code;
        }
        /** 从块头中恢复采样基准，限制步长表下标。 */
        void restore(ByteBuffer b){value=b.getShort();index=net.minecraft.util.Mth.clamp(b.getShort(),0,88);}
    }

    /** 在音频线程还原交错的小端 PCM，每块独立解码，丢包不会影响下一块。 */
    static ByteBuffer pcm(byte[] bytes){
        ByteBuffer out=ByteBuffer.allocateDirect(RATE/10*4).order(ByteOrder.LITTLE_ENDIAN);
        if(bytes==null||bytes.length!=Cabin.BLOCK_BYTES)return out;
        var l=new Channel();var r=new Channel();
        var header=ByteBuffer.wrap(bytes);
        l.restore(header);r.restore(header);
        for(int i=8;i<bytes.length;i++){
            out.putShort(l.advance(bytes[i]&15));
            out.putShort(r.advance((bytes[i]&255)>>4));
        }
        return out.flip();
    }

    /** 记录块首状态并交错两个声道，超长歌曲在后台明确报错，不截断播放。 */
    private void sample(int l,int r) throws IOException {
        if(offset==0){
            if(blocks.size()>=Cabin.MAX_BLOCKS)throw new IOException("vehicle.limitTime");
            blocks.add(block=new byte[Cabin.BLOCK_BYTES]);
            ByteBuffer.wrap(block).putShort((short)left.value).putShort((short)left.index)
                .putShort((short)right.value).putShort((short)right.index);
            offset=8;
        }
        block[offset++]=(byte)(left.encode(l)|(right.encode(r)<<4));
        if(offset==block.length)offset=0;
    }

    /** 按输入采样率线性插值，跨帧保留分数相位，单声道复制到两侧。 */
    private void feed(ShortBuffer pcm,int hz,int channels) throws IOException {
        if(hz<8000||hz>192000||channels<1||channels>2||rate!=0&&rate!=hz)throw new IOException("vehicle.channels");
        rate=hz;
        while(pcm.remaining()>=channels){
            int l=pcm.get(),r=channels==1?l:pcm.get();
            for(phase+=RATE;phase>=rate;){
                phase-=rate;
                sample(l+(prevL-l)*phase/RATE,r+(prevR-r)*phase/RATE);
            }
            prevL=l;prevR=r;
        }
    }

    /** 顺序消费 MP3 帧并释放位流，解码器不接触网络包。 */
    private void mp3(InputStream input) throws Exception {
        var stream=new Bitstream(input);
        var decoder=new Decoder();
        try{
            Header h;
            while((h=stream.readFrame())!=null){
                SampleBuffer data=(SampleBuffer)decoder.decodeFrame(h,stream);
                feed(ShortBuffer.wrap(data.getBuffer(),0,data.getBufferLength()),data.getSampleFrequency(),data.getChannelCount());
                stream.closeFrame();
            }
        }finally{stream.close();}
    }

    /** 通过 JRE 音频转换将本地 WAV 转为小端 16 位，逐批送入采样器。 */
    private void wav(InputStream input) throws Exception {
        try(var audio=AudioSystem.getAudioInputStream(input)){
            var f=audio.getFormat();
            var format=new AudioFormat(f.getSampleRate(),16,f.getChannels(),true,false);
            try(var data=AudioSystem.getAudioInputStream(format,audio)){
                var buf=ByteBuffer.allocate(16384).order(ByteOrder.LITTLE_ENDIAN);
                int n;
                while((n=data.read(buf.array()))>0)feed(buf.clear().limit(n).asShortBuffer(),(int)f.getSampleRate(),f.getChannels());
            }
        }
    }

    /** 复用游戏自带的 Vorbis 解码器，读取到流末或达到时长限制即关闭。 */
    private void ogg(InputStream input) throws IOException {
        //? if >=1.21.1 {
        try(var data=new JOrbisAudioStream(input)){
        //?} else {
        /*try(var data=new OggAudioStream(input)){
        *///?}
            var f=data.getFormat();
            ByteBuffer buf;
            while((buf=data.read(16384)).hasRemaining())
                feed(buf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer(),(int)f.getSampleRate(),f.getChannels());
        }
    }

    /** 只打开用户选中的普通文件，按扩展名解码，空文件及格式错误由调用者提示。 */
    static List<byte[]> decode(Path file) throws Exception {
        if(Files.size(file)>128L*1024*1024)throw new IOException("vehicle.limitSize");
        var codec=new CabinCodec();
        try(var input=new BufferedInputStream(Files.newInputStream(file,LinkOption.NOFOLLOW_LINKS))){
            String name=file.toString().toLowerCase(Locale.ROOT);
            if(name.endsWith(".mp3"))codec.mp3(input);
            else if(name.endsWith(".ogg"))codec.ogg(input);
            else codec.wav(input);
        }
        if(codec.blocks.isEmpty())throw new IOException("vehicle.noAudio");
        while(codec.offset!=0)codec.sample(0,0);
        return codec.blocks;
    }
}
