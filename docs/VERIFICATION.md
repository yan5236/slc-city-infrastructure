# 验证记录

## 标牌局部对齐、自动间隔与父子节点（2026-10-26）

- 修改前工作区已保存为 `9f936ab`（跨格结构碰撞及对应验证记录）。本轮只扩展标牌草稿、排版及编辑器工具，不更改实体安装规则。
- `.local/sign-layout-final-checks.log`：1.21.11 NeoForge 的 85 项新增排版/父子断言、原有 705 项标牌规则和普通 JAR 生成通过；1.20.1 Fabric 的共享代码编译通过。覆盖六向相对对齐、旋转边界、自动/指定水平及垂直空隙、锁定/越界原子拒绝、父子循环拒绝、复制绘制顺序与身份重映射、重复插入模板、删除保留后代和撤销。
- 真实桌面客户端日志 `.local/sign-layout-ui-desktop.log`，专用存档 `versions/1.21.11-neoforge/build/client-tests/saves/sign-layout-review-1793007511577`；未打开玩家制作存档。实际通过 Windows 鼠标点击图层全选、垂直居中、水平自动间隔、输入 80 像素、建立父子、单选父节点拖动、保存与世界右键重开。自动布局固定首尾 X=170/800，两处边缘空隙均 155；指定间距后 X=170/410/650，两处空隙均 80。三层 Y=150，未被搬至牌面中心 Y=256。
- 同一真实会话中，单选父节点后拖动 40×30 屏幕像素，两个子节点位移完全一致；点击保存后的服务端文档与草稿相同，右键重开后身份、父关系和几何逐字段一致。再次单独下移子节点「出口」，点击水平居中，其 X 与父节点相等且不等于牌面中点 512，父节点与兄弟层保持不变；随后再次保存并正常退出，游戏日志确认全部维度保存。
- 截图与对应 JSON 位于 `.local/sign-layout-ui-qa/`；重点为 `04-local-alignment.png`、`05-auto-spacing.png`、`08-fixed-spacing.png`、`10-parent-tree.png`、`12-parent-drag.png`、`15-reopened-tree.png` 和 `19-child-center.png`。Windows.Graphics.Capture 出现 `FrameArrived timed out` 后，改用 Minecraft F2 与系统屏幕捕获查看实际窗口，不以失败截图冒充验收。最初沙箱/旧 Gradle 守护进程的客户端未能被桌面工具识别；实际鼠标验收使用独立 `--no-daemon` 桌面客户端。
- `.local/sign-layout-client-final.log`：最终客户端控件回归通过，包含新增真实按钮/数值框回调、父节点数值移动及单个父子整组禁用间隔工具；原有 26276 个烘焙状态检查通过，320×240 和 480×255 两组共 18 张截图完成并自动退出。本轮查看小窗口属性页与图层页，工具仍可滚动访问、无重叠，画布工作区保留；实际鼠标操作采用 640×450 GUI 尺寸。
- 交付前 `.local/sign-layout-delivery.log` 再次确认 85+705 项规则、普通 JAR 和 1.20.1 Fabric 编译通过。新包位于 `dist/sign-editor-layout-20261026/`，SHA-256 为 `701ceb5768432f677c734e728adcf5be272ae03d829986ad593917bbce473a3a`；逐包确认层级与排版类、本地化文案存在，未包含测试/截图夹具，复制前后字节一致。仅生成本轮实测的 1.21.11 NeoForge 普通包。
- 未重跑全部八目标安装包、多人并发或跨版本存档加载；真实鼠标验收限 1.21.11 NeoForge。本轮构建提示现有 JDK 25 安装无效，未修复环境或宣称完成 26.1 验证。父子关系沿用绝对坐标，显隐与锁定是各层独立属性，锁定子层不会跟随父变换。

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

## 道闸接入（2026-09-26）

直杆与折臂两款已接入共享注册、创造物品栏、原生右键交互、40 刻动画、分格碰撞和防夹。两款机箱统一橙色，杆底改白；折臂两根 15° 斜撑及远端水平运动保留。模型源、外置纹理及工作区原资源包已同步修色。

本轮已运行：

- `tools/verify_barriers.py`：两款内嵌/外置 PNG 一致，逐面确认橙色机箱和白色杆底，骨骼数量、局部旋转和四个动画契约通过。
- `tools/verify_resources.py`：17 个注册方块、17 件物品、26305 个方块变体和 5215 个模型及纹理链路通过。
- 1.21.11 NeoForge `runGameTestServer -PsignalGameTests`：10 项全部通过。新增回归通过真实物品与 BlockState 右键分派验证四向放置、扣物品、拒绝覆盖、权限、上半机箱、杆件不触发开关、途中反向、实体远端阻挡/开启通行、防夹及拆除；64 台道闸通过原生计划刻同时完成升起，终点没有待执行机箱刻，所有机箱无 ticker。日志：`.local/barrier-game-final.log`。
- 1.21.11 NeoForge `runClient -PsignalClientTests`：328 种道闸姿态通过真实客户端顶点缓冲的 UV、法线、环境光和可见角点碰撞覆盖检查；原 26276 个烘焙状态、数字/连线和 GUI 检查通过。日志：`.local/barrier-client.log`。Blockbench 中另查看了修色后的两款实际预览，它们不作为游戏内截图。
- 八目标 `check` 全部通过，同时运行 1.21.1、1.21.11、26.1 NeoForge 普通 `build` 成功，79 个任务，无新增编译告警。日志：`.local/barrier-release-final.log`。
- `tools/verify_artifacts.py 1.21.1-neoforge 1.21.11-neoforge 26.1-neoforge`：5354 项制作源/规范资源哈希一致，三个发布包均含道闸类及资源，Java 版本正确，无测试入口或 bbmodel。正式包仍位于对应 `versions/<id>/build/libs/`。

环境限制：当前会话默认命令沙箱初始化出现 Windows ACL 错误，共享 `E:/gr123` Wrapper 锁也拒绝写入。本次使用现有 Gradle 程序及复制到 `.local/barrier-gradle` 的独立缓存完成上述检查，没有改写 ACL。Fabric 1.20.1/1.20.4/1.21.1/1.21.11 的 `remapJar` 报输出 JAR 不可写；26.1 Fabric 的 `jar` 报 `ReadOnlyFileSystemException`。临时独立 JAR 最小复现也失败，`Files.isWritable` 对当前目录返回 false，因此 **Fabric 发布打包未通过，不能把编译通过当作可发布包**。诊断日志：`.local/barrier-all-build.log`、`.local/barrier-release.log`。在正常写权限的环境可重新运行普通 `build` 与产物校验。

未验证：大量道闸同屏的 FPS、不同硬件上的性能上限、各版本完整客户端/游戏运行矩阵、新增道闸的多人 TCP/跨区块卸载重载专项测试。64 台服务端调度回归不等于任意数量或任意显卡都不卡。放置数量不设人为上限，但单根长度固定，需预留真实升降空间，细节见 `BARRIERS.md`。

## 可拼装道闸修正（2026-09-26）

本节取代上节“单根长度固定”的行为说明；上节固定模型、固定扫掠范围和 64 台旧模型回归不作为可拼装版本的性能证据。

主机物品现在只放机箱，另用闸杆方块逐格连接；断链截断驱动范围，完全降下后还原可编辑方块。折臂主机支持玩家决定单个关节的位置，近端抬起、远端保持水平。运动使用实际杆链几何、分格碰撞及长杆中间姿态检查。静止连接第一节时补齐轴心至格边界的短连接段。活动占位格保存带身份的主机引用和杆件还原凭据。

本轮已运行的核心证据：

