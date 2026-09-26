# 验证记录

2026-09-12：八目标完整业务移植、本地运行与发布包验收已完成，详见下方完整业务移植验证。以下首先保留 2026-09-11 的模板与空骨架历史记录。

## 工具与路径

- 模板：MultiLoader-Template，1.21.11 分支，72f7a24bf68221fe319df76050347931b5a63f5b。
- Gradle 9.2.1；Stonecutter 0.9.7；Fabric Loom 1.15.5；ModDevGradle 2.0.146。目标依赖固定在 targets.json。
- Java 17.0.19、21.0.3、25.0.4.1 的 java 可执行；JDK 25 的 javac 同样核验。
- verifyEnvironment 实际输出：GRADLE_USER_HOME=E:/gr123；JAVA_HOME、USER_HOME、TEMP 均为新项目下 .local 中的 D 盘目录。
- 独立 Java 下载工具继承本地代理。仅使用官方仓库，无镜像配置。

## 已完成

- `gradlew.bat projects --console=plain`：八目标解析通过，耗时 6 分 12 秒（首次下载与映射）。
- `gradlew.bat verifyEnvironment build --console=plain`：全部通过，58 个任务，耗时 5 分 8 秒。
- `python -X utf8 tools/verify_artifacts.py`：八包全部通过；每包仅三个骨架类，Java 主版本分别为 61/65/69，无另一平台类，无业务 assets/data。
- 辅助 Python/PowerShell 脚本语法检查通过；手写源文件均少于 500 行。
- 原工程 git status 仍干净，HEAD 仍为 f9213db8408748695f3f31214ecc507ce25fc14a。

## 实际启动矩阵

客户端检查要求真实公共/客户端入口标记和纹理图集加载完成，并持续存活至少 8 秒；它不替代人工界面视觉或业务交互验收。
服务端必须加载公共入口并启动独立世界；仅看到 Gradle BUILD SUCCESSFUL 不算世界启动通过。

| 目标 | 构建/包 | 客户端 | 独立服务端 |
|---|---|---|---|
| 1.20.1-fabric | 通过 | 入口与图集通过 | 世界就绪、正常保存退出 |
| 1.20.4-fabric | 通过 | 入口与图集通过 | 世界就绪、正常保存退出 |
| 1.21.1-fabric | 通过 | 入口与图集通过 | 世界就绪、正常保存退出 |
| 1.21.1-neoforge | 通过 | 入口与图集通过 | 世界就绪、正常保存退出 |
| 1.21.11-fabric | 通过 | 入口与图集通过 | 世界就绪、正常保存退出 |
| 1.21.11-neoforge | 通过 | 入口与图集通过 | 世界就绪、正常保存退出 |
| 26.1-fabric | 通过 | 入口与图集通过 | 世界就绪、正常保存退出 |
| 26.1-neoforge | 通过 | 入口与图集通过 | 世界就绪、正常保存退出 |

最老服务端首次运行停在 EULA；用户已明确回复“同意并继续测试”，授权八个独立测试服务端设置 eula=true。随后该目标已完成公共入口、世界启动和 stop 正常退出。测试服务端只监听 127.0.0.1，端口由系统分配，存档位于各目标独立目录。
原始日志保留在 .local/configure.log、.local/build.log、.local/client-<id>.log、.local/server-<id>.log。

## 门槛

P1 骨架八目标构建、发布包检查、客户端与独立服务端启动已全部通过。本记录所在的独立骨架检查点使用本地标签 skeleton-p1 标记。没有配置远端或发布模组。

以上是迁移前的骨架检查点记录；用户随后已授权完整业务迁移。旧存档额外兼容、跨加载器联机和发布范围仍按 P0.7 讨论，不能把骨架通过当成这些功能已实现。

## IDEA 导入修复（2026-09-11）

原检查只覆盖 gradlew.bat 环境，IDEA Tooling API 会覆盖 user.home，导致 C 盘路径检查失败。现在生成本机 gradle.properties，同时设置 JVM 启动参数与 systemProp 用户目录；IDEA 使用 GRADLE_LOCAL_JAVA_HOME 指向本地 Java 25。

