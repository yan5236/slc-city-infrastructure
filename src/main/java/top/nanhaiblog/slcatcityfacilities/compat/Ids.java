package top.nanhaiblog.slcatcityfacilities.compat;

import net.minecraft.resources.Identifier;

/** 将不变的命名空间和路径交给当前版本的原生标识符构造器。 */
public final class Ids {
    /** 不缓存注册对象或建立额外身份映射。 */
    private Ids() {}
    /** 只转换构造方法，原生校验仍负责拒绝非法名称。 */
    public static Identifier of(String namespace, String path) {
        //? if >=1.21.1 {
        return Identifier.fromNamespaceAndPath(namespace, path);
        //?} else {
        /*return new net.minecraft.resources.Identifier(namespace, path);
        *///?}
    }
}