- `tools/verify_barriers.py`：两款制作源与 PNG 一致；新增检查确认实际闸杆上下表面为白色、主机物品图标无固定长杆。
- `tools/verify_resources.py`：19 个注册方块 / 19 件物品、26313 个方块变体、5219 个模型及纹理链通过。
- 1.21.11 NeoForge `runGameTestServer -PsignalGameTests`：10 项全部通过。24 条真实物品拼装杆链覆盖两种主机、四个朝向与 1/7/13 格长度；验证连续连接、折臂关节、断开后段不动、编辑权限、原生实体碰撞、防夹、途中反向、存档载入继续运动、降下还原及拆主机后归还全部杆件。另验证中段拆除、多个关节拒绝、首刻前取消、建筑阻挡不覆盖、障碍移除继续，以及九格折臂通过原生计划刻完整抬起。日志 `.local/modular-barrier-game-final.log`。
- 1.21.11 NeoForge `runClient -PsignalClientTests`：328 个九格直杆/折臂姿态通过实际渲染缓冲 UV、法线、环境光和碰撞覆盖，额外检查空主机无杆件提交、折臂远端始终水平；原设施与 GUI 客户端检查通过。日志 `.local/modular-barrier-client-final.log`。

定位并修正过的失败：新闸杆最初继承 FacilityBlock，被信号灯安装规则错误识别为灯具支架，现改为独立 Block。早期防夹测试把实体放在当刻新加载但尚未开始跟踪实体的远处区块，现移到测试区已跟踪区块，先断言实体进入真实空间索引，再执行防夹。旧版生成规则不接受全限定 Shapes.rotateHorizontal 调用，已沿用项目的导入方式。

未验证：多人 TCP、真实区块卸载/重载全流程、各目标客户端运行矩阵、超长杆与大量同屏 FPS。存档 loadStatic 回归不等于真实区块卸载重载验证。每个活动占位格每秒检查归属，超长杆还增加防穿透细分，不声称任意长度或任意数量都不卡。

最终复验（含短连接段）：以上游戏测试与客户端测试在最终源码上重跑通过；客户端另验证四向短连接段的真实顶点/碰撞覆盖。八目标 `check` 全部通过，无新增编译告警；1.21.1、1.21.11、26.1 NeoForge 普通 `build` 成功。`tools/verify_artifacts.py 1.21.1-neoforge 1.21.11-neoforge 26.1-neoforge` 核对 5364 项资源/制作源哈希，三个包均包含 BarrierAssembly、BarrierRodBlock 等新实现且不含测试入口。

当前 1.21.11 NeoForge 包为 `versions/1.21.11-neoforge/build/libs/slcatcityfacilities-1.21.11-neoforge-1.0.0.jar`，3035108 字节，SHA-256 `2cb9128fbd5972b3e7176cdec78ed99c9fd9abbea66658d71cda486677c21b7c`。构建日志：`.local/modular-barrier-build.log`、`.local/modular-barrier-release.log`。本轮 Fabric 1.20.1/1.20.4/1.21.1/1.21.11 的 remapJar 仍报输出 JAR 无法写入，26.1 Fabric jar 报 ReadOnlyFileSystemException；因此五个 Fabric 发布包均未通过，不能用编译成功代替发布成功。最终 `git diff --check` 与新增生产文件 UTF-8 / 500 行检查通过。


## 可拼装道闸外观修复（2026-09-26）

用户游戏截图暴露了前轮验证的缺口：UV 在范围内并不代表原纹理比例正确。旧实现将整根源杆的红纹缩到每格，半格连接段再压缩；关节没有复用原金属构件。本轮按源纹理每模型单位两个纹素裁切，四格相位连续，半格连接段同尺度。静止连接段改走区块模型以统一光照，内部重复端面剔除。折臂恢复制作源的销轴、双侧夹板、两根 15° 斜撑及可延长平行连杆，独立关节和活动总成都使用折臂源金属纹理。

- `tools/verify_barriers.py` 通过：在原制作源一致性之外，逐采样比较四种杆节相位、半格连接段与原杆面的 UV 和实际红纹比例。
- `tools/verify_resources.py` 通过：19 个方块 / 19 件物品、26377 个变体、5237 个模型及纹理链路。
- 1.21.11 NeoForge 游戏回归通过（`.local/barrier-visual-game.log`）：新增真实放置纹理相位、静止连接段切换和降下恢复检查，原杆链拼装、升降、折臂、障碍、防夹和存档回归继续通过。
- 1.21.11 NeoForge 真实客户端通过（`.local/barrier-visual-client.log`）：328 个姿态，分别验证杆面/金属批次、真实缓冲中的纹素比例、端面数量、局部斜撑旋转、独立关节和碰撞覆盖；原设施与 GUI 检查继续通过。
- 将真实客户端提交顶点导出后投影，人工检查 `.local/barrier-visual-preview.png` 和 `.local/barrier-joint-preview.png`：长条红纹、金属夹板和斜撑、45°/90° 折臂外观符合本次修复目标。这是顶点投影检查图，并非游戏内截图；游戏现场光照、接缝最终观感与同屏 FPS 尚未人工验收。

最终发布复验：八目标 `check` 全部通过，1.21.1、1.21.11、26.1 NeoForge 普通 `build` 成功（79 项任务，4 分 53 秒，`.local/barrier-visual-release.log`），无新增编译告警。三个发布包通过 `tools/verify_artifacts.py`，5383 项资源/制作源哈希一致，包含新的 BarrierHingeBlock 且不含测试入口。1.21.11 NeoForge 最新包 SHA-256 为 `edf3d624a53286842f4cc0f568ca072538e52478ee7b84379bf7b22e0d4f028a`；此前可拼装版本的包哈希已被本次更新取代。新增/修改道闸 Java 与工具文件均不超过 500 行，UTF-8 和 `git diff --check` 通过。Fabric 发布打包仍沿用上节记录的环境限制，本轮不声称完成 Fabric 发布包。


## 2026-09-26 统一道闸主机、连续条纹与 NeoForge 裁剪修复

本轮先在修复前源码运行 `:1.21.11-neoforge:runGameTestServer -PsignalGameTests`，10 项通过（`.local/barrier-review-before.log`）。结合用户确认未使用旧折臂主机，定位为 `assemble` 对直杆主机的关节限制；不是折臂动画失效。现在两个旧注册均接受直杆或单关节，物品栏只展示统一主机，旧折臂主机掉落也归一化。

用本轮开始时的导入器在内存生成 20 格杆链，实际 PNG 采样复现完整白间隔为 6 或 10 模型单位，红纹为 6 单位：64 单位源杆含端部留白，不能当作完整周期反复铺设。现裁切 12 单位周期，三个杆节循环，保留第四状态兼容旧存档。`python -X utf8 tools/verify_barriers.py` 核对实际静态模型两侧跨 20 格的红纹和白间隔，完整段均为 6；源 PNG、杆顶底色、主机图标及每单位两纹素检查全部通过。

本地 NeoForge 源码确认 `BlockEntityRenderDispatcher` 在提取渲染状态前额外用 `getRenderBoundingBox` 做视锥裁剪，默认只有主机格，`shouldRenderOffScreen` 不能绕过这一层。现在使用包含杆长、关节及插值姿态的有限包围盒。Context7 官方文档查询未命中该版本接口，接口签名与调用顺序以本地已构建依赖源码核实。

已运行：

- `.local/barrier-review-after-game.log`：全部 10 项 GameTest 通过。道闸扩展到 40 条真实物品拼装链，两个旧主机分别覆盖 1/7/13 格、四向、直杆/关节、完整升降、断链、存档恢复、权限、防夹和原生计划刻。
- `.local/barrier-review-client-final.log`：真实客户端 328 姿态顶点缓冲、UV 密度、法线、光照及碰撞覆盖通过；每个姿态都检查渲染包围盒包含杆身。原生 `Frustum` 确認高处杆身可见而主机格不可见时，杆件包围盒仍通过裁剪。首次运行发现旧水平检查错误地要求每个纹理分片都长 16，改为检查完整杆节两端后重跑通过；不将那次 Gradle 的成功退出当作客户端通过。
- `python -X utf8 tools/verify_resources.py`：19 个注册方块 / 19 件物品、26377 变体、5237 模型及纹理链通过。注册数量包含用于兼容旧存档的隐藏主机。

