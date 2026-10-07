package top.nanhaiblog.slcatcityfacilities.client;

import java.util.*;
import java.nio.file.*;
import net.minecraft.client.Minecraft;
import top.nanhaiblog.slcatcityfacilities.NetworkFixture;

/** 独立联机夹具验证实际资源包字体替换、重载缓存与近景帧缓冲；不写用户资源包目录。 */
final class RoadFontNetworkCheck {
    private static int stage,wait;
    private static Collection<String> selected;
    private static Object original;
    private static java.util.concurrent.CompletableFuture<Void> reload;
    /** 测试状态仅属于本次隔离客户端。 */
    private RoadFontNetworkCheck() {}
    /** 保存近景后启用引用 Noto 的测试字体包，原生重载后检查 Minecraft 文字材质真正变化，最后恢复。 */
    static void tick() throws Exception {
        var client=Minecraft.getInstance();if(++wait>1200)throw new AssertionError("Font reload timed out at "+stage);
        if(stage==0) {
            if(Math.abs(client.player.getY()-85)>.05||client.screen!=null||client.getOverlay()!=null||wait<60)return;
            original=material();stage=1;shot("road-fonts.png",()->stage=2);return;
        }
        if(stage==1||stage==4)return;
        if(stage==2) {
            var repository=client.getResourcePackRepository();selected=List.copyOf(repository.getSelectedIds());
            Path root=Path.of("resourcepacks","road-font-check");Files.createDirectories(root.resolve("assets/minecraft/font"));
            var version=net.minecraft.SharedConstants.getCurrentVersion();Object format=null;
            for(var method:version.getClass().getMethods())if((method.getName().equals("packVersion")||method.getName().equals("getPackVersion"))&&method.getParameterCount()==1) {
                method.setAccessible(true);format=method.invoke(version,net.minecraft.server.packs.PackType.CLIENT_RESOURCES);break;
            }
            if(format==null)throw new AssertionError("Native pack format unavailable");
            String formats;
            if(format instanceof Number number)formats="\"pack_format\":"+number.intValue();
            else {
                int major=((Number)format.getClass().getMethod("major").invoke(format)).intValue(),minor=((Number)format.getClass().getMethod("minor").invoke(format)).intValue();
                formats="\"min_format\":["+major+","+minor+"],\"max_format\":["+major+","+minor+"]";
            }
            Files.writeString(root.resolve("pack.mcmeta"),"{\"pack\":{\"description\":\"Isolated road glyph check\","+formats+"}}");
            Files.writeString(root.resolve("assets/minecraft/font/default.json"),"{\"providers\":[{\"type\":\"reference\",\"id\":\"slcatcityfacilities:noto\"}]}");
            repository.reload();String id="file/road-font-check";
            if(!repository.isAvailable(id))throw new AssertionError("Test pack was not discovered");
            var active=new ArrayList<>(selected);active.add(id);repository.setSelected(active);reload=client.reloadResourcePacks();stage=3;wait=0;return;
        }
        if(stage==3) {
            if(!reload.isDone()||client.getOverlay()!=null)return;reload.join();Object replaced=material();if(replaced==null)return;
            if(replaced.equals(original))throw new AssertionError("Actual Minecraft road font atlas did not change after resource pack replacement");
            stage=4;shot("road-fonts-resourcepack.png",()->{stage=5;wait=0;});return;
        }
        if(stage==5) {
            client.getResourcePackRepository().setSelected(selected);reload=client.reloadResourcePacks();stage=6;return;
        }
        if(stage==6) {
            if(!reload.isDone()||client.getOverlay()!=null||material()==null)return;reload.join();
            stage=7;
        }
    }
    /** 仅检查实际默认字体对象的渲染材质，资源重载后等待生产缓存重新建立，不伪造字形。 */
    private static Object material() throws Exception {
        var texts=RoadClient.class.getDeclaredField("TEXTS");texts.setAccessible(true);
        var meshes=RoadClient.class.getDeclaredField("FONT_MESHES");meshes.setAccessible(true);
        for(var entry:((Map<?,?>)texts.get(null)).entrySet()) {
            var method=entry.getValue().getClass().getDeclaredMethod("text");method.setAccessible(true);
            var text=(top.nanhaiblog.slcatcityfacilities.roadmarking.RoadText)method.invoke(entry.getValue());
            if(text.settings().font()!=top.nanhaiblog.slcatcityfacilities.roadmarking.RoadText.Font.MINECRAFT)continue;
            var quads=(List<?>)((Map<?,?>)meshes.get(null)).get(entry.getKey());if(quads==null||quads.isEmpty())return null;
            var getter=quads.get(0).getClass().getDeclaredMethod("material");getter.setAccessible(true);return getter.invoke(quads.get(0));
        }
        return null;
    }
    /** 原生截图重载按目标反射选择，异步保存后只在客户端线程推进检查。 */
    static void shot(String name,Runnable saved) throws Exception {
        var client=Minecraft.getInstance();client.options.hideGui=true;
        for(var method:net.minecraft.client.Screenshot.class.getMethods())if(method.getName().equals("grab")&&method.getParameterCount()>=4&&method.getParameterTypes()[1]==String.class) {
            java.util.function.Consumer<net.minecraft.network.chat.Component> callback=message->client.execute(saved);
            if(method.getParameterCount()==5)method.invoke(null,new java.io.File("."),name,client.getMainRenderTarget(),1,callback);
            else method.invoke(null,new java.io.File("."),name,client.getMainRenderTarget(),callback);return;
        }
        throw new AssertionError("No native screenshot entry");
    }
    /** 资源包已恢复且全部真实客户端断言完成才允许正常退出。 */
    static boolean done() {return stage==7;}
}
