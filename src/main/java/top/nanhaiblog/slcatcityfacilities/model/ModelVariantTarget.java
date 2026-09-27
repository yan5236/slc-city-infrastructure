package top.nanhaiblog.slcatcityfacilities.model;

import java.util.List;

/** 可变外观设备的公共契约；工具和页面不依赖具体设施，也不替换设备身份。 */
public interface ModelVariantTarget {
    /** 返回此设备的持久身份，用于拒绝拆除重放后的旧会话。 */
    String identity();
    /** 返回可用模型的翻译键，顺序与存档中的模型编号一致。 */
    List<String> modelNames();
    /** 返回与型号同序的预览纹理；统一使用 750×950 透明画布，其他设备可提供自己的图片。 */
    List<String> modelPreviews();
    /** 返回当前模型编号。 */
    int modelIndex();
    /** 返回外观修订号，防止多人面板覆盖已更新的选择。 */
    long modelRevision();
    /** 服务端选择合法模型并持久化、同步；非法编号抛出参数异常。 */
    void selectModel(int index);
}