未执行：玩家存档中手动转动视角的截图复验、多人 TCP、其余版本实际客户端运行及大规模同屏性能。视锥回归是实际客户端中的原生裁剪断言，不是手动游玩截图。

最终构建：`check :1.21.11-neoforge:build --continue` 成功，八目标 `check` 全部通过（`.local/barrier-review-build.log`）。`tools/verify_artifacts.py 1.21.11-neoforge` 核对发布包资源哈希及测试入口排除通过。本轮只交付 NeoForge 1.21.11 JAR，3052669 字节，SHA-256 `203677d8a4b95c8dd50d99cde626d2c64c1bcf8f46acc32605b4a93f0feb68d8`；其他目标仅完成源码和规则检查，不声称运行或发布验证。


## 2026-09-26 折臂支撑按真实关节连接显示

修正上一轮统一主机时把折臂连杆设为默认显示的回归。运动几何只从实际 `joint` 生成支撑，取消可误用的三参数构造器；静态普通杆检查后方是否连续接主机、前方是否有同向关节，接入/移除关节和断链时双向刷新 BRACED。主机短连接、原生碰撞与落杆归还使用同样条件，关节远端无支撑。利用上半机箱已有计划刻刷新旧版错误支撑，不增加方块实体 ticker 或强制加载区块；长链编辑扫描最坏 O(n²)，超长链编辑性能未验证。

第一轮 `.local/support-fix-game.log` 全部 10 项通过，包含 40 条杆链的四向直杆/折臂升降，以及本轮新增的纯直杆无支撑、关节移除与接回、断链与接回、落杆后支撑范围检查。

环境处理：首次 createMinecraftArtifacts 无法替换正在占用的 NeoForge JAR。现有 JAR 与待生成临时 JAR 的封装字节不同，但 ZIP 中全部条目名称及内容逐一比较一致，故使用 `-x :1.21.11-neoforge:createMinecraftArtifacts` 复用同一依赖，未终止用户游戏或其他进程。JVM 临时目录显式指向项目 `.local/tmp`。


补测上一版错误 BRACED 状态时，发现仅靠邻居传播会在中间状态已正确时提前停止，末端仍残留支撑。已修正为上半机箱归属检查时读取完整静止杆链，逐节按首个关节位置更新支撑，使用已知形状更新避免重复递归；并保留该真实世界回归断言。该清理依赖主机及相关区块已加载，不等同于完整区块卸载/重载测试。

最终结果：`.local/support-fix-game-final.log` 全部 10 项 GameTest 通过，包括 40 条四向杆链和模拟旧版错误支撑状态的自动清理；`.local/support-fix-client-final.log` 的 328 姿态实际顶点/碰撞/视锥检查通过，无关节只提交杆面批次，有关节才提交五金支撑批次。正常 NeoForge 1.21.11 build 与规则检查通过（`.local/support-fix-build.log`）。`verify_artifacts.py 1.21.11-neoforge` 确认 5383 项资源哈希和测试入口排除通过。交付 JAR：3053689 字节，SHA-256 `52c746fd7e56c99513319d6a59798fc97ff6027d74262d9b06f99538638bb443`。本轮未执行手动游戏截图验收、其他目标客户端运行和超长链性能测试。
## 2026-09-27 道闸双侧互斥安装与连杆轴座修复

先将既有多端道闸工作提交为 `469d7a3`，随后实现本节变更。主机正面不变，左右侧首节自动确定杆链方向；运动期间持久化侧别，碰撞、渲染、原安装格和拆除归还共用该方向。另一侧已有首节或运动杆时拒绝物品放置且不扣物品，拆掉首节后可换侧。

源模型原内侧连杆深度到 -3.85，进入外壳 -4.3..4.3 的厚度范围，且缺少根部固定连接。已通过 Blockbench MCP 修改并保存折臂源模型：机构外移 0.5 模型单位，增加横贯两根细杆根部、接入主机的固定轴座。导入器同步制作源及运行资源；固定轴座仅随折臂机构出现，不随抬杆旋转。检查了 Blockbench 关闭、中途和抬起预览及根部双侧放大图；这不等于玩家存档现场截图验收。

- `.local/barrier-mount-game.log`：10 项 GameTest 全部通过，80 条真实物品拼装链覆盖两个兼容主机、四向、左右两侧、1/7/13 格、直杆和折臂；验证互斥且不扣物品、拆首节换侧、存档保持方向、完整升降及拆主机归还。
- `tools/verify_barriers.py` 与 `tools/verify_resources.py` 通过：制作源/纹理一致、红白条纹比例、19 方块/19 物品、26377 变体和 5237 模型引用完整。

首轮无逐案例日志的测试被主动中止，不计入通过；加入进度后确认是批量几何回归耗时，后续完整运行通过。默认沙箱启动 JVM 无输出，最终测试在沙箱外通过项目原有脚本执行。

客户端验证：`.local/barrier-mount-client.log` 的 328 个实际渲染姿态通过，新增断言检查全 41 档的连杆深度位于柜体外、两根连杆根部始终位于固定轴座内、轴座不随动画移动；原 UV、法线、光照、碰撞覆盖及视锥回归继续通过。客户端正常退出，不能将 Blockbench 预览替代这些游戏侧断言。

最终构建：`.local/barrier-mount-build.log` 八目标 `check` 与 NeoForge 1.21.11 `build` 全部通过。`verify_artifacts.py 1.21.11-neoforge` 核对 5383 项资源哈希及测试入口排除通过。交付 JAR 为 `versions/1.21.11-neoforge/build/libs/slcatcityfacilities-1.21.11-neoforge-1.0.0.jar`，3054468 字节，SHA-256 `cba0f64abc6954cc5b1cff66545ac25e9e06b68af63536545a30279f861ba24f`。本轮 Java/Python 修改文件均少于 500 行，UTF-8 与 `git diff --check` 通过。未进行玩家存档现场人工截图复验、其他目标客户端运行、多人/区块卸载专项测试及大规模性能测试；未声称完成 Fabric 发布打包。

## 2026-09-27 反向伸杆保持原轴座与自动短连接重装修复

用户截图确认上一轮虽然保留了机箱朝向，却把反向杆链整体转了 180°，使轴座跑到背面；之前的双侧测试只验证能升降和恢复，没有将机箱正面作为独立位置约束。本节取代上一节关于反向安装位置正确的结论。

现在反向杆链使用深度镜像配合伸杆方向，保留机箱正面的原轴座位置，仅改变左右伸展。静态普通杆、关节和自动短连接新增 mirrored 状态及同源镜像模型；运动渲染、碰撞、落杆归还和孤立占位还原均保留该标记。已有静态链通过原连接刷新迁移，无需移动主机。

截图圈出的自动半截连接杆与机箱上半部共用结构格；创造模式挖掘它不会拆掉主机本体，但旧版丢失该格后没有恢复，普通整节杆便能误放进去。现由主机的上方邻居更新安排一次恢复刻，结构格为空时补回归属；不覆盖现有建筑或物品。普通杆禁止占用主机正上方，即使恰好在恢复前操作也不会放进机箱。旧版已塞进去的整节杆需先拆掉，不静默吞掉它。

