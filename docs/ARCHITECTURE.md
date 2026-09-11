# 架构

- targets.json 是八目标的唯一清单，settings.gradle 据此建立 Stonecutter 子项目。
- 三类构建脚本只选择工具链；build-logic 复用编译、源码和元数据配置。
- src/main 是按目标重新编译的共享源码。platform/fabric 与 platform/neoforge 仅放各加载器入口与元数据，互不引用。
- 骨架只记录公共初始化与客户端初始化标记，不注册业务内容。客户端代码由加载器客户端入口隔离。
- 每目标 build、run/client、run/server 隔离；共享代码保持 Java 17 兼容。复杂 API 差异将来另建实际需要的适配文件。
- 默认编辑目标为 1.21.11-neoforge。不得在同一目录并发切换 Stonecutter 编辑版本。

- 本机 Gradle 配置由 tools/gradle.ps1 从 gradle/project.properties 与 .local/environment.json 生成；IDEA 与命令行共用生成的根 gradle.properties，机器路径不进入仓库。Java 编译和 JavaExec 子进程显式继承隔离目录。
