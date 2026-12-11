package top.nanhaiblog.slcatcityfacilities.client;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import java.util.*;
import top.nanhaiblog.slcatcityfacilities.compat.Ids;
import top.nanhaiblog.slcatcityfacilities.roadsign.SignRaster;

/** 有界动态纹理缓存，编辑器独占一个可替换槽，世界版面按内容共享。 */
public final class SignTextures {
    private static final Map<String,Cached> CACHE=new LinkedHashMap<>(16,.75F,true);
    private static long cachedBytes;
    /** 缓存记录纹理实际像素字节数，远处小图不按一张四兆字节的大图计费。 */
    private record Cached(Identifier id,long bytes){}
    private static SignRaster raster=create();
    private static int sequence;
    static long resourceVersion;
    /** 静态缓存只在渲染线程访问。 */
    private SignTextures(){}
    /** 通过当前资源管理器读取图片与已授权字体，使资源重载能够替换素材。 */
    private static SignRaster create(){return new SignRaster(path->{try{return Minecraft.getInstance().getResourceManager().open(Ids.of("slcatcityfacilities",path));}catch(java.io.IOException e){throw new IllegalStateException(e);}});}
    /** 素材库预览保持最高分辨率，世界调用可显式传入与观察距离相符的像素上限。 */
    public static Identifier get(JsonObject scene,String board){
        return get(scene,board,1024);
    }
    /** 按实际像素维持 256 MiB、最多 768 项世界缓存；分辨率进入键，近看可恢复细节，淘汰仍延后一帧释放。 */
    public static Identifier get(JsonObject scene,String board,int maximum){
        String key=maximum+board+scene;var found=CACHE.get(key);if(found!=null)return found.id;
        var id=Ids.of("slcatcityfacilities","dynamic/sign_"+(sequence++));var pixels=raster.render(scene,board,maximum);register(id,pixels);
        long bytes=(long)pixels.getWidth()*pixels.getHeight()*4;CACHE.put(key,new Cached(id,bytes));cachedBytes+=bytes;
        while(CACHE.size()>768||cachedBytes>256L*1024*1024){var first=CACHE.entrySet().iterator().next();var old=first.getValue();
            //? if >=1.21.11 {
            Minecraft.getInstance().schedule(()->Minecraft.getInstance().getTextureManager().release(old.id));
            //?} else {
            /*Minecraft.getInstance().tell(()->Minecraft.getInstance().getTextureManager().release(old.id));
            *///?}
            CACHE.remove(first.getKey());cachedBytes-=old.bytes;}return id;
    }
    /** 近处保留 1024 像素细节，24～64 米用 512，更远用 256；只降低显示采样，不改变存档或编辑器版面。 */
    static int resolution(double distanceSquared){return distanceSquared<=24*24?1024:distanceSquared<=64*64?512:256;}
    /** 替换指定槽，像素所有权交给原生纹理管理器；上传失败时不泄漏 NativeImage。 */
    public static void upload(Identifier id,JsonObject scene,String board){register(id,raster.render(scene,board,1024));}
    /** 把合成图转换为原生像素并注册为动态纹理，世界、编辑器与缩略图共用。 */
    private static void register(Identifier id,java.awt.image.BufferedImage image){
        var pixels=new NativeImage(image.getWidth(),image.getHeight(),false);
        for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++){
            int argb=image.getRGB(x,y);
            //? if >=1.21.11 {
            pixels.setPixel(x,y,argb);
            //?} else {
            /*pixels.setPixelRGBA(x,y,(argb&0xff00ff00)|((argb>>>16)&255)|((argb&255)<<16));
            *///?}
        }
        //? if >=1.21.11 {
        var texture=new DynamicTexture(()->"Road sign",pixels);
        //?} else {
        /*var texture=new DynamicTexture(pixels);
        *///?}
        Minecraft.getInstance().getTextureManager().register(id,texture);
    }
    /** 资源重载释放 GPU 旧纹理与字体缓存，下次可见时按新资源重新合成。 */
    public static void clear(){for(var entry:CACHE.values())Minecraft.getInstance().getTextureManager().release(entry.id);CACHE.clear();cachedBytes=0;
        for(var id:THUMBNAILS.values())Minecraft.getInstance().getTextureManager().release(id);THUMBNAILS.clear();raster=create();resourceVersion++;}

    private static final Map<String,Identifier> THUMBNAILS=new LinkedHashMap<>(64,.75F,true);
    private static int thumbnailBudget;
    /** 每帧开始绘制网格前调用，限制新合成缩略图的数量，滚动大量素材时不卡顿。 */
    static void beginThumbnails(){thumbnailBudget=3;}
    /** 素材库网格使用的低分辨率合成图；按内容缓存最多 160 张，本帧预算用尽时返回空并在后续帧补齐。 */
    static Identifier thumbnail(JsonObject scene,String board){
        String key=board+scene;var found=THUMBNAILS.get(key);if(found!=null)return found;
        if(thumbnailBudget<=0)return null;thumbnailBudget--;
        var id=Ids.of("slcatcityfacilities","dynamic/sign_thumb_"+(sequence++));register(id,raster.render(scene,board,160));
        THUMBNAILS.put(key,id);
        while(THUMBNAILS.size()>160){var first=THUMBNAILS.entrySet().iterator().next();var old=first.getValue();
            //? if >=1.21.11 {
            Minecraft.getInstance().schedule(()->Minecraft.getInstance().getTextureManager().release(old));
            //?} else {
            /*Minecraft.getInstance().tell(()->Minecraft.getInstance().getTextureManager().release(old));
            *///?}
            THUMBNAILS.remove(first.getKey());}
        return id;
    }
}