已运行 `.local/barrier-front-game.log`：10 项全部通过，保留 80 条四向/左右杆链回归。新增测试通过世界射线实际命中自动半截杆，再调用创造模式原生挖掘入口，断言主机实体仍在；拆剩余杆后尝试往空结构格塞整杆须失败，确认原生恢复刻已排队，执行恢复后重装首节，再验证短连接、轴座位置和完整升降。四向及两侧均覆盖；测试没有将“敲半截连接杆”替换成“拆主机”。

资源检查通过：19 方块/19 物品、26449 个变体、5255 个模型；18 个镜像模型逐项检查前后深度反射，既有红白条纹与源纹理检查继续通过。

客户端 `.local/barrier-front-client.log` 的 656 个实际渲染姿态通过：以主机原始正面为独立基准检查反向杆顶点与静态碰撞位置，保留连杆轴座、UV、法线、光照和碰撞覆盖断言。`.local/barrier-front-build.log` 八目标 `check` 及 NeoForge 1.21.11 `build` 全部通过（4m 52s）。`verify_artifacts.py 1.21.11-neoforge` 确认 5401 项制作源/资源哈希一致，发布包不含测试入口。

新版交付 JAR：`versions/1.21.11-neoforge/build/libs/slcatcityfacilities-1.21.11-neoforge-1.0.0.jar`，3068790 字节，SHA-256 `74a83acec430aa4182b3bcf7352fb847263edc8efc82c5fe4d9deec6f9e386f2`。本次修改的 Java/Python 文件均少于 500 行，差异空白检查通过。未执行玩家存档现场人工截图复验及其他版本客户端运行；本轮修复保留为未提交更改。

## 2026-09-27 车牌识别器与图片模型选择器

先将已有道闸修复提交为 `53a2cce`，再新增本节功能。识别器使用三份原始模型，提供 5° 双向旋转、三种装饰状态、动态中英文屏幕和通用模型切换契约；不接入道闸或红石。用户补充界面要求后，选择页改为独立图片画廊，显示三款模型预览与名称，整张卡片可点击，保留原生键盘和旁白入口。

已执行：

- `.local/recognizer-game-final.log`：完整 11 项 GameTest 通过，覆盖已有信号与道闸回归，以及识别器放置、工具旋转、状态切换、型号请求、非法索引/小数/过期修订、身份替换、存储恢复和拆除。图库完成后 `.local/recognizer-gallery-game.log` 再次通过识别器与默认检查 2 项，新增核对预览快照。
- `.local/recognizer-gallery-clients.log`：NeoForge 1.21.11 英文及 Fabric 1.21.11 中文真实客户端通过；每端识别器 648 种姿态检查模型顶点、UV、碰撞包络及动态文本，已有道闸 656 姿态回归通过。两个客户端各生成四张 GUI 截图，人工查看 `modern-3.png` 确认三张图片卡片及名称正常；小窗口 320×240 控件边界断言通过。
- `tools/verify_recognizers.py`：源模型转换、纹理、空白屏幕 UV、多语言与工具资源检查通过。

未验证：玩家存档现场模型观感、真实 TCP 多人操作、区块卸载重载与大规模同屏性能；其他六个目标没有运行实际客户端。GameTest 使用已有会话入口验证服务端选择请求，不能替代模型工具的真实联网往返验收。

Fabric 发布打包在默认目录及独立输出目录均遇到 ZIP/JAR 写入错误（`.local/recognizer-build.log`、`.local/recognizer-release.log`），本轮不交付或声称完成 Fabric 发布包。运行成功的 Fabric 中文客户端不等同于打包成功。

最终发布检查：`.local/recognizer-gallery-final.log` 的八目标 `check` 与 NeoForge 1.21.11 普通 `build` 全部通过（77 项任务，4m 21s）。`verify_resources.py` 核对 20 方块、22 物品、26457 变体及 5261 模型通过；`verify_artifacts.py 1.21.11-neoforge` 核对 5426 项制作源/资源哈希、113 个业务类和测试入口排除通过。JAR SHA-256：`91591f232a3f6ed8ba0cea99d3eaab00d7d6c1925100617a91077ec4605cd6a5`。新增运行时 Java 文件均少于 500 行，`git diff --check` 通过。新功能保留为未提交更改。


## 识别器 P 标与指示灯修复（2026-09-27）

原导入器将整个屏幕正面改为空白 UV，清除了原 P 标和灯；动态渲染又将 P 作为第一行居中绘制。现仅清空正文，按源 UV 保留一体式和立杆式的图标头部，并跳过这两款的动态 P；物品恢复完整屏幕贴图。源模型与 PNG 未修改，灯保持源素材颜色。

- `tools/verify_recognizers.py`：新增头部几何、原 UV、正文接缝与物品屏幕断言；修复前资源失败，重新导入后通过。
- `.local/recognizer-header-client.log`：NeoForge 1.21.11 英文真实客户端通过识别器 648 姿态、道闸 656 姿态及已有 26276 状态检查。检查原生顶点缓冲、四／五行动态文字数量及禁止重复动态 P。
- `tools/verify_resources.py`：20 方块、22 物品、26457 变体、5261 模型通过。
- `.local/recognizer-header-build.log`：NeoForge 1.21.11 普通 `build` 通过；`tools/verify_artifacts.py 1.21.11-neoforge` 核对 5426 项源资源、113 个业务类及无测试入口通过。

未验证：本次未进入玩家存档进行现场视觉验收，未重跑其他七个目标的实际客户端。客户端 GUI 截图不作为世界中识别器外观的截图证据。


## 识别器灯色随状态切换（2026-09-27）

上一节只恢复静态灯贴图，未实现灯色变化。本次从源 PNG 提取一体式方灯与立杆式圆灯的行轮廓，生成独立可染色灯面，复用现有满亮、无方向光且启用深度测试的渲染层。灯与文字共用待识别黄、通行绿、禁止红的映射，状态仍由原实体右键循环及同步路径提供；源 PNG、P 标与机身不改色。

- `tools/verify_recognizers.py`：方灯位置和 17 行轮廓、圆灯位置和 28 行轮廓、近白采样、深度偏移、原贴图与物品 UV 均通过。
- `.local/recognizer-lamp-client.log`：NeoForge 1.21.11 实际客户端 648 姿态通过，逐顶点断言灯面三态 RGBA、满亮度、无方向光材质以及机身环境光；既有 656 道闸姿态和 26276 方块状态回归通过。
- `.local/recognizer-lamp-build.log`：NeoForge 1.21.11 普通构建和 Fabric 1.20.1 旧渲染接口编译通过。
- `tools/verify_artifacts.py 1.21.11-neoforge`：5426 项源资源、113 个业务类及测试入口排除通过。

未验证：本轮未在玩家存档中目视检查，也未执行真实多人同步往返；其余目标未运行实际客户端。


## 停车场与共用道闸联动（2026-09-27）

装饰识别器基线已在相关检查通过后单独提交为 `e638f55`。本节是联动功能的新证据，之前装饰阶段的“无联动”及未运行网络检查说明不代表当前实现。

