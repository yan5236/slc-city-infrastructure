# slcat 的信号灯：多版本骨架

本工程是独立八目标骨架，尚未迁移任何业务源码或素材。原工程保留在同级 slcattrafficlights-template-1.21.11，行为基线为 f9213db8408748695f3f31214ecc507ce25fc14a。

## 本机启动

Windows 首次配置或更新 `.local/environment.json` 后，先运行一次 `gradlew.bat --version`。启动器从 `gradle/project.properties` 和本地环境生成 Git 忽略的根 `gradle.properties` 及 `.gradle/config.properties`；之后 IDEA 可直接导入或构建。命令行仍使用 `gradlew.bat`。

```powershell
.\gradlew.bat --version
.\gradlew.bat build --console=plain
.\gradlew.bat :1.21.11-neoforge:runClient
.\gradlew.bat :1.20.1-fabric:runServer
python -X utf8 tools/verify_artifacts.py
python -X utf8 tools/smoke_client.py 1.21.11-neoforge
python -X utf8 tools/smoke_server.py 1.21.11-neoforge
```

smoke_client 检查真实入口与图集后关闭它启动的窗口。smoke_server 要求运行目录已有 EULA 同意记录，使用本机地址、临时端口与独立 skeleton-smoke 世界，检测就绪后发送 stop；它不适合管理玩家正式服务端。

全部目标见 targets.json，将任务前缀替换为相应 id 即可。版本与加载器不再分别维护工程。
默认编辑目标是 1.21.11-neoforge。发布包位于 `versions/<id>/build/libs/`，运行目录位于 `versions/<id>/run/client` 或 `run/server`。

本机 `.local/environment.json` 已配置 Gradle 用户目录 `E:/gr123`、E 盘 Java 17、G 盘 Java 21 和本工程解压的 Java 25。
该文件不提交；换机器时按下列字段建立本地配置，路径须匹配实际安装：

```json
{
  "gradleUserHome": "E:/gr123",
  "java17": "E:/path/to/jdk17",
  "java21": "G:/path/to/jdk21",
  "java25": ".local/jdks/zulu25.36.205-ca-jdk25.0.4.1-win_x64",
  "proxy": "http://127.0.0.1:7897"
}
```

代理可置空以直连；本机沿用已有代理，不设置镜像。启动器不改系统环境变量。
Gradle 分发包、依赖、守护进程及本地库缓存写入指定 E 盘目录；JVM 临时目录、user.home、APPDATA、LOCALAPPDATA 位于本工程 `.local/`。
IDEA 的 Gradle JVM 使用 `GRADLE_LOCAL_JAVA_HOME`，读取 `.gradle/config.properties` 中的 Java 25；Gradle User Home 使用 `E:/gr123`。本机项目已设置。若已打开项目仍保留旧配置，关闭再重新打开项目并重新加载 Gradle。根 `gradle.properties` 为生成文件，共享属性请修改 `gradle/project.properties` 后重新运行启动器；本地绝对路径不会提交。禁止直接运行保留的上游批处理。

## 结构与来源

- targets.json：八目标精确版本；Java 17/21/25 工具链。
- settings.gradle / stonecutter.gradle：Stonecutter 0.9.7 目标与编辑基准。
- fabric-legacy.gradle / fabric-modern.gradle / neoforge.gradle：三类官方构建流程。
- build-logic：共享编译、元数据与运行约定。
- src/main：共享骨架；platform：平台入口及元数据。
- [模板来源](TEMPLATE.md)、[架构规范](docs/ARCHITECTURE.md)、[验证记录](docs/VERIFICATION.md)。
- [迁移需求](specs/001-multiloader-migration/requirements.md)、[设计](specs/001-multiloader-migration/design.md)、[任务](specs/001-multiloader-migration/tasks.md)。

八目标构建、发布包及客户端/独立服务端骨架验证全部完成后，才允许进入行为对照与迁移阶段。骨架成功不代表业务适配完成。
