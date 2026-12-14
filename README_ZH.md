# slcat 的城市设施（SLCat City Facilities）

**给 Minecraft 用的中国交通信号设施：信号灯、倒计时、杆件与可配置的信号灯控制柜。**

<p align="center">
  <img src="./assets/readme/hero.svg" width="100%" alt="slcat 的城市设施 —— 点亮绿灯的竖式信号灯与显示 05 的双位数字显示屏">
</p>

本模组把中国路口的一套硬件搬进 Minecraft：用立柱、横杆和连接件自己拼装的信号灯，带倒计时的人行横道信号灯，以及按真实配时方案运行的信号灯控制柜。八个 Fabric / NeoForge 目标共用同一份源码，行为完全一致。

## 包含的内容

**杆件结构** —— 立柱底座、立柱节段、横杆节段、立柱顶帽与接头、细立柱，以及能在单格中心安装双灯的竖杆。

**信号灯** —— 竖式、横式与装在杆上的灯体；倒计时上置或下置的人行横道信号灯；以及独立的双位数字显示屏。

**控制设备** —— 信号灯控制柜、停车场服务器、支持信号灯及停车设备的连接仪，以及打开设备配置界面的配置扳手。

**灯面图案** —— 圆盘、左转、直行、右转、掉头五种图案，配合红、黄、绿、熄灭四种灯色，灯面可选内嵌数字。

**道闸** —— 放主机后用闸杆方块自由接长；同一主机可在自选位置接入 90° 关节并自动变为折臂，关节前后都能延长。只有连续连接的杆会随右键升降，带动态碰撞与防夹；降下后可继续拆装，详见 [道闸说明](docs/BARRIERS.md)。

**车牌与停车场** —— 车牌配置器绑定原版载具；识别器配置入口、出口、识别区和防夹区，多台可共用一根道闸。停车场服务器管理容量、常驻名单、在场车辆和日志。四种显示状态可配置逐行文案、参数及颜色；保留三款外观、模型选择和 5° 旋转，详见 [停车场配置流程](docs/PARKING.md)。

**车辆** —— 全部八个目标都包含双座曜隼 S7 R 和五座优立 S12，支持预览放置、换座、灯窗、中控共享音乐、改装、漂移和计时赛。操作方法见[车辆说明](docs/VEHICLES.md)。

## 实际效果

下面都是 1.21.11 NeoForge 客户端检查留下的真实截图，不是效果图。

<p align="center">
  <img src="./assets/readme/screen-signal.png" width="100%" alt="单灯配置界面：控制柜地址、灯组路径、图案、灯色、内嵌数字、黄闪、九秒提示与三秒闪烁">
</p>

*单灯配置。顶部显示灯体绑定的控制柜与所属灯组路径，下面依次是图案、灯色、内嵌数字、黄闪、九秒提示和三秒闪烁模式。*

<p align="center">
  <img src="./assets/readme/screen-controller.png" width="100%" alt="控制柜配时界面：四个阶段与放行秒、黄灯秒、清空秒和放行灯组">
</p>

*控制柜配时。阶段按顺序运行，每个阶段放行自己的灯组，之后统一应用黄灯与清空间隔。*

<p align="center">
  <img src="./assets/readme/screen-groups.png" width="100%" alt="选择灯组界面：左侧文件夹列表，右侧灯组列表，含新建文件夹、搜索、改名、删除与移动">
</p>

*灯组目录。信号灯加入具名灯组，灯组放在文件夹里，可搜索、改名、移动；配时方案按稳定身份引用灯组，因此整理目录不会破坏正在运行的方案。*

## 信号控制怎么用

1. 先摆好杆件和信号灯，再放置一台信号灯控制柜。
2. 用**信号灯连接仪**依次点击灯体与控制柜两端。要求两端区块已加载、距离不超过 128 格，且你有权限编辑它们。
3. 用**配置扳手**点开灯体，设置图案、灯色、内嵌数字、黄闪、三秒闪烁模式与所属灯组。
4. 打开控制柜编辑**配时方案**：一串按顺序运行的阶段，每个阶段放行一个或多个灯组，时长为 1–600 秒，黄灯与清空间隔各为 1–10 秒。
5. 灯组与文件夹随你整理。改名或移动灯组不会影响已经引用它的方案。

每个灯体各自倒数当前阶段剩余秒数，整个路口与倒计时保持一致。

## 三秒闪烁模式