- `.local/parking-network-final.log`：NeoForge 与 Fabric 1.21.11 均通过真实 TCP 客户端和独立服务端往返。保留信号灯 384 阶段分块上传下载回归，新增容量、时区、常驻名单分页、识别器方向和逐行颜色保存；服务端正常保存退出后启动第二个进程，从磁盘核对停车档案及模板。
- 同一网络检查启动两个独立客户端账号。观察者必须先看到未修改的识别器，主客户端才获准提交；随后观察者断言原生实体包中的方向和颜色更新，不能以重新进服读初始区块代替实时同步。
- `.local/parking-game-safety.log` 与 `.local/parking-fabric-safety.log`：两加载器真实 GameTest 通过。包括共闸排队与等待不记账、抬杆即入场、对向抑制、恢复通行锁、延迟落杆、落杆中进入防夹区后重新抬杆、掉落物忽略、未加载区块不强制加载、抬杆时拆除识别器保持安全锁；扳手两角与确认保存、过期修订拒绝，车牌编辑/绑定/覆盖/清除通过生产配置请求。
- 档案检查实际写出超过 65535 字节的结构化 NBT，恢复最近一万条日志和车辆分类；原生掉落携带档案标识，复制认领被拒绝，拆除原服务器后恢复在场记录。纯规则检查覆盖最后车位、重复入场、容量下调、管理员删除、无记录出场、腾位重判、模板参数及非法输入。
- `.local/parking-client.log`：NeoForge 1.21.11 英文真实客户端通过识别器 864 姿态、道闸 656 姿态、既有 26276 方块状态、八个停车页面的 320×240 控件边界检查；生成十二张页面截图，检查模板和容量设置页布局。
- `tools/verify_resources.py`：21 方块、24 物品、26465 方块变体、5263 模型通过；`tools/verify_recognizers.py` 的三模型原纹理、图标及灯面检查通过。

- `.local/parking-game-regression.log`：NeoForge/Fabric 1.21.11 各 12 项完整 GameTest 通过，涵盖原信号灯、识别器外观与道闸拼装；新增验证两个共闸识别器可逐个连接替换服务器及替换主机。
- `.local/parking-vehicle-reload.log`：Fabric 重点 GameTest 再次通过，使用原生实体 `ValueOutput/ValueInput` 保存、修改及加载，断言车牌恢复为保存值。
- `.local/parking-fabric-client.log`：Fabric 1.21.11 中文真实客户端通过与 NeoForge 相同的 864 识别器姿态、656 道闸姿态、26276 状态及八个小窗口页面检查。查看本轮 `modern-5.png`、`modern-7.png`，文案四行、逐行颜色、参数按钮、容量和时区均完整显示。
- `.local/parking-final-check.log`：六个其他版本目标与 NeoForge 1.21.11 的 `check` 全部通过，NeoForge 普通 `build` 成功。`verify_artifacts.py 1.21.11-neoforge` 核对 5432 项源资源和 132 个业务类，无测试入口。发布 JAR：`versions/1.21.11-neoforge/build/libs/slcatcityfacilities-1.21.11-neoforge-1.0.0.jar`，SHA-256 `ee33489be756ec58a0d1a9426d688d760e5aa502f8408c449019aea2c79f25ea`。
- `.local/parking-fabric-check.log`：Fabric 1.21.11 独立 `check` 通过；至此八目标均通过编译与共享停车规则检查。新增及修改 Java 文件均不超过 500 行，`git diff --check` 通过。联动实现保留为未提交更改。
- **Fabric 发布包未完成**：`.local/parking-fabric-release.log` 的普通构建再次在 `:1.21.11-fabric:remapJar` 失败，错误为目标 JAR `can't be written`，与装饰基线阶段的问题一致。本轮不交付 Fabric 发布 JAR，不以源码编译、客户端运行或联机通过替代包验证。

证据边界：联机脚本使用真实进程与生产网络通道自动操作，不代表人工鼠标完成所有游戏流程。游戏断言使用隔离测试世界；未验证玩家原有存档现场、任意规模性能、全部原版载具逐种骑乘交互，或所有六个其他目标的真实客户端。旧设备读取沿用原字段，新增停车字段缺失使用默认值；旧模组命名空间迁移不属于本功能。


## 停车识别器默认显示与连接交互修复（2026-09-27）

修复前联动实现已独立提交为 `92e1cd3`。默认待机顶部灯改红色，正文按参考图采用红、绿、绿、红（时间、车牌识别、减速慢行、一车一杆）；允许、拒绝、等待正文保留红绿搭配。完整未修改的旧默认模板自动迁移，任何自定义模板均保留。

连接成功按道闸或停车场服务器显示反馈。持连接仪时通过既有原生连线材质显示两个连接端点，连线不跟随识别器模型旋转。主机统一交互入口让出主副手连接仪，上下机箱无需潜行且不会误触升降。

- `.local/parking-fix-client.log`：NeoForge 1.21.11 真实客户端通过 864 组识别器姿态，逐顶点检查红绿灯色、四行混排及两条连线的固定世界端点；既有信号灯连线、656 道闸姿态、26276 方块状态和小窗口控件检查通过。
- `.local/parking-fix-game-native.log`：NeoForge 停车 GameTest 通过，新增主副手、上下机箱生产 `ServerPlayerGameMode.useItemOn` 路径验证。
- Fabric 原生交互复现了原生进度检查以邻格坐标查询主机碰撞时读取上半机箱动画状态的异常（`.local/parking-fix-fabric-diagnostic.log`）。主机碰撞查询补充实体类型检查后，`.local/parking-fix-fabric-focused.log` 中停车 GameTest 通过。
- `tools/verify_resources.py`：21 方块、24 物品、26465 方块变体、5263 模型通过。

本轮使用隔离测试世界和真实渲染缓冲；未在玩家存档中进行人工鼠标及目视验收，未重新验证多人网络或 Fabric 发布包。

- `.local/parking-fix-fabric-regression.log`：修复后 Fabric 1.21.11 全部 12 项 GameTest 通过，包含 80 组原生物品拼装道闸链。
- `.local/parking-fix-game-regression.log`：NeoForge 1.21.11 全套 12 项中 11 项通过（含停车及 80 组道闸链），信号灯 `signal_mount` 射线被石块命中而失败；该项使用相同代码单独运行后通过（`.local/parking-fix-mount-isolated.log`）。不把此轮全套描述为一次全部通过；未修改无关信号灯放置代码。

- `.local/parking-fix-current-build.log`：NeoForge 1.21.11 普通 `build` 与 Fabric 1.21.11 `check` 通过。`tools/verify_artifacts.py 1.21.11-neoforge` 核对 5432 项资源、132 个业务类及测试入口排除通过；语言资源清单仅更新本次新增的两条设备连接提示。

- `.local/parking-fix-compat.log`：其余六目标 `check` 通过，合计八目标编译与规则检查完成；停车规则覆盖默认四态混排、完整旧默认迁移、自定义模板不变。最终 `git diff --check` 通过。

## 停车设施独立外观（2026-09-28）

- Blockbench MCP 创建并重载 `models/parking/parking_server.bbmodel`：22 个立方体、64×64 图集，模型检查 0 问题；已查看正面、侧面及背面预览。
- 车牌配置器由 Blockbench 逐像素绘制：PNG 实测 32×32、11 色，Alpha 仅 0/255；放大预览使用最近邻采样。
- `tools/verify_resources.py` 通过：21 方块、24 物品、26465 变体、5266 模型；新增独立引用、上下裁切一致性、四向旋转及 PNG 尺寸检查。另检查导出 UV 均位于 0–16、几何位于原碰撞包围范围内。
- `:1.21.11-fabric:processResources :1.21.11-neoforge:processResources --offline` 通过。本轮未启动 Minecraft 进行目视验收，未重新打包发布 JAR；Blockbench 预览不作为游戏内渲染证据。


## 2026-09-28 停车计费

