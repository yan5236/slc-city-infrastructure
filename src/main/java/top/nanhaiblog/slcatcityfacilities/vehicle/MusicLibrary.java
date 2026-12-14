package top.nanhaiblog.slcatcityfacilities.vehicle;

import static top.nanhaiblog.slcatcityfacilities.vehicle.VehicleText.tr;
import java.io.*;
import java.nio.charset.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;

/** 音乐目录只在玩家本机扫描。异步解码结果须与当前乘车会话匹配，防止换车后误播。 */
final class MusicLibrary {
    record Song(Path file,String title,String artist,String type){}
    record Track(long token,Song song,List<byte[]> blocks,String lrc){}
    private static final ExecutorService WORK=Executors.newSingleThreadExecutor(new com.google.common.util.concurrent.ThreadFactoryBuilder().setDaemon(true).setNameFormat("S7 library").build());
    private static final Pattern TIME=Pattern.compile("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]");
    private static final Pattern OFFSET=Pattern.compile("(?i)\\[offset:([+-]?\\d{1,7})]");
    private static final Path DIR=Minecraft.getInstance().gameDirectory.toPath().resolve("Vehicle-Music");
    static List<Song> songs=List.of();
    static int first;
    static String message="";
    private static long expire,scanAt;
    private static int selection;
    private static boolean busy;
    private static CompletableFuture<?> pending;

    /** 将文件名中的可选「歌手 - 歌名」分开显示，保留原路径供本地读取。 */
    private static Song describe(Path file){
        String name=file.getFileName().toString();
        int dot=name.lastIndexOf('.');
        String[] parts=name.substring(0,dot).split(" - ",2);
        return new Song(file,parts[parts.length-1],parts.length>1?parts[0]:tr("local"),name.substring(dot+1).toUpperCase(Locale.ROOT));
    }

    /** 临时显示操作反馈，到期自动清除，避免在画面中显示系统路径。 */
    static void notice(String text){
        message=text;expire=System.nanoTime()+3_500_000_000L;
    }

    /** 仅在打开车机时每秒扫描一次，目录复制过程中的临时文件与符号链接不进入歌单。 */
    static void scan(){
        if(System.nanoTime()>expire)message="";
        if(busy||System.nanoTime()<scanAt)return;
        busy=true;scanAt=System.nanoTime()+1_000_000_000L;
        CompletableFuture.supplyAsync(()->{
            if(!Files.isDirectory(DIR,LinkOption.NOFOLLOW_LINKS))return List.<Song>of();
            try(var paths=Files.list(DIR)){
                return paths.filter(p->p.getFileName().toString().matches("(?i).+\\.(mp3|wav|ogg)"))
                    .filter(p->Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)).sorted().limit(2000)
                    .map(MusicLibrary::describe).toList();
            }catch(IOException e){throw new UncheckedIOException(e);}
        },WORK).whenCompleteAsync((files,error)->{
            busy=false;
            if(error!=null){notice(tr("readFail"));return;}
            songs=files;scroll(0);
        },Minecraft.getInstance());
    }

    /** 用系统文件管理器打开游戏实例专属目录，回来后自动刷新。 */
    static void open(){
        try{
            Files.createDirectories(DIR);
            if(!Files.isDirectory(DIR,LinkOption.NOFOLLOW_LINKS))throw new IOException();
            //? if >=1.21.1 {
            Util.getPlatform().openPath(DIR);
            //?} else {
            /*Util.getPlatform().openFile(DIR.toFile());
            *///?}
            notice(tr("dropFiles"));
            scanAt=0;
        }catch(IOException|RuntimeException ex){notice(tr("folderFail"));}
    }

    /** 滚动本地列表，至多显示六行。 */
    static void scroll(int delta){first=net.minecraft.util.Mth.clamp(first+delta,0,Math.max(0,songs.size()-6));}

    /** 读取有限大小的同名 LRC，优先 UTF-8，兼容常见的 GB18030 歌词。 */
    private static String lyrics(Path audio){
        String name=audio.getFileName().toString();
        Path file=audio.resolveSibling(name.substring(0,name.lastIndexOf('.'))+".lrc");
        try{
            if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))return "";
            byte[] bytes;
            try(var input=Files.newInputStream(file,LinkOption.NOFOLLOW_LINKS)){bytes=input.readNBytes(65536);}
            String s=new String(bytes,StandardCharsets.UTF_8);
            if(s.contains("\ufffd"))s=new String(bytes,Charset.forName("GB18030"));
            return s.substring(0,Math.min(s.length(),Cabin.MAX_LRC)).replace("\ufeff","");
        }catch(IOException e){return "";}
    }

    /** 将多时间标签、整秒和毫秒行归一化为有序时间表；无标签的描述行不参与滚动。 */
    static NavigableMap<Integer,String> parse(String text){
        var result=new TreeMap<Integer,String>();
        var shift=OFFSET.matcher(text);
        int offset=shift.find()?Integer.parseInt(shift.group(1)):0;
        for(String line:text.split("\\R")){
            var matcher=TIME.matcher(line);
            String body=matcher.replaceAll("").strip();
            matcher.reset();
            while(matcher.find()){
                String ms=matcher.group(3);
                int fraction=ms==null?0:Integer.parseInt((ms+"00").substring(0,3));
                int t=Integer.parseInt(matcher.group(1))*60000+Integer.parseInt(matcher.group(2))*1000+fraction;
                result.put(Math.max(0,t-offset),body.substring(0,Math.min(160,body.length())));
            }
        }
        return result;
    }

    /** 失去座位或切换歌曲时使先前的异步结果失效，不向新乘员发送旧文件。 */
    static void cancel(){
        selection++;
        if(pending!=null)pending.cancel(false);
        pending=null;
    }

    /** 仅从本机点击选中的歌单行构造曲目，不允许远端根据序号、路径或名称索取文件。 */
    static void play(Song song){
        cancel();
        int id=selection;
        notice(tr("reading",song.title));
        pending=CompletableFuture.supplyAsync(()->{
            try{
                return new Track(ThreadLocalRandom.current().nextLong(1,Long.MAX_VALUE),song,CabinCodec.decode(song.file),lyrics(song.file));
            }catch(Exception e){throw new CompletionException(e);}
        },WORK).whenCompleteAsync((track,error)->{
            if(id!=selection||DeckClient.car==null)return;
            pending=null;
            if(error!=null){
                String why=error.getCause()==null?"":String.valueOf(error.getCause().getMessage());
                notice(why.startsWith("vehicle.")?tr(why.substring(8)):tr("unsupported"));
                return;
            }
            message="";
            DeckClient.select(track);
        },Minecraft.getInstance());
    }
}
