# 道路标牌素材

当前：230 个独立图形（189 个原图提取、41 个几何 SVG）、60 个底板/覆盖层/拼板、255 个分层参考模板。可编辑模型位于 `../../models/road_signs/`，包含 63 个单件/外观文件及 1 个拼装展示工程。

- [图形总览 1](preview/symbols-1.jpg) · [总览 2](preview/symbols-2.jpg) · [总览 3](preview/symbols-3.jpg) · [总览 4](preview/symbols-4.jpg) · [总览 5](preview/symbols-5.jpg)
- [组合模板 1](preview/templates-1.jpg) · [模板 2](preview/templates-2.jpg) · [模板 3](preview/templates-3.jpg)
- [字体加粗前后对比](preview/font-weight-comparison.png)
- [门架正面](preview/assembly-front.png) · [门架背面](preview/assembly-back.png)
- [蓝色拼板](preview/blue-4x3.png) · [绿色拼板](preview/green-4x3.png)
- [来源、尺寸、覆盖缺口与验证说明](../../docs/road-signs/ASSETS.md)

图形 PNG 可染色；SVG 是空白底板和独立覆盖层。模板 JSON 保留文字、底板及图标对象。2026-10-24 已接入模组编辑器和游戏注册，使用方式见[游戏接入记录](../../docs/road-signs/IMPLEMENTATION.md)；素材仍非全册覆盖完成包。

本目录中的制作源和预览继续仅保留本地，由 `.gitignore` 排除；`tools/prepare_road_sign_runtime.py` 导出的运行资源位于 `src/main/resources`，正常参与 Git 并随模组打包。普通构建不依赖本地制作目录。

裁剪复核对照见 [01](preview/crop-audit/01.jpg)、[02](preview/crop-audit/02.jpg)、[03](preview/crop-audit/03.jpg)、[04](preview/crop-audit/04.jpg)、[05](preview/crop-audit/05.jpg)、[06](preview/crop-audit/06.jpg)、[07](preview/crop-audit/07.jpg)、[08](preview/crop-audit/08.jpg)、[09](preview/crop-audit/09.jpg)、[10](preview/crop-audit/10.jpg)、[11](preview/crop-audit/11.jpg)、[12](preview/crop-audit/12.jpg)。左侧为原始牌面（品红框表示补充图形取样范围），右侧为提取结果；细节结论见 `crop-audit.json`。

2026-10-24 补充 16 项：危险物品车辆和爆炸底形、骑跨路缘停车、校车、停车屋顶、多股铁路道口、立交路线、右转箭头、ETC 箭头/边线以及 6 个辅助方向/范围组件。新增图均通过源取样边缘检查及人工原图对照；原有 214 个 PNG 指纹不变。