- `.local/parking-billing-final-check.log`：八目标编译和规则检查通过。新增 `ParkingBillingChecks` 覆盖免费/首段/续费边界、滚动封顶与关闭封顶、费率及常驻快照、部分付款、宽限补差、旧档不追收、补票重入保护、切币和提款余额；确定纳秒输入覆盖低 TPS、暂停/恢复及亚毫秒累计。
- `.local/parking-billing-game-all.log`：NeoForge 1.21.11 全部 12 个 GameTest 通过；Fabric 同轮 11 个通过，停车用例发现服务端误用旧显示币种的问题。修复后 `.local/parking-billing-fabric-focused.log` 和最终 `.local/parking-billing-fabric-final.log` 的精确停车用例通过。空跑的筛选日志不计验证结果。
- `.local/parking-billing-neoforge-final.log`、`.local/parking-billing-fabric-final.log`：两加载器实际执行缴费断言。覆盖主手 64 个与副手 36 个分次支付、上下半部、重复点击、目标离区拒付、背包只接收部分余额、不掉落、非所有者取款和有效配置会话越权拒绝、两位小数测试经济接口、服务不可用时保留余额、欠费落杆、付清后成功抬杆才结账、SavedData Codec 保留收入与玩家所有者。另观察原生服务器循环确实推进累计时钟，`time add 24000` 不增加游戏计费时长。
- `.local/parking-billing-client.log`：NeoForge 中文真实客户端通过 13 个停车页面的 320×240 控件边界、语言检查及原有烘焙/渲染检查。已查看 `versions/1.21.11-neoforge/build/client-tests/screenshots/modern-7.png`、`modern-8.png`、`modern-11.png`，分别为收费、首段和收入页；实际截图视口为 480×255。最后的毫秒级时长格式化和草稿币种余额显示修复另经最终编译。
- `verify_resources.py`：21 方块、24 物品、26465 变体、5266 模型及贴图通过。资源清单校正了此前提交中三个停车外观 JSON 的旧哈希，逐字节确认与 HEAD 一致，未改变素材内容。
- `.local/parking-billing-release-final.log`：最终 NeoForge 1.21.11 普通 `build` 通过。`verify_artifacts.py 1.21.11-neoforge` 核对 5433 项清单资源及 140 个业务类，不含收费测试类或其他测试入口。JAR 为 `versions/1.21.11-neoforge/build/libs/slcatcityfacilities-1.21.11-neoforge-1.0.0.jar`，SHA-256 `bc4e65892dc9ea6090913f23aa849480baebc00ebcb60b2bc78ddd21e87ac49f`。

边界：没有接入实际第三方经济模组；使用的是可运行测试适配器。实际单机暂停、停服后重新启动及睡觉操作未单独实机执行，分别有确定时钟、账单/时钟序列化与原生时间指令检查。其他游戏版本已编译并执行规则检查，新增支付流程的真实 GameTest 只在 1.21.11 两加载器运行。外部经济数据库和世界保存之间的崩溃原子性不在同步 API 的保证范围，见 PARKING-ECONOMY-API.md。
# GUI 闲置续期回归（2026-09-28）

- NeoForge 1.21.11 `modern_config` GameTest 通过（`.local/gui-session-game.log`）：重复续期更新活动时间且不累积缓存；停止续期超过 1200 刻仍失效，失去工具权限仍拒绝续期，既有长方案与修订校验通过。
- 真实客户端与独立服务器联机通过（`.local/gui-session-network.log`、`.local/network-1.21.11-neoforge-client.log`）：控制柜页面静置 70 秒后上传 384 阶段方案，重新打开验证完整摘要和运行/黄闪开关一致；既有停车配置联机流程也通过。
- 续期共用于配置页及其子页、模型选择页和车牌页；本轮 70 秒实测对象为控制柜，未逐页面或逐游戏版本运行闲置测试。

## 读卡器与停车卡（2026-09-29）

修改前工作区已提交为 `bd1220b`。本轮复用识别器实体、道闸通行协调和配置会话，增加手动读卡器、独立卡号及管理页面。

- `.local/card-game-neoforge-final.log`、`.local/card-game-fabric-final.log`：1.21.11 两加载器精确停车 GameTest 均实际执行并通过。通过生产配置协议及原生玩家右键覆盖无空卡拒绝、管理权限、原位绑定、请求重试、卡片转交、主副手及上下半部、未登记卡拒绝、严格进出场、免费占位、通行锁序列化、持卡者离区后落杆、模型存档、混接拒绝、注销及 SavedData Codec。
- 初次 Fabric 启动发现注册方块时形状缓存提前访问尚未赋值的注册供应器；改为方块构造时确定读卡器类型，两加载器最终测试通过。早期测试设施放在未活动区块导致道闸不推进，调整到已有测试活动区块的上方后，原生刻循环完成落杆；未以人工调用刻函数替代。
- `.local/card-client.log`：NeoForge 1.21.11 真实客户端通过 1728 组两类设备、六模型、角度及状态渲染检查，包含灯色、碰撞范围、连线及模型页；16 个停车页面通过 320×240 控件边界和中文语言检查。已查看 `modern-17.png`、`modern-18.png`、`modern-19.png` 的读卡器配置、卡片管理和三款模型选择截图。最后的翻页忙碌保护另经最终编译，布局不变。
- `tools/verify_resources.py`：22 方块、26 物品、26473 方块变体、5271 模型及贴图通过；原识别器素材检查通过。生成的停车卡实测 32×32、8 个可见颜色、Alpha 仅 0/255，已查看成图。三款制作源及可重复导入脚本保存在仓库。
- `.local/card-all-targets.log`：八目标 `check` 全部通过，规则覆盖独立卡号、容量共享、免费、重复/无入场拒绝、跨档案、注销释放、保存恢复、旧档兼容、坏档原子拒绝及在场卡阻止切币。
- `.local/card-final-build.log`：最终翻页保护修改后，八目标检查再次通过，NeoForge 1.21.11 普通 `build` 成功。`verify_artifacts.py 1.21.11-neoforge` 核对 5460 项制作源/资源及 144 个业务类，不含测试入口。JAR：`versions/1.21.11-neoforge/build/libs/slcatcityfacilities-1.21.11-neoforge-1.0.0.jar`，SHA-256 `a74bae74ed3cd4d5f0e6df66a87817aa32f7d05e9700e0db00d9d78f5fcbd896`。本次新增/修改 Java 文件均不超过 500 行，最终 `git diff --check` 通过。

证据边界：新卡片流程的原生服务端测试只运行于 1.21.11 两加载器；客户端截图使用页面数据夹具，未进行新卡片流程的独立客户端/服务器多人联机或玩家原存档人工验收。其他版本的依据为编译与规则检查，不能替代实机验证。本轮交付 NeoForge 发布包，未重新交付 Fabric 发布包。

## 停车卡名称与背包绑卡修复（2026-09-29）

- 名称恢复为原物品名，悬浮说明仅显示“已绑定”；旧卡直接读取原标签，无需重新发卡。发卡按玩家背包槽位寻找首张空白卡，包含副手，跳过带卡号或档案引用的卡，并同步物品变化。
- `ParkingCardGameChecks` 新增副手为空时绑定背包第 12 格、跳过已有卡、保留第二张空白卡、无空卡拒绝、名称不变与悬浮说明断言；保留请求去重、权限和通行回归。
- 直接使用本地 JDK 21 和 NeoForge 1.21.11 构建缓存，编译本次三个生产类、卡片 GameTest 与其玩家夹具成功（`.local/card-fix-javac.args`、`.local/card-fix-javac.log`）。资源检查和 `git diff --check` 通过。
- Gradle 启动失败：Windows 套接字 `No buffer space available (maximum connections reached?): bind`；单次 daemon 和 IPv4 重试均未恢复。因此本次没有执行 GameTest、全版本构建、实机界面验证或更新发布 JAR，上节旧版构建证据不能代替本次验证。恢复环境后运行 `tools/gradle.ps1 :1.21.11-neoforge:runGameTestServer -PsignalGameTests -PsignalTestFilter=slcatcityfacilities:parking`。

## 停车卡提示 API 与 IDEA 警告（2026-09-29）

