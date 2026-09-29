# 读卡器与卡片制作源

三款 Blockbench 源及预览来自用户指定聊天“创建停车场读卡器模型”的最终文件。模型与贴图保持原比例，`tools/import_card_reader_assets.py` 生成双格实体渲染顶点、物品模型及 750×950 选择图。指示灯独立按通行状态染色，其他贴图不重采样。

`parking_card_source.png` 使用内置 ImageGen 生成，实际物品素材为 `src/main/resources/assets/slcatcityfacilities/textures/item/parking_card.png`。转换脚本裁切有效区域，最近邻映射到 28×17 并置于 32×32 透明画布；使用固定八色调色板、禁止抖动、Alpha 二值化。输出已检查尺寸、颜色数及透明度，原始生成图仅作可追溯制作源。

生成提示原文：

> Create a single Minecraft parking access card inventory item sprite. Exactly 32 by 32 logical pixels on a transparent square canvas; if output resolution is larger render every logical pixel as a uniform integer-sized square, aligned to the 32x32 grid. A horizontal flat rectangular ivory plastic smartcard, dark navy outline, small gold square chip and a simple blue parking P emblem. Front view, no perspective, centered with transparent margins, no other objects. Restrained 8-color palette, crisp hard pixel edges, no antialiasing, no gradients, no shadows outside the card, no partially transparent pixels, no tiny writing, no watermark. This is the blank card item artwork for a Minecraft mod; readable at native 32x32.
