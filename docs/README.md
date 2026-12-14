# 开发规范

[曜隼 S7 R 和优立 S12 的车辆操作与测试](VEHICLES.md) 涵盖全部八个构建目标。离屏回放和录制使用 1.21.11 NeoForge。

模块 ID 为 slcatcityfacilities。八个目标共享业务源码、规范资源和模型制作源，仅在实际版本及加载器 API 边界适配。

构建工具为 Stonecutter、Fabric Loom、NeoForge ModDevGradle，无 Architectury 运行依赖。构建入口和缓存约定见根 README；精确版本见 targets.json；模板来源见 TEMPLATE.md。

编码前阅读 ARCHITECTURE.md、SECURITY.md、STYLE.md。原模板保持只读。迁移行为对照见 MIGRATION-BASELINE.md，实测与交付证据见 VERIFICATION.md。
