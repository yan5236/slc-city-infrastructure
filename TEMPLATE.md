# 模板来源

- 上游：https://github.com/jaredlll08/MultiLoader-Template
- 分支：1.21.11
- 固定提交：72f7a24bf68221fe319df76050347931b5a63f5b
- 实际拉取日期：2026-09-11
- 许可证：CC0-1.0，原文保留于 licenses/MultiLoader-Template-CC0.txt。
- 本地原始快照：.local/upstream/MultiLoader-Template（忽略，不作为业务源码）。

导入 Wrapper JAR 与启动脚本；复用其按加载器编译共享源码、Loom/ModDevGradle 开发入口的结构。
去掉示例业务、Forge、Parchment 和单版本 common 字节码模块；改用 Stonecutter 八目标与共享源码按目标编译。
Windows 入口为本项目的磁盘隔离启动器，上游批处理保留于 gradle/wrapper/upstream-gradlew.bat 供溯源，不应直接执行。
26.1 DSL 同时核对 FabricMC/fabric-example-mod 的 26.1 分支和 NeoForgeMDKs/MDK-26.1-ModDevGradle。
这些参考不是已通过验证的证据，实际结果单独记录于 docs/VERIFICATION.md。
