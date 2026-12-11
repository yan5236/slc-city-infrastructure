package top.nanhaiblog.slcatcityfacilities.client;

import com.google.gson.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.util.*;
import top.nanhaiblog.slcatcityfacilities.roadsign.*;

/** 玩家模板保存为独立版本化 JSON；文件名使用随机身份，用户名称只作为文本。 */
public final class SignTemplates {
    /** 模板条目持有深副本文档，套用不会修改原文件或已放置的其他牌面。 */
    public record Entry(String name,JsonObject scene,boolean builtin){}
    /** 模板工具不修改世界。 */
    private SignTemplates(){}
    /** 仅访问当前游戏实例目录，不写全局配置或服务器任意路径。 */
    public static Path directory(){return net.minecraft.client.Minecraft.getInstance().gameDirectory.toPath().resolve("config/slcatcityfacilities/sign-templates");}
    /** 内置模板使用随包目录顺序，转换失败明确报告，不把错误模板伪装成空白。 */
    public static List<Entry> builtin(){var result=new ArrayList<Entry>();for(var item:SignCatalog.DATA.getAsJsonArray("templates")){
        var source=SignCatalog.read(item.getAsJsonObject().get("path").getAsString());result.add(new Entry(source.get("name").getAsString(),SignScene.template(source),true));}return result;}
    /** 有界读取本地模板，拒绝符号链接和超大文件；无效文件保留原样并报告名称。 */
    public static List<Entry> personal() throws IOException{
        var result=new ArrayList<Entry>();Path dir=directory();if(!Files.exists(dir))return result;
        try(var files=Files.list(dir)){
            for(var path:files.filter(p->p.getFileName().toString().endsWith(".json")).sorted().limit(257).toList()){
                if(result.size()>=256||Files.isSymbolicLink(path)||Files.size(path)>32768)throw new IOException("Invalid template: "+path.getFileName());
                try{var data=JsonParser.parseString(Files.readString(path,StandardCharsets.UTF_8)).getAsJsonObject();
                    if(SignScene.integer(data,"schema")!=1)throw SignScene.invalid();result.add(new Entry(SignScene.string(data,"name",80),SignScene.checked(data.getAsJsonObject("scene")),false));
                }catch(RuntimeException invalid){throw new IOException("Invalid template: "+path.getFileName(),invalid);}
            }
        }return result;
    }
    /** 先验证再临时写入及原子移动；新名称永不覆盖旧模板，失败保留已有文件。 */
    public static void save(String name,JsonObject scene) throws IOException{
        var data=new JsonObject();data.addProperty("schema",1);data.addProperty("name",name);SignScene.string(data,"name",80);
        if(name.isBlank())throw SignScene.invalid();data.add("scene",SignScene.checked(scene));
        Path dir=directory();Files.createDirectories(dir);if(personal().size()>=256)throw new IOException("Template limit reached");
        Path temp=Files.createTempFile(dir,"draft-",".tmp"),target=dir.resolve(UUID.randomUUID()+".json");
        try{Files.writeString(temp,data.toString(),StandardCharsets.UTF_8);try{Files.move(temp,target,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(temp,target);}}
        finally{Files.deleteIfExists(temp);}
    }
}