红灯或绿灯倒计时的最后三秒可以闪烁。该选项有三态，而九秒提示是独立开关。

<p align="center">
  <img src="./assets/readme/blink-modes.svg" width="100%" alt="三种闪烁模式对比：关闭时两灯常亮，红绿灯时两灯都闪，仅绿灯时红灯常亮、绿灯闪烁">
</p>

| 模式 | 红灯最后三秒 | 绿灯最后三秒 |
| --- | --- | --- |
| 关 | 常亮 | 常亮 |
| 红绿灯 | 闪烁 | 闪烁 |
| 仅绿灯 | 常亮 | 闪烁 |

设置随单灯保存，已有存档保留原有配置。

## 支持的目标

每一行都由 CI 构建并检查，工具链按目标固定。

| Minecraft | 加载器 | Java |
| --- | --- | --- |
| 1.20.1 | Fabric | 17 |
| 1.20.4 | Fabric | 17 |
| 1.21.1 | Fabric、NeoForge | 21 |
| 1.21.11 | Fabric、NeoForge | 21 |
| 26.1 | Fabric、NeoForge | 25 |

构建使用的加载器与 API 版本见 [`targets.json`](targets.json)。NeoForge 的构建版本也是安装下限，同一 Minecraft 版本可使用更高版本的 NeoForge。26.1 使用 beta 版加载器。

## 安装

目前还没有 GitHub Release，有两条路：

**从 CI 取包。** 打开[最近一次工作流运行](../../actions/workflows/build.yml)，下载名为 `slcatcityfacilities-<目标>` 的产物，解压取出 JAR。把 `<目标>` 换成上表中的 id，例如 `1.21.11-neoforge`。

**自己构建。** 见下一节。

然后把 JAR 放进 `mods` 文件夹。Fabric 目标还需要 **Fabric API**。Java 版本跟随游戏本身：1.20.1 和 1.20.4 用 17，1.21.1 和 1.21.11 用 21，26.1 用 25。

## 从源码构建

需要本机可用的 JDK 17、21、25，以及用于校验脚本的 Python 3。

```powershell
.\gradlew.bat --version
.\gradlew.bat build --console=plain
```

`build` 会编译所选目标的共享源码，并运行共享的配时与目录规则检查。只处理某个目标时，在任务前加目标 id：

```powershell
.\gradlew.bat :1.21.11-neoforge:build
.\gradlew.bat :1.21.11-neoforge:runClient
.\gradlew.bat :1.21.1-fabric:runServer
```

发布包输出到 `versions/<id>/build/libs/`，运行目录位于 `versions/<id>/run/client` 或 `run/server`。默认编辑目标是 `1.21.11-neoforge`。

## 校验一次构建

带测试的构建不算发布构建。跑过任何测试后，都要重新执行普通 `build` 和产物检查再取包。

```powershell
python -X utf8 tools/verify_artifacts.py 1.21.11-neoforge
python -X utf8 tools/verify_network.py 1.21.11-neoforge
python -X utf8 tools/smoke_client.py 1.21.11-neoforge
python -X utf8 tools/smoke_server.py 1.21.11-neoforge
```

额外的回归检查按需启用：

```powershell
.\gradlew.bat :1.21.11-neoforge:runGameTestServer -PsignalGameTests
.\gradlew.bat :1.21.11-neoforge:runClient -PsignalClientTests
.\gradlew.bat :1.20.1-fabric:runClient -PsignalLegacyModelTests
```

客户端检查会烘焙真实模型，比对像素光照、数字与连线几何和界面操作，并保存截图。`smoke_client` 检查真实入口与图集后关闭它启动的窗口。`smoke_server` 要求运行目录已有 EULA 同意记录，使用本机地址、临时端口与独立 `skeleton-smoke` 世界，检测就绪后发送 `stop`；它不适合管理玩家正式服务端。1.20.x 和 1.21.1 使用 `signalLegacyModelTests`，更新的客户端使用 `signalClientTests`。

八目标完整构建共 93 个 Gradle 任务。当前版本的实测范围与日志记录在 [docs/VERIFICATION.md](docs/VERIFICATION.md)。

## 目录结构

