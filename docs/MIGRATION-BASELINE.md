# 移植行为对照

2026-09-11 用户已授权完整移植。骨架检查点 3cef41f；来源为同级模板的干净提交 f9213db8408748695f3f31214ecc507ce25fc14a。原工程保持只读，仅导入 Git 跟踪的源码、资源、模型和必要工具，不复制缓存或存档。

| 范围 | 相同输入与操作 | 必须保留的结果 | 现有验证入口 |
|---|---|---|---|
| 注册与素材 | 加载同一命名空间 | 14 方块、15 物品、26,296 状态，素材来源字节一致 | verify_resources、ClientModelTests |
| 安装拆卸 | 四向、镜像、两种安装顺序、占位、生存/创造 | 居中杆轴，双灯左右各 3.5 像素，实体独立；扣除、掉落、碰撞、射线相同 | PlacementGameTests、DoublePoleGameTests |
| 控制数字 | 相同方案、UUID、游戏刻、开关与加载状态 | 灯色、倒计时、40 刻启动保护、黄闪优先级；柜体卸载红灯降级、替换解除连接 | TimingChecks、ControlGameTests、YellowFlashGameTests |
| 目录保存 | 相同目录、修订、删除事件、阶段变更和重载 | 身份字段保持，边界切换与事件回放一致，损坏目录不静默重建 | CatalogChecks、ModernConfigGameTests |
| 网络校验 | 正常、越权、过期、修订冲突、重复和超预算上传 | 权限复核、原子保存、预算和重试语义一致 | ModernConfigGameTests、ControlGameTests |
| GUI | 相同草稿、分页、移动、保存/取消/失败、缩放和滚动 | 布局、控件命中、失败保留草稿，中文原生输入 | ControlClientTests、FolderBrowserClientTests、截图 |
| 视觉 | 相同朝向、安装值、数字和实际贴图 | 几何、UV、透明、深度、连线一致；仅彩色图案满亮 | ClientModelTests、SignalLightingChecks |

所有目标复用业务断言，仅适配测试入口/API；不能以编译或骨架启动代替业务验收。普通构建不需 Blockbench，模型源文件不进发布包，保持资源包重载覆盖。

八目标业务规则、游戏机制与客户端模型断言已实际执行，具体批次及后续联机、截图、最终打包结果见 VERIFICATION.md。跨加载器联机、版本降级另行讨论，不接触用户原存档。