- 修改前工作区已提交为 `4b35881`。停车卡改用 Fabric `ItemTooltipCallback` / NeoForge `ItemTooltipEvent`，移除已废弃的 `Item.appendHoverText` 覆写；继续动态读取旧卡标签，不修改名称或卡片数据。现代版本补充 `@NullMarked` 空值契约。
- 经本地 IDEA MCP SSE 调用 `get_file_problems(errorsOnly=false)`，`ParkingCardItem` 初始有 1 条废弃覆写及 6 条空值契约警告，修改后返回空诊断列表（`.local/idea-card-final.jsonl`）。另检查 `ParkingCards`、`CardAccess`、`ParkingPayments`、`ParkingCardScreen`、`SLCatCityFacilitiesClient`、`NeoForgeEntrypoint`，均返回空诊断；这不是全项目 IDEA 扫描。
- `.local/warnings-check.log`：八目标 `check` 全部通过，本次日志无 Java 编译警告或错误。
- `.local/warnings-clients.log`：1.21.11 NeoForge / Fabric 真实自动测试客户端均通过并正常退出。新增断言通过 `ItemStack.getTooltipLines` 验证空白卡无绑定提示、已有标签的卡片恰好显示一次绑定说明；原页面与模型检查同时通过。
- `.local/warnings-game.log`：1.21.11 NeoForge 精确停车 GameTest 实际执行并通过，包含背包绑卡、空白卡和普通物品无提示、绑定卡提示及既有通行回归。
- 运行日志仍含原版命令歧义、终端能力和 Windows 性能计数器等环境/依赖警告，未通过屏蔽日志处理。其他游戏版本本轮仅有编译及规则检查；未更新发布 JAR。

## IDEA 全项目检查警告清理（2026-09-29）

- 从提交 `1715b46` 的干净基线开始，通过本机 IDEA MCP SSE 对 5,638 个 Git 跟踪的非 PNG/JAR 文件调用 `get_file_problems(errorsOnly=false)`。初次返回 96 条诊断，Gradle 构建使 IDEA 重新分析后又发现 77 条，客户端编译后另有 4 条；逐项处理后最终返回 0 条。最终整轮扫描有 6 次本机套接字 10048 错误，立即单独重试这 6 个文件均成功且零诊断；合并结果保存在 `.local/idea-scan-all.jsonl`，没有未完成文件或超时。该接口只覆盖 IDEA inspections，不覆盖纯格式化差异。
- 为现代目标补全实际可空字段、返回值和覆写参数的 JSpecify 契约；删除未使用参数与导入，简化重复表达式，给可空放置状态加守卫。道闸成功条件改为明确的阻挡谓词，真实世界 GameTest 覆盖其效果。Stonecutter 必需的旧版注释分支在相应类上定点抑制误报；旧版水平旋转辅助类改为全版本可编译源码，数字渲染分支调整括号位置，使旧版代码注释落在现代类作用域内。
- `.local/idea-warning-fix-final-check.log`：八目标 `check` 全部通过（84 项任务）。`.local/idea-warning-fix-barrier-game.log`：1.21.11 NeoForge 精确 `barrier_gates` GameTest 的 1 项注册测试通过，包含 80 条实物拼装杆链。`.local/idea-warning-fix-client.log`：1.21.11 NeoForge 自动客户端通过 656 个道闸姿态、1728 个识别器姿态、16 个停车页面及 26,276 个烘焙方块状态检查，并正常退出。
- 本轮未生成或核验发布 JAR，未人工操作 IDEA 界面；服务端运行日志中的原版/环境警告不属于 IDEA 源码检查结果。

## 过杆立即下降与对侧通行区修复（2026-10-05）

- 原因：`GateTraffic` 在来源识别区和防夹区清空后额外等待 40 刻，读卡路径还把整组通行区纳入当前持卡者等待判定。删除额外倒计时，刷卡与车牌统一只跟踪本次来源识别区；开闸及运动中每刻扫描，空闲仍每五刻扫描。保持原升降速度、整组区域防夹、扫掠碰撞和完全落下后再放行规则。
- `.local/gate-close-before.log`：新增断言先在修复前运行，NeoForge 停车测试于第 72 刻实际失败，信息为“前人到达对面通行区即开始落杆，原侧后人等待不能续闸”。
- `.local/gate-close-neoforge.log`、`.local/gate-close-fabric.log`：1.21.11 两加载器分别实际执行并通过 1 项精确停车 GameTest，包含步行刷卡双向通行、持卡者留在对侧通行区、后人在来源通行区等待、过杆后两刻内已启动下降、杆下停留保护、落杆锁恢复及完全下降。车牌路径覆盖对向识别区不续闸、落杆中进入防夹区后重新抬杆；既有缴费、容量和存档断言同时通过。Fabric 首次用 NeoForge 名称筛选为 0 项，不计通过；最终使用 `slcatcityfacilities:parking_game_tests_verify` 实际执行。
- `.local/gate-close-build.log`：八目标 `check` 全部通过，NeoForge 1.21.11 普通 `build` 成功。`tools/verify_artifacts.py 1.21.11-neoforge` 核对 5460 项制作源/资源、145 个业务类及测试入口排除通过；本次修改的 Java 文件均低于 500 行，`git diff --check` 通过。
- 发布包：`versions/1.21.11-neoforge/build/libs/slcatcityfacilities-1.21.11-neoforge-1.0.0.jar`，SHA-256 `942f3fc380ebe590209b6647877d36a840d4ef8f8bc25b83e83b16242f638517`。

边界：测试通过服务端刻循环和实体位置变更重现选区场景，未在玩家原存档人工行走验收，未重跑真实客户端或多人联机，未生成 Fabric 发布包。紧随者若已经进入防夹区，仍会触发保护；本次缩短的是过杆后的等待，不以强制压杆实现绝对防尾随。

## 现代化 UI 收尾（2026-10-25）

- 保留现有深色窗口、图标、开关、滚动表单及素材网格。停车名单、日志和卡片列表改在 `drawFrame` 绘制背景及文字，操作按钮位于上层；素材搜索同步重置真实控件的滚动与键盘光标，空结果不激活，视图切换与窗口缩放保留有效预览。图层列表跨工具刷新复用，连续 Shift/Ctrl 选择及键盘焦点不再随重建丢失。
- 新增同源 `ModernUiClientChecks`，通过控件/屏幕事件验证搜索从后排缩小到一项、空结果、列表切换、缩放、连续范围选择与 Ctrl 增减。`ParkingClientChecks.verifyCapture` 读回真实 PNG，在每个行内按钮区域查找图标/文字像素，避免仅验证控件存在却漏掉背景覆盖。1.21.11 NeoForge 完整客户端与两种 GUI 尺寸共 64 张截图通过，日志 `.local/modern-ui-fix-client.log`；已目视核对 `sign-ui-15.png`、`sign-ui-18.png` 的详情和注销按钮。1.21.11 Fabric 同源客户端断言及 32 张截图通过，记录在 `.local/modern-ui-compat-clients.log`。
- 1.21.11 NeoForge 独立世界实际完成原生侧接、架高 1→3→1 米保存往返、三乘三牌面边缘拼装及新 UI 输入 -0.6 米横移后保存。九块牌均经服务端确认，场景 JSON 不变，结果 `build/client-tests/sign-support-result.txt` 为 PASS；日志 `.local/modern-ui-world-save.log`。没有打开玩家存档。
- 1.20.1 Fabric 英文真实客户端同源 UI 断言、32 张截图及行内按钮像素检查通过，结果 `build/legacy-client-tests/client-model-test-result.txt` 为 PASS，日志 `.local/modern-ui-legacy-final.log`。复用列表的高度通过受保护尺寸兼容旧 API；旧测试生成器转接 Tooltip 签名，并跳过依赖新版 SubmitNodeCollector 的道闸/识别器专项检查，旧缓冲和 UI 断言仍保留。首轮矩阵曾因旧 API、旧测试适配及生成缓存失败；强制刷新对应生成任务后，1.20.4 Fabric、1.21.1 Fabric/NeoForge 测试源码编译最终通过，见 `.local/modern-ui-legacy-regenerate.log`、`.local/modern-ui-legacy-compile-final.log`。26.1 两加载器测试源码编译在 `.local/modern-ui-compat-clients.log` 通过，未运行其实际客户端。
- 收尾同步更新两份语言资源的可信哈希，`verify_artifacts.verify_source()` 核对全部 5460 项制作源和规范资源通过。通用 `tools/verify_resources.py` 仍在旧的物品目录集合断言失败：它尚未纳入 HEAD 已有的道路标线/标志物品，目录和脚本均非本次 UI 修改内容；本轮没有通过删资源或扩大该旧脚本的修改范围来绕过失败。
- 最终普通构建 `.local/modern-ui-final-check-build.log` 成功：八目标 `check` 与 1.21.11 NeoForge `build` 共 101 项任务通过，各目标标牌规则均为 691 项。`.local/modern-ui-final-artifacts.log` 核对该普通包的 271 个业务类、5460 项源资源、现代 UI 新控件与修复方法存在，且不含测试入口或本地审查探针。JAR 为 `versions/1.21.11-neoforge/build/libs/slcatcityfacilities-1.21.11-neoforge-1.0.0.jar`，18644594 字节，SHA-256 `859ab0304fef2895324c4f8dca6dacc4e88451a6e56183fbb245b10e178df178`。