| 路径 | 内容 |
| --- | --- |
| `targets.json` | 八个目标的 Minecraft 版本、加载器、Java 工具链与精确的加载器/API 版本。 |
| `settings.gradle`、`stonecutter.gradle` | Stonecutter 0.9.7 目标与编辑基准。 |
| `fabric-legacy.gradle`、`fabric-modern.gradle`、`neoforge.gradle` | 三类加载器构建流程。 |
| `build-logic/` | 共享的编译、元数据、运行与检查约定。 |
| `src/main/java` | 共享业务逻辑；平台 Java 适配也在同一源集内按条件隔离。 |
| `src/main/resources` | 5354 个规范资源与建模文件，哈希记录在 `docs/migration-source.json`。 |
| `platform/` | 加载器元数据与旧版渲染着色器。 |
| `tools/` | Python 校验、冒烟与素材导入脚本。 |
| `docs/`、`specs/` | 架构、安全、风格、验证记录与迁移规格。 |

## 开发环境

启动器会用 `gradle/project.properties` 加本地不提交的 `.local/environment.json`，生成同样不提交的根 `gradle.properties` 与 `.gradle/config.properties`。首次建立或修改该文件后先运行一次 `.\gradlew.bat --version`；之后 IDEA 可直接导入或构建，命令行仍使用 `gradlew.bat`。

<details>
<summary>本地环境文件与 IDEA 配置</summary>

```json
{
  "gradleUserHome": "E:/gr123",
  "java17": "E:/path/to/jdk17",
  "java21": "G:/path/to/jdk21",
  "java25": ".local/jdks/zulu25.36.205-ca-jdk25.0.4.1-win_x64",
  "proxy": "http://127.0.0.1:7897"
}
```

`proxy` 可置空以直连。启动器不改系统环境变量。Gradle 分发包、依赖、守护进程与本地库缓存写入 `gradleUserHome`；JVM 临时目录、`user.home`、`APPDATA`、`LOCALAPPDATA` 都留在工程的 `.local/` 内。

IDEA 的 Gradle JVM 使用 `GRADLE_LOCAL_JAVA_HOME`（来自 `.gradle/config.properties`），Gradle User Home 使用上面的目录。共享属性请改 `gradle/project.properties`；根 `gradle.properties` 是生成文件，不要直接编辑，也不要运行保留的上游批处理。

`.run/` 里有覆盖八个目标的客户端与服务端运行配置，通过对应 Gradle 任务启动，具备完整运行类路径，并用 `$PROJECT_DIR$` 解析路径，换机器也能用。首次打开项目后若列表未刷新，重新加载 Gradle 项目。

</details>

## 兼容性与限制

- 只针对上表列出的精确 Minecraft 版本，不存在版本区间。
- Fabric 目标需要 Fabric API，NeoForge 目标无需额外依赖。
- 方案至少保留一个阶段。阶段时长为 1–600 秒，黄灯与清空各为 1–10 秒；阶段数量由传输预算限制，不是业务上限。
- 灯体只能与 128 格内的控制柜连接，且两端区块都需加载。
- 灯组名称须为 1–64 个可见字符，且在所属文件夹内唯一。
- 界面文本提供简体中文与英文。灯组、文件夹名称是自由文本，不参与翻译。
- 编辑要求对两端都有权限；服务端会重新校验每次改动，并以可翻译的消息回报失败。

## 许可证

以 **GNU Lesser General Public License v2.1** 发布，全文见 [LICENSE](LICENSE)。

构建过程还会把上游 MultiLoader 模板的 CC0 归属声明（位于 [`licenses/`](licenses)）一并打包进每个 JAR 的 `META-INF/licenses`。

## 延伸阅读

- [架构规范](docs/ARCHITECTURE.md) —— 模块边界、共享源集与按加载器适配。
- [验证记录](docs/VERIFICATION.md) —— 实际跑过什么、在哪个目标上跑、日志在哪。
- [迁移行为对照](docs/MIGRATION-BASELINE.md) —— 与原 NeoForge 版本的行为对比。
- [安全规范](docs/SECURITY.md) 与 [风格规范](docs/STYLE.md) —— 参与开发的约定。
- [多版本迁移规格](specs/001-multiloader-migration/requirements.md) —— 需求、设计与任务清单。
- [模板来源](TEMPLATE.md) —— 当前构建结构的上游工程。

原 NeoForge 工程保留在同级 `slcattrafficlights-template-1.21.11`，行为基线为 `f9213db8408748695f3f31214ecc507ce25fc14a`。本机验收的八个 JAR 已汇总到 `dist/`，附 `SHA256SUMS.txt`（该目录不提交）。

---

[English](README.md)