通过独立 Java 21 客户端调用 Gradle Tooling API，未经过 gradlew.bat：八子项目模型导入通过，verifyEnvironment 与八目标 build 通过（12 秒，58 项任务）。缓存 E:/gr123，JDK/用户目录/临时目录均为 D 盘。日志：.local/idea-import-probe.log。此验证使用同类工具接口，不代替人工点击 IDEA UI。

## 完整业务移植验证（2026-09-12）

骨架先提交为 `3cef41f`；固定迁移输入为原工程 `f9213db8408748695f3f31214ecc507ce25fc14a`。原工程保持干净，只读取跟踪文件及已有测试截图，未打开玩家存档。

### 共同证据

- `docs/migration-source.json` 固定输入清单；5331 个规范资源与建模文件 SHA-256 与原提交一致；Git 暂存区字节也逐一核对通过，属性禁用这些文件的换行转换。Fabric 模型平移和旧数据目录转换只写构建目录；1.21.1 NeoForge 只去除新版模型加载器字段。
- 八目标完整业务构建、配时和目录规则已通过 `.local/migration-all-build.log`。最终正常发布包检查以本节最终记录为准，测试构建不能用于发布。
- 每个客户端检查 26276 个实际烘焙状态，覆盖四向、安装平移、柜体边界、实际 PNG 像素与灯面亮度、数字/连线顶点、界面控件和滚动。资源枚举的总状态 26296 还包括非信号设施，二者统计口径不同。
- 三个旧版 Fabric 通过原生 Indigo 变换栈再次发射真实模型，逐面验证满亮、漫反射和环境遮蔽；未使用模拟材质实现。日志 `.local/migration-final-fabric-lighting.log`（1.21.1）与 `.local/migration-old-lighting-final.log`（1.20.1、1.20.4）。
- 原 GameTest 断言复用至全部目标：安装拆卸、生存扣除/掉落、控制周期、黄闪、实体和目录序列化、旧字段映射、权限/过期/修订冲突、长方案原子保存。旧游戏版本的原生测试假玩家始终报告创造模式，因此生存测试改用真实 ServerPlayer；未据此更改生产掉落机制。

### 实际运行矩阵

| 目标 | 游戏测试 | 完整客户端 | 真实 TCP 上传/下载 |
|---|---|---|---|
| 1.20.1-fabric | 8 项通过 | 通过 | 通过 |
| 1.20.4-fabric | 8 项通过 | 通过 | 通过 |
| 1.21.1-fabric | 8 项通过 | 通过 | 通过 |
| 1.21.1-neoforge | 8 项通过 | 通过 | 通过 |
| 1.21.11-fabric | 9 项通过 | 通过 | 通过 |
| 1.21.11-neoforge | 9 项通过 | 通过 | 通过 |
| 26.1-fabric | 9 项通过 | 通过 | 通过 |
| 26.1-neoforge | 9 项通过 | 通过 | 通过 |

游戏测试日志：`.local/migration-real-survival.log`、`migration-1204-gametest.log`、`migration-modern-regression.log`、`migration-game-matrix.log`。最后一个日志记录 26.1 通过和当时旧版本失败；旧版本后来由前两个日志的实际重跑结果替代，不能将整份历史失败日志称为成功。

客户端完整矩阵日志：`.local/migration-full-client.log`、`migration-latest-client.log`、`migration-fabric-client.log`。截图与最新客户端复跑见 `migration-capture-modern-final.log`、`migration-capture-legacy-final.log`，旧背景修复再跑见 `migration-background-final.log`。

联机日志：`.local/migration-network-final.log` 的 1.21.11 NeoForge 和 `migration-network-remaining.log` 的其余七目标。独立 Java 客户端、服务器通过本机 TCP 连接，客户端实际 EditorSession 上传 384 阶段的多块正文，服务器比较完整方案及开关后重新打开页面，客户端验证重新下载内容并正常退出。服务端随后保存世界并正常退出。专用启动器只提取官方 Gradle 任务的启动参数，不替换生产协议。

### 视觉对照与修复

原工程已有 `build/client-tests/screenshots/modern-{0,1,2}.png`；新工程每目标对应的 `build/client-tests/screenshots` 或 `build/legacy-client-tests/screenshots` 使用相同夹具和 GUI 缩放。控制柜、信号灯、目录三个页面逐一对照。主菜单全景属于不同 Minecraft 版本背景，不作为模组面板差异。

