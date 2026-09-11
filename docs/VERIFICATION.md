# 骨架验证记录

日期：2026-09-11。范围：模板、八目标无业务骨架，不是迁移功能验收。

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

本轮到骨架为止；后续应先建立基线行为对照，得到迁移授权后再进入 P2。旧存档额外兼容、跨加载器联机和发布范围仍按 P0.7 讨论，不能把骨架通过当成这些功能已实现。

## IDEA 导入修复（2026-09-11）

原检查只覆盖 gradlew.bat 环境，IDEA Tooling API 会覆盖 user.home，导致 C 盘路径检查失败。现在生成本机 gradle.properties，同时设置 JVM 启动参数与 systemProp 用户目录；IDEA 使用 GRADLE_LOCAL_JAVA_HOME 指向本地 Java 25。

通过独立 Java 21 客户端调用 Gradle Tooling API，未经过 gradlew.bat：八子项目模型导入通过，verifyEnvironment 与八目标 build 通过（12 秒，58 项任务）。缓存 E:/gr123，JDK/用户目录/临时目录均为 D 盘。日志：.local/idea-import-probe.log。此验证使用同类工具接口，不代替人工点击 IDEA UI。
