//? if >=1.21.1 && <1.21.11 {
/*package top.nanhaiblog.slcatcityfacilities.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.font.TrueTypeGlyphProvider;
import org.spongepowered.asm.mixin.Mixin;

/^* 1.21.1 原生 TrueType provider 被多个字体引用时，后台预热并行操作同一 FreeType face 会崩溃。 ^/
@Mixin(TrueTypeGlyphProvider.class)
public abstract class RoadTrueTypeMixin {
    /^* 同一 provider 的原生字形加载串行执行；不同字体实例仍可并行，异常由原方法正常传播并释放监视器。 ^/
    @WrapMethod(method="getGlyph")
    private GlyphInfo roadLoadGlyph(int codepoint,Operation<GlyphInfo> original) {
        synchronized(this){return original.call(codepoint);}
    }
}
*///?}