实际核对过程中修复了以下问题：旧精灵 getU/getV 的单位分界导致 UV 偏差，改为依据原生 UV 边界插值；1.20.4/1.21.1 父类 Screen.render 重复绘制背景导致面板被覆盖或模糊，限定版本关闭这次重复绘制。截图夹具同时等待资源遮罩消失，先前误抓引导页的截图不再用于验收。

真实进程重启还发现旧版 SavedData 新建对象不自动标脏，未修改过的默认目录没有落盘，导致预设灯组身份重建。已在旧版适配工厂补齐首次保存标记，保持现代原生语义；这一修复通过完整联机保存与新服务器进程读取验证。失败期间只保留和检查独立测试世界，没有触及玩家世界。

### 最终交付检查

八目标磁盘重载已通过：`.local/migration-network-disk-final.log` 的 1.21.11 NeoForge、`migration-network-disk-remaining.log` 的 1.21.11 Fabric，以及 `migration-storage-final.log` 的其余六目标。首次保存修复后，四个旧版均从新服务器进程读回相同方案、预设灯组身份和开关。

26.1 使用按维度和命名空间划分的数据目录，损坏保护通过原生 DimensionType 与 Identifier 规则定位文件，不再使用旧固定路径。损坏文件回归已通过最老 Fabric、基准 NeoForge 和 26.1 双加载器，日志 `.local/migration-corrupt-final.log`；拒绝静默重建，原文件字节未被服务器覆盖，测试结束后已恢复。最终 `build` 全部通过，8 次目录检查和 8 次配时检查通过，93 个任务，耗时 3 分 45 秒；补齐着色器函数注释后增量 `assemble` 通过。日志 `.local/migration-release-final.log`、`migration-assemble-final.log`。

`tools/verify_artifacts.py` 对八个正常 JAR 全部通过：类版本、加载器隔离、中文元数据、规范资源与测试入口排除，日志 `.local/migration-artifacts-final.log`。八包已汇总到 `dist/` 并附 `SHA256SUMS.txt`，复制前后哈希一致。最终原工程 HEAD 未变且工作区干净；Git 暂存区 5331 文件字节与清单一致，完整差异格式检查通过。

CI 已配置从 targets.json 生成矩阵；没有远端运行记录，不声称 GitHub Actions 已实际运行。源代码最大文件 230 行，测试源码最大文件 252 行。Python 工具语法检查通过。

本次保留原序列化机制并验证测试世界保存恢复；未用玩家正式世界做升级或降级实验。不同加载器混连、不同 Minecraft 版本混连、第三方渲染模组组合和远端发布不在本次验收范围。中文输入继续采用原生 EditBox，真实输入法窗口未单独自动化验证。
## 国际化修复（2026-09-12）

配置页标题、按钮、占位提示、开关、目录路径、错误及删除确认已接入中英语言资源。两种语言各 123 个键，键集合和占位符一致；移除不再使用的旧界面键，修复英文物品分组名。用户名称按字面值保留，系统分类按零 UUID 翻译，旧存档名称仍可恢复。

- 八目标首轮 `build` 通过（93 项任务），日志 `.local/i18n-build.log`。
- 1.21.11 NeoForge 真实英文、中文客户端均通过国际化断言、按钮回调、草稿保留及 320×240 控件边界检查，另复用现有 26276 状态客户端回归；日志 `.local/i18n-client-en.log`、`.local/i18n-client-zh.log`。实际渲染截图为 480×255 GUI，英文三页和中文目录截图已检查。
- 1.21.11 NeoForge 独立游戏测试全部 9 项通过，包含真实配置响应的组名结构、分页一致性、错误键、删除确认键与既有保存/存档检查；日志 `.local/i18n-game.log`。
- 目录恢复检查额外验证系统分类历史名称变化不改变组身份、零 UUID 分类仍不可改名；客户端验证用户输入的翻译键形状、百分号和中文名称均保持原样。

截图使用固定界面夹具，不能作为玩家正式世界联机或真实输入法验证。此轮未重跑八目标完整客户端和 TCP 联机矩阵；客户端/服务端需要同时更新，修复前后的快照结构不支持混用。

