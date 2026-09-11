package top.nanhaiblog.slcattrafficlights;

/** 只提供骨架身份与启动标记，不包含任何迁移业务或客户端依赖。 */
public final class SkeletonBootstrap {
    public static final String MOD_ID = "slcattrafficlights";

    /** 工具类不允许实例化，加载器通过静态入口记录骨架加载结果。 */
    private SkeletonBootstrap() {
    }

    /** 输出平台和环境标记，供实际客户端与独立服务端启动检查定位入口。 */
    public static void initialize(String loader, String environment) {
        System.out.println("SLCAT_SKELETON_LOADED loader=" + loader + " environment=" + environment);
    }
}
