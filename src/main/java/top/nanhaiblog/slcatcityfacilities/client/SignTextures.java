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
    private static final Map<String,Identifier> CACHE=new LinkedHashMap<>(16,.75F,true);
    private static SignRaster raster=create();
    private static int sequence;
    static long resourceVersion;
    /** 静态缓存只在渲染线程访问。 */
    private SignTextures(){}
    /** 通过当前资源管理器读取图片与已授权字体，使资源重载能够替换素材。 */
    private static SignRaster create(){return new SignRaster(path->{try{return Minecraft.getInstance().getResourceManager().open(Ids.of("slcatcityfacilities",path));}catch(java.io.IOException e){throw new IllegalStateException(e);}});}
    /** 世界缓存三十二张最长 1024 像素的合成图；延后一帧释放，避免延迟提交引用失效。 */
    public static Identifier get(JsonObject scene,String board){
        String key=board+scene;var found=CACHE.get(key);if(found!=null)return found;
        var id=Ids.of("slcatcityfacilities","dynamic/sign_"+(sequence++));upload(id,scene,board);CACHE.put(key,id);
        while(CACHE.size()>32){var first=CACHE.entrySet().iterator().next();var old=first.getValue();
            //? if >=1.21.11 {
            Minecraft.getInstance().schedule(()->Minecraft.getInstance().getTextureManager().release(old));
            //?} else {
            /*Minecraft.getInstance().tell(()->Minecraft.getInstance().getTextureManager().release(old));
            *///?}
            CACHE.remove(first.getKey());}return id;
    }
    /** 替换指定槽，像素所有权交给原生纹理管理器；上传失败时不泄漏 NativeImage。 */
    public static void upload(Identifier id,JsonObject scene,String board){
        var image=raster.render(scene,board,1024);var pixels=new NativeImage(image.getWidth(),image.getHeight(),false);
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
    public static void clear(){for(var id:CACHE.values())Minecraft.getInstance().getTextureManager().release(id);CACHE.clear();raster=create();resourceVersion++;}
}