最终收尾：英文目录页刷新按钮加宽后再次通过客户端断言及截图复验（`.local/i18n-client-en-final.log`）。普通八目标发布构建全部通过，93 项任务，耗时 2 分 25 秒（`.local/i18n-release.log`）；`tools/verify_artifacts.py` 八包全部通过（`.local/i18n-artifacts.log`）。另逐包逐字节核对两份语言资源与当前源码一致，八个正常 JAR 已同步 `dist/`，复制哈希及 `SHA256SUMS.txt` 校验通过。修改的 Java 文件均不超过 500 行，最大 254 行，差异格式检查通过。

## 弃用 API 与警告修复（2026-09-12）

使用当前八目标依赖，通过 `-Xlint:deprecation -Xlint:removal` 展开生产、游戏测试、客户端和联机夹具的诊断。修复前编译通过，但产生 82 条 deprecation 和 53 条 removal 警告；日志 `.local/deprecation-before.log`。迁移后源集编译通过，85 项任务，当次日志未出现 Java 弃用、Gradle Task.project、工具链命令行属性及启动原生访问告警；日志 `.local/deprecation-final-compile-2.log`。该轮未禁用 Java 增量编译，后续 IDEA 构建仍暴露 1.21.1 Fabric 的三条弃用警告，因此不能据此认定完整源码零警告，补验见下文。详细 Java 弃用诊断已加入日常构建。

公开接口迁移覆盖 Fabric 灯面发射和材质、1.20.4/1.21.1 方块实体类型构造器、NeoForge 自动事件总线与点击回调、已有区块查询、真实测试玩家以及模型测试上下文。旧版 `getShape/rotate/mirror` 是游戏要求覆写的入口，仅在 1.20.x 方法上抑制；旧 Fabric 探针必须声明的消费器仅保留失败保护，若生产代码再次调用则断言失败。没有全局关闭弃用检查。

`runGameTestServer -PsignalGameTests --warning-mode fail` 八目标全部通过：四个旧版各 8 项，四个新版各 9 项，共 68 项。新工厂使用真实玩家，保留原生生存模式、掉落和权限逻辑。实际游戏日志的路径、修改时间与通过数记录在 `.local/deprecation-game-summary.json`。外层 Windows PowerShell 调度把 JVM 的 `Picked up JAVA_TOOL_OPTIONS` 提示误当作 NativeCommandError，未保存聚合输出；游戏本身与 Gradle 已正常完成（daemon-24944.out.log 中本轮 BUILD SUCCESSFUL），结果以八份本轮游戏日志为准。

进一步检查本地依赖字节码确认：所有目标的客户端原生 `hasChunk` 恒为真。区块适配保留该预测特例；服务端仍查询区块源，不加载远处区块、不增加高度判定。

八目标 `runClient -PsignalClientTests -PsignalLegacyModelTests --warning-mode fail` 全部通过，82 项任务，耗时 10 分 6 秒；每个目标验证 26276 个实际烘焙状态、灯面发射与遮蔽、模型安装平移、数字/连线以及 GUI 控件，并完成既有截图夹具。日志 `.local/deprecation-client.log`；Java 弃用和本模组 Light0/Light1 uniform 告警均为 0。该轮未额外人工审图，不代表第三方渲染模组组合验证。

最老 Fabric 与 26.1 NeoForge 的 `prepareNetworkLaunches -PsignalNetworkTests --warning-mode fail` 通过，22 项任务，40 秒；生成的服务器/客户端目录和 Java 路径核对通过。日志 `.local/deprecation-network-launch.log`。本轮只验证启动参数生成，没有重跑 TCP 联机业务矩阵。

最终普通 `build --warning-mode fail` 八目标通过，93 项任务，耗时 2 分 8 秒；日志 `.local/deprecation-release.log`。`tools/verify_artifacts.py` 八包全部通过，5331 个规范资源仍与迁移清单一致，含新 `GameTestPlayers` 在内的测试入口均未进入发布包；日志 `.local/deprecation-artifacts.log`。最新正常 JAR 位于 `versions/<id>/build/libs/`，未更新历史汇总目录 `dist/`。修改代码最大 231 行，UTF-8、Python/PowerShell 语法及 Git 差异格式检查通过。