本轮实际 GUI 客户端覆盖 1.20.1 Fabric、1.21.11 Fabric/NeoForge，独立世界保存覆盖 1.21.11 NeoForge；其他目标完成编译和规则检查，没有进行全部版本人工操作或多人同时编辑验收。仅更新上述 NeoForge 普通安装包，未生成其他目标的新发布包；代码保留为未提交更改。

## 龙门架安装与完整展示地图（2026-10-25）

### 同日追加：跨格实体碰撞

- `.local/sign-collision-red.log` 用原生 `Level.noCollision` 复现两米桁架距起点 1.8 米处没有碰撞；原有射线命中测试不能替代实体移动验证。
- `.local/sign-collision-game-final.log` 的 1.21.11 NeoForge 道路标志 GameTest 通过。新增 `SignCollisionChecks` 覆盖银灰/黑色、四向、0.2/1.2/1.8 米处的世界碰撞查询、玩家正反移动阻挡和顶部承重，并检查旋转移高后更新、原位置无残留、第二格远端选中归属及原生拆除后释放。
- `.local/sign-collision-client.log` 重开专用展示存档，真实客户端玩家在桁架两段正反移动和顶部落下均受阻；原有两米续接、预测与服务端一致、第二格贴牌和六板拼装也通过。本轮 `sign-showcase-result.txt` 为 PASS，已查看新生成的正面截图；未打开玩家正式存档。
- 1.20.1 Fabric 完整服务端回归在原有“右键杆面成功放置牌板: north”处失败，未执行到新增碰撞用例；关闭新碰撞 Mixin 并只运行标牌入口后仍同点失败，证据见 `.local/sign-collision-old-baseline.log`。首次全套调用在确认失败后停止独立测试 JVM，不作为整套通过。
- 使用 `.local/collision-probe.init.gradle` 仅在生成测试源码中定向调用同一 `SignCollisionChecks`，1.20.1 Fabric 与 26.1 Fabric 均实际运行 1 项并通过，见 `.local/sign-collision-cross-targeted.log`。这证明两个碰撞入口生效，不代表旧版完整贴牌回归通过；诊断改写仅位于忽略的构建目录，普通构建不使用该脚本。
- 八目标普通包在中断后续建成功，最终记录为 `.local/sign-collision-eight-build-resumed.log`：117 项任务，各目标均通过 705 项标牌规则。`.local/sign-collision-package-audit.log` 逐包确认碰撞类、Mixin 注册、全部游戏/客户端测试类排除，以及复制前后哈希一致；八包与 SHA-256 清单位于 `dist/gantry-collision-20261025/`，明细为 `.local/sign-collision-package-audit.json`。原展示地图 ZIP 未替换，更新碰撞应使用该新目录中的 JAR。
- 碰撞继续使用现有旋转后包围盒，未实现弦杆、斜撑逐网格碰撞；原点搜索与射线一样限制在查询范围外扩 36 格的已加载区块。多人同时编辑、大量移动实体的性能及其余版本人工游戏验收未重跑。

### 安装与展示地图原验收

- 上述现代 UI 工作在本轮开始保存为独立提交 `592bd57`，随后才修改龙门架。
- 两米桁架使用真实节长和兼容端口定位，重复端口拒绝放置；第二格按实际命中位置安装牌板，并在原生拼组前完成贴合。`SignGantryChecks` 用生产射线覆盖银灰/黑色、四向、正反两端接长、物品消耗、第二格贴牌、无背板三乘二拼装，以及右端部不能误吸到竖向接口造成梁端落差。连同原有回归，`.local/sign-gantry-game-final.log` 的道路标牌 GameTest 全部通过；规则检查为 705 项，包括最低限速下圆弧的真实像素、圆外透明区域、三个独立图层与数字自然比例。
- 新增最低限速 60、70 模板，白色下圆弧是独立覆盖层。交换模板可带测得的文字宽度；旧模板仍兼容。参考门架使用四乘三米牌板和相同许可字体的实际字形比例，避免将文字硬拉宽；图层和安装仍由现有编辑与保存路径管理。
- `.local/sign-gantry-showcase-final.log` 在新建的专用平坦世界执行真实客户端放置包，立即验证两米续接与第二格装牌的客户端预测，再等待服务端确认，实际从牌面四边拼成三乘二连续画布。生成 259 个内置模板展品（覆盖全部现有 230 个图标）、64 个部件展位、黑色和银灰色四车道参考门架；未打开玩家正式存档。
- 正常保存退出后，`.local/sign-gantry-showcase-reopen-final.log` 重新打开该地图，逐一比对全部 259 个模板的完整图层和 64 个部件身份，重新执行原生交互及六视角渲染，结果为 PASS。原生 GPU 截图位于 `versions/1.21.11-neoforge/build/client-tests/screenshots/sign-showcase-0.png` 至 `sign-showcase-5.png`；已目视核对正面、背面、总览、模板区与部件区。固定日间只作用于该展示存档。
- 全展区渲染不再依赖固定 32 张大图缓存；近、中、远按 1024 / 512 / 256 像素采样，实际像素缓存上限为 256 MiB。六个截图点记录约 85～255 MiB，均未超过预算；编辑器最高分辨率及持久化图层不变。此数据不是整场景 FPS 基准。
- `.local/sign-gantry-eight-build.log` 的八目标普通 `build` 全部成功，共 117 项任务；每个目标的标牌规则均为 705 项。八个新 JAR 均逐字节核对全部道路标志运行资源，并检查新安装方法存在、无客户端/游戏测试入口，汇总到 `dist/road-signs-20261025/`。
- `dist/road-signs-20261025/SLCat-Road-Sign-Showcase-1.21.11-NeoForge.zip` 为可用交付包，24276954 字节，包含对应 NeoForge 模组、已保存的地图、说明和六张实机截图，ZIP 完整性检查通过；同目录附八个 JAR 与 ZIP 的 `SHA256SUMS.txt`。

本轮实际世界与保存重开覆盖 1.21.11 NeoForge，其他目标完成普通构建和规则检查，未运行全部版本客户端或跨版本存档加载，也未做多人同时编辑验收。地图的“全部”指当前资源目录，不宣称已经覆盖国标全册。代码与生成夹具入库，存档、截图和交付包沿用本地构建产物管理，不加入 Git。
