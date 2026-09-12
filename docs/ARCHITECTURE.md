# 架构

- targets.json 是八目标的唯一清单，Stonecutter 按目标重新编译共享源码，平台源码互不引用。
- src/main/java 保留原业务模块：block、control、group、item、network、client。阶段方案游戏序列化由 TimingPlanCodec 承担；CompiledTiming 使用 Java 17 集合操作。
- registry 中的设施定义只有一份，使用 Supplier 与 EntityFactory 契约。平台 ContentRegistration 仅适配注册，不持有设备或玩家运行状态。
- platform 中的 ServerTransport、ClientTransport 仅收发原协议五载荷；权限、会话、预算、分块、修订冲突及原子保存仍在共享 network 内。
- 入口分别装配内容、客户端及生命周期。Fabric 通过实际实体加载事件登记弱引用；拆灯只在原生移除步骤替换为空杆，后续工具和掉落流程继续由游戏执行。
- NeoForge 模型扩展与 Fabric 模型加载插件分别烘焙灯面。Fabric 发射面另关闭亮灯图案的环境遮蔽，原灰底和灯壳保持照明；数字管线及 GUI 保持共享。
- src/main/resources 与 models 是固定来源，docs/migration-source.json 记录原始 SHA-256。build-logic/resources.gradle 按目标生成资源，Fabric 将安装平移合入几何后交给原生旋转烘焙，不改 PNG 或制作源。
- 构建生成资源、源码和运行目录按目标隔离。默认编辑目标为 1.21.11-neoforge，不并发切换 Stonecutter 编辑基准。
- tools/gradle.ps1 从共享属性及本地配置生成 IDEA/命令行一致的 Gradle 路径，缓存使用 E:/gr123，JDK/临时目录位于非 C 盘；机器路径不提交。
- 原规则和客户端/游戏断言只维护一份。Fabric 测试构建仅生成加载器事件适配，环境遮蔽另通过真实 emitQuads 检查；测试入口不进入正常发布包。

版本适配按实际 API 分界组织：`storage` 处理旧 NBT 与新版 ValueInput/Output、SavedData，并补齐旧版新建数据的首次保存标记，按原生维度/命名空间规则定位损坏保护所需文件；`compat` 只处理标识符、交互距离、形状旋转等差异。业务模块不复制为八套。

`SignalFaceGeometry` 保留原像素裁切算法，旧 BakedModel、新 BlockStateModel 与 26.1 材质接口分别解码和编码四边形；Fabric 通过原生发射面材质关闭彩色亮灯的漫反射和环境遮蔽。`SignalGeometrySink` 将原数字与连线算法接到旧即时缓冲和新延迟提交，旧版附加着色器保持满亮而不改变规范贴图。

同源游戏测试覆盖实体序列化、拆装、控制周期和网络拒绝条件。客户端断言读取实际烘焙四边形及缓冲。`signalNetworkTests` 仅在专用构建加入真实联机夹具，独立服务器与客户端使用生产收发器完成长方案分块往返。所有测试夹具由正常发布包检查排除。

CI 从同一目标清单生成独立工作目录中的构建任务，安装三个 Java 工具链并检查产物。当前实测范围以 VERIFICATION.md 与迁移任务表为准。


平台 Java 源码也位于共享预处理源集 `src/main/java`，在 `platform/fabric`、`platform/neoforge` 包内通过加载器条件隔离。这样版本条件同时覆盖注册、传输、入口与 Mixin，避免外部源集跳过 Stonecutter；`platform/<loader>/src/main/resources` 只保存加载器元数据。

## 界面语言边界

配置页和控件保留 `Component`，`client/UiText` 负责系统文案、带参数标签和目录名称展示。`zh_cn` 与 `en_us` 同步维护；已删除的旧预设、编号、提示横幅等界面键不再保留。

业务校验异常使用 `error.slcattrafficlights.*` 键，配置响应的 `error` 和删除确认的 `message` 传键，客户端再翻译；非协议异常显示通用错误，不回传解析器细节。组名称字段 `groupName`、`name`（resolve）、`displayName`（分页）传含 `name/categoryId/categoryName` 的对象，空对象表示未分配；连接字段只传坐标。用户名称始终按字面值显示，不能作为翻译键。

系统分类始终由零 UUID 识别，旧存档中的中文名称保留，但不再用该名称判定系统身份或决定显示语言。分类改名、删除、引用及修订校验仍按原规则。此次快照字段调整要求客户端和服务端同时更新，不支持和修复前版本混连。

`docs/migration-source.json` 的 `localization_update` 记录迁移后两份语言文件的更新及原始哈希；仅这两项更新受信哈希，其余资源继续核对迁移基线，产物校验规则保持不变。