IDEA Problems 面板的独有检查原文未直接取得，因此不声明 IDE 面板已清零。Stonecutter 的 Groovy 脚本提醒已在后续补修中通过官方配置关闭；原版与环境运行日志按实际来源区分，IDEA 刷新 Gradle 后仍存在的红线需按实际检查文字继续定位。

### IDEA 构建日志补修与强制编译复验

用户提供的 16:32 构建日志暴露 1.21.1 Fabric 的三条 `FabricBlockEntityTypeBuilder` 弃用警告。核对该目标实际依赖源码后，将原生 `BlockEntityType.Builder.of(...).build(null)` 分支扩展至 1.21.1，并同步限制旧导入；不改变实体工厂与支持方块集合。通过 `gradle/project.properties` 设置 Stonecutter 官方提示提供的 `dev.kikugie.stonecutter.hard_mode=true`，仅关闭 Groovy DSL 选择提醒。

本轮使用本地初始化脚本 `.local/warning-strict.gradle`，设置 `options.incremental=false`、`outputs.upToDateWhen { false }` 和 `-Werror`，同时传入 `--no-build-cache --warning-mode fail`。因此实际重新编译 Java 源码，资源等未变化任务仍可显示 UP-TO-DATE；未全局抑制弃用诊断。

- 1.21.1 Fabric `runGameTestServer -PsignalGameTests` 通过，8 项游戏测试全部成功，耗时 1 分 41 秒；日志 `.local/warning-followup-game.log`。
- 八目标普通 `build` 通过，93 项任务，耗时 1 分 53 秒；全部八个 `compileJava` 和八个 `compileTestJava` 实际执行，日志 `.local/warning-followup-build.log` 未出现 Java 弃用或 Groovy 选择警告。
- `tools/verify_artifacts.py` 八包全部通过，5331 个规范资源一致，测试入口未进入发布包；日志 `.local/warning-followup-artifacts.log`。本轮发布包仍位于各目标 `build/libs/`，未同步历史 `dist/`。

`Picked up JAVA_TOOL_OPTIONS` 是 JVM 环境参数提示，Problems 报告链接本身也不是编译警告，不通过隐藏输出处理。本轮没有重跑客户端或 TCP 联机矩阵，也未直接检查 IDEA Problems 面板。

## 仅绿灯三秒闪烁（2026-09-12）

单灯三秒闪烁新增关闭、红绿灯、仅绿灯三态，旧 flags 兼容。规则回归逐刻覆盖 0–200 刻的全部灯色、三秒边界和九秒独立提示。

1.21.11 NeoForge 的 `runGameTestServer -PsignalGameTests` 9 项全部通过（`.local/green-blink-game.log`），验证新标志保存、未知位拒绝、原生存档往返和绿灯闪烁次数。`runClient -PsignalClientTests` 通过（`.local/green-blink-client.log`），在三种设备面板通过实际按钮完成三态循环，验证重建界面及九秒开关保持，并通过既有模型、几何和界面断言。已查看本轮 `modern-1.png`，英文三秒模式文案显示完整。

本轮未执行其他版本的游戏/客户端运行矩阵，也未额外执行 TCP 联机回归。

八目标普通 `build` 全部通过，93 项任务，耗时 3 分 57 秒；八次共享规则检查均成功（`.local/green-blink-build-final.log`）。初轮新增测试使用枚举 `values()` 触发 1.21.1 NeoForge 测试类路径缺少 `StringRepresentable`，改为显式四种灯色后完整复验通过，覆盖范围不变。`tools/verify_artifacts.py` 八包全部通过（`.local/green-blink-artifacts.log`），5331 个规范资源一致，测试入口未进入发布包。最新包位于各目标 `versions/<id>/build/libs/`；未更新历史 `dist/`。修改 Java 文件最大 262 行，UTF-8 及 Git 差异格式检查通过。


## 模组身份更名（2026-09-26）

按项目正式命名为 slcat 的城市设施，统一将模组 ID、资源命名空间和 Java 包从 `slcattrafficlights` 改为 `slcatcityfacilities`，显示名更新为“slcat的城市设施 / SLCat City Facilities”。`docs/migration-source.json` 保留上游来源提交，并记录更名后的文件哈希；更名后检查结果以本节为准。该 ID 变更会影响旧世界中的注册表内容，升级旧存档前需先处理 ID 迁移。
