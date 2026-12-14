# 架构

## 车辆驾驶与车库

八个目标通过 Stonecutter 编译同一份 `src/main/java/top/nanhaiblog/slcatcityfacilities/vehicle`。`VehicleSpec` 从随包车型目录读取模型和底盘参数。`Garage` 与 `SeatScreen` 共用 `VehicleScreen` 的坐标换算和纹理生命周期。车库配置只保留本地草稿。进入世界预览后，`CarClient.Preview` 将车型、车漆和可选车库凭据绑定到当前玩家与快捷栏槽位，`CarRender` 按 `CarUse.placement` 绘制蓝色虚影。再次使用时才提交车型和车漆的稳定标识或车库凭据。`MotorPool` 持久化稳定车型标识。`Tune` 保存八项配件和两项微调，供 `Powertrain`、仪表与改装界面共同计算。`CarMotion` 按车身角检测碰撞，按扣除侧滑角后的航向移动。`CircuitHeat` 只在参赛车辆间共享临时起点和倒计时。`Workshop` 校验改装与车库请求，`MotorPool` 在主世界按原车主保存已回收的改装车。展车与世界模型共用原车网格和 `Wing` 尾翼几何。上海赛道引导线和自动输入只在测试源集中。

## 车机与座位

`Car` 在服务端处理原版读档挂载，用逐座 UUID 恢复原座位，仅在实际乘坐后建立当次实体 ID。车机操作仍要求实际骑乘且已分配座位。`CarControls` 在服务端用两个同步整数传递灯组、闪烁起点及前后排车窗行程。灯窗与门盖各自校验，停车时仍推进电窗和回正检测。

`VehicleRig` 将灯组与关节变换封装为只读快照，供 `CarRender` 与 `Showroom` 共用。窗和镜灯的轴心相对于车门。优立倒车灯相对于尾盖，双表针和拨杆使用独立旋转轴。实体仪表的箭头、远近光标志与刻度背光直接读取同一帧的外灯状态，独立于游戏界面。中控和改装器共用左舵投影，预览线程不访问世界。

`RoadLights` 在原版实体绘制前选择最多三辆开灯车。`LampScene` 每刻从已加载区块获取遮挡面，每帧通过客户端 `LampModelMixin` 读取实体主模型的当前姿态，缺失时用实体盒或车身切片补齐。`ShadowMesh` 分批上传地形和实体，左右灯各绘制一张深度图，多车依次复用。合成时从观察者深度还原车辆局部坐标，按两侧可见度叠加近光和远光。光晕和路面照明均不写入世界。

车辆素材独立位于 `src/vehicle/resources`。`Vehicles` 复用平台的物品和创造分类注册。`VehiclePackets` 统一定义七条通道和编解码器，`VehicleClientPackets` 只装配客户端收发。`DriverInput` 将原版骑乘输入转换为相同的油门、转向和制动值。`VehicleEvents` 适配客户端跟踪和世界渲染时机。1.20.1 至 1.21.1 使用 OpenGL 提交网格与阴影，1.21.11 和 26.1 使用游戏 GPU 管线，关节、灯组、光束和遮挡计算共用。

`Cabin` 随车辆实例维护共享状态、时间轴和乘员协议，沿用原有车门与盖板控制。`DeckClient` 管理本机座位生命周期和游戏音频流，`MusicLibrary` 扫描本地文件，`CabinCodec` 在后台解码分块。MP3 使用独立嵌入的 JLayer 1.0.1，OGG 和 WAV 复用游戏及 JRE 解码器。`DrivingHud` 为所有车型绘制右下角驾驶仪表，`Dashboard` 负责车内快捷键和继电器声音，实体仪表由 `CarRender` 按车型绘制。

`DeckScreen` 处理输入，`DeckView` 统一管理顶栏、导航和媒体控件。`TouringDeck` 提供优立门盖俯视图与四窗控制，`TouringScene` 缓存静态背景。`DeckTexture` 将同一张中控纹理用于 GUI 与实车屏幕，`Showroom` 在同一后台线程独立更新展车与俯视图。`Cabin` 校验请求者的实际座位，服务端顺序处理换座，保持原版骑乘与播放会话。操作和双端录制见 [车辆文档](VEHICLES.md)。

## 道路标志

`roadsign` 独立负责结构化版面、草稿变换、实体存档与拼装，`SignNetworking` 复用配置会话、去重及修订校验。`SignBlocks` 从随包目录注册实体部件；三个加载器客户端入口装配同一 `SignRenderer`。`SignScreen`、模板库复用原有 UI 控件，`SignRaster` 是编辑器与世界的共同合成路径。制作源由工具导出到 `src/main/resources`，普通构建无需本地模型工程。操作与验证边界见 [道路标志实施记录](road-signs/IMPLEMENTATION.md)。

`SignHierarchy` 负责可选稳定身份、父关系校验和后代查询，`SignLayout` 负责旋转边界、局部对齐和等空隙分布；两者是无客户端依赖的纯数据逻辑。几何继续保存绝对坐标，渲染与网络沿用同一份分层文档；父变换在草稿中一次性更新后代，复制、模板插入及删除由 `SignDraft` 维护关系完整性。

杆架由 `SignSupports` 维护真实端口与连接图，竖杆、悬臂连接件、横杆与桁架共用 `SignSupportItem`，在原生放置前按兼容端口及新部件自身端口反推独立空格，不用悬臂归属格代替实际架顶。`SignCantilever` 负责可调连接件的局部几何形变、端口高度与分段碰撞盒；架高保存仍由 `SignAssembly` 原子校验、更新整组。`SignUseItemMixin` 通过 `SignInteractions` 的服务端实际射线校验接入原生使用物品包，保留真实点击点供上下接口选择；不新增独立放置协议或绕开原生物品消耗。渲染器按型号与架高缓存最多 128 份网格，立柱和斜撑伸长但不整体拉粗管件。

`SignBoardItem` 从实际牌面四边推导同平面扩展格，斜放时将 AABB 命中沿视线投影回真实牌面；`SignAssembly` 为预检和正式拼接共用画布扩展预算。`SignBlock` 贴架时取同高度杆件的最外侧表面，避免粗立柱穿过装在细横杆上的牌。整牌横移沿基础横轴更新已有安装坐标，编辑器不改图层坐标或新增存档位置模型。

杆架顶面或底面装牌选择玩家面对的水平安装面，拼板按命中高度取最近的整数格，侧面和跨格安装共用原生预检。贴架首板保持独立牌组；边缘续板通过 `SignAssembly.extend` 只扩展实际点击的牌组，允许与另一张独立牌相邻，不自动合并其画布。悬臂的原生选区、跨格拾取和跨格碰撞共用 `SignEntity.shape`，立柱、抱箍和上下横杆分别成盒，斜撑采用十六段近似；权限与视锥继续用整件外包围盒。实体只缓存当前架高和姿态的一份形状，不持久化缓存。

两米桁架同样走 `SignSupportItem` 端口续接，归属格按目录中的真实节长前进，已连接端口拒绝重复使用。`SignBoardItem` 点击桁架时以实际命中格定位首板，并保留真实支架身份；在原生 `setPlacedBy` 合并画布之前调用 `SignBlock.mount` 计算贴合，不要求每一格后方都有支架方块实体。所有牌板物品共用这一入口，板块与桁架的原注册 ID、米制模型和旧存档保持兼容。

`SignCollisionMixin` 在双端原生碰撞形状收集完成后，通过 `SignCollisions` 追加与查询区域实际相交的部件形状，覆盖归属格以外的实体阻挡；不依赖仅搜索身体附近方块的原生遍历。与 `SignPicking` 一样只读取原点在查询范围外扩 36 格内的已加载区块；直接使用当前安装变换，不新增占位块或持久化字段。

## 通用边界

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

CI 从同一目标清单生成独立工作目录中的构建任务，最多同时构建四个目标。每个任务安装三个 Java 工具链，按需配置指定目标并检查产物。准备阶段预热 JLayer 缓存，各任务复核 SHA-256，缓存缺失时从镜像或 Maven Central 补齐。CI 仅将该模块限定到校验过的本地目录，普通开发构建沿用原仓库。Gradle 遇到仓库 HTTP 429 时最多退避重试两次。当前实测范围以 VERIFICATION.md 与迁移任务表为准。


平台 Java 源码也位于共享预处理源集 `src/main/java`，在 `platform/fabric`、`platform/neoforge` 包内通过加载器条件隔离。这样版本条件同时覆盖注册、传输、入口与 Mixin，避免外部源集跳过 Stonecutter；`platform/<loader>/src/main/resources` 只保存加载器元数据。

## 界面语言边界

`ModernScreen` 统一窗口、底栏和滚动表单；绘制顺序为 `drawFrame` 的背景与内容、原生控件、状态提示，列表行背景不得在控件之后覆盖。`ui/ScrollView` 复用滚动、裁剪和命中，搜索替换结果时通过 `resetView` 同步视口与键盘光标，不重建搜索框。标牌的 `SignInspector`、`SignLayerPanel` 分别组织属性和图层操作，仍编辑同一 `SignDraft`；图层列表跨工具刷新复用，以保留范围选择锚点与键盘焦点。素材库切换视图或缩放后保留有效预览，提交继续走已有 `EditorSession`。

配置页和控件保留 `Component`，`client/UiText` 负责系统文案、带参数标签和目录名称展示。`zh_cn` 与 `en_us` 同步维护；已删除的旧预设、编号、提示横幅等界面键不再保留。

业务校验异常使用 `error.slcatcityfacilities.*` 键，配置响应的 `error` 和删除确认的 `message` 传键，客户端再翻译；非协议异常显示通用错误，不回传解析器细节。组名称字段 `groupName`、`name`（resolve）、`displayName`（分页）传含 `name/categoryId/categoryName` 的对象，空对象表示未分配；连接字段只传坐标。用户名称始终按字面值显示，不能作为翻译键。

系统分类始终由零 UUID 识别，旧存档中的中文名称保留，但不再用该名称判定系统身份或决定显示语言。分类改名、删除、引用及修订校验仍按原规则。此次快照字段调整要求客户端和服务端同时更新，不支持和修复前版本混连。

`docs/migration-source.json` 的 `localization_update` 记录迁移后两份语言文件的更新及原始哈希；仅这两项更新受信哈希，其余资源继续核对迁移基线，产物校验规则保持不变。

## 弃用 API 适配

- `compat/LoadedChunks` 在服务端通过区块源查询已有区块，不触发加载；客户端保留原生恒真查询的预测语义；业务权限和设备身份校验继续由原模块负责。
- 旧 Fabric 灯面通过公开 `QuadEmitter` 发射，保留随机源、剔除方向、材质和变换栈；不再调用旧模型消费器。测试探针仅保留旧接口强制要求的失败入口。
- `GameTestPlayers` 只进入游戏测试源集，用真实服务端玩家和内存连接验证模式、掉落及权限；旧构造器差异由原测试生成层适配。
- 资源和测试源码生成使用 Gradle `Sync`，文件树与目标配置在配置期捕获。任务执行动作不再访问 `Task.project`；详细弃用诊断默认开启。

- Fabric 1.20.4 与 1.21.1 使用原生 `BlockEntityType.Builder`，其余当前目标保留各自未弃用的 Fabric 构造器；版本判断同时约束导入和调用。
- 构建继续使用 Groovy；`gradle/project.properties` 的 `dev.kikugie.stonecutter.hard_mode=true` 仅关闭 Stonecutter 的 DSL 选择提醒，不关闭 Java 或 Gradle 弃用检查。

## 三秒闪烁模式

单灯面板提供关闭、红绿灯闪烁、仅绿灯闪烁三态。原 flags 位 4 继续表示启用三秒闪烁，新增位 8 表示仅绿灯；旧配置 0–7 保持原行为，存档和网络允许 0–15。`SignalBlinkPolicy` 仅计算普通闪烁的熄灭半周期，实体仍负责方块状态与同步；九秒提示及黄闪覆盖逻辑不变。此选项随单灯保存，客户端与服务端应同时更新。

## 道闸

新增独立 `barrier` 业务模块，复用共享注册和原生方块状态同步。Blockbench 源提供贴图和动画曲线，BarrierAssembly 按玩家实际杆数和关节位置生成显示与碰撞。闸杆独立于信号灯安装杆；普通杆与静止连接段走区块模型，静态关节五金由无 ticker 的实体渲染，运动时按杆面/金属两种原始材质提交；静止降下后是可编辑方块，运动格通过小实体保存带身份的主机引用和还原凭据。统一主机按杆链是否含关节自动选择直升或折臂；旧折臂注册只作存档兼容，不再展示第二种主机。主机运动使用计划刻，已接入停车联动的主机空闲时每五刻扫描本组，开闸及运动中每刻扫描以立即判断过杆，占位格每秒核验归属，不加入信号控制器或全局设施扫描。完整约束见 [BARRIERS.md](BARRIERS.md)。

## 识别器与停车场

`recognizer` 保存设备角度、状态和型号；`model/ModelVariantTarget` 为通用外观工具提供型号列表与修订契约。复用配置协议和短期会话，模型请求不进入信号目录路径。原生实体渲染器提交三款预烘焙几何与独立参数化文本，停车配置与外观修订分离。`parking` 负责档案、记账、车牌及参数模板，识别器保存区域和显示快照，道闸的 `GateTraffic` 按主机扫描节奏协调本闸候选，只以本次来源识别区判断放行对象是否仍在等待，落杆每刻复核整组防夹。服务器通过 `SavedDataTypes` 保存结构化档案，方块和掉落物只携带身份与档案引用；渲染器只展开同步快照，不修改业务。停车面板与车牌工具复用短期配置会话，独立模式禁止进入信号目录。见 [PARKING.md](PARKING.md) 与 [RECOGNIZERS.md](RECOGNIZERS.md)。


停车收费复用原档案和道闸：`ParkingRate` 是纯整数费率，`ParkingBill` 保存入场快照及付款，`ParkingPayments` 处理真实手栈、账户和取款，`ParkingCurrencies` 为公开同步经济接入。`ParkingClockMixin` 围绕服务器原生循环采样，暂停分支仍更新单调时钟基线；运行时长及各维度自然游戏时长保存于 `ParkingStorage`。设备认领 `owner` 与玩家所有权 `proprietor` 分开。配置仍使用既有会话/修订协议，收费页面独立于原名单与日志页。

读卡器复用双格 `RecognizerBlock`/`RecognizerEntity` 的模型、选区、端点与同步设施，通过实际注册方块区分手动刷卡与自动车牌识别；该类型不能由客户端或存档字段改写。`ParkingCards` 单独维护档案内卡号与入场时间，`CardAccess` 和 `ParkingCardItem` 处理服务端原生物品操作。`GateTraffic` 统一开闸和防夹，刷卡设备不会提交自动识别候选；`ParkingLinks` 拒绝两种通行设备混接。卡片管理复用既有请求缓存、会话、分页和修订校验，不新增网络载荷。

## 道路标线

`roadmarking` 保存维度内虚拟点、曲线和图形，点不注册方块或碰撞实体。`RoadPicking` 提供客户端显示和双端命中共用的一米选取盒。`RoadInputMixin` 在原生鼠标交互前消费标记点选/拆除，并阻止按住拆除后继续挖路面；`RoadInput` 只发送意图，`RoadNetworking` 复用配置会话、预算与去重完成服务端校验和事务。线段逐点对立即保存；箭头、区域保留独立草稿。`RoadClient` 缓存世界快照和网格，候选高亮不修改服务器对象。实际范围与验证见 [道路实施记录](road-markings/IMPLEMENTATION.md)。

道路点区分精确曲线参考坐标、原生支撑身份、实际顶面与手动高度偏移；`RoadSupportMixin` 在真正的服务端支撑替换后通过方块索引更新关联定义，不扫描地形或安装 ticker。`RoadPaths` 的起笔链身份区分同一路径与独立分支，段仍各自可拆。

`RoadGround.follow` 为单个网格构建临时半格高度图，沿真实暴露碰撞顶面追踪阶梯和平台；立面须有实体连续覆盖，悬空顶部半砖不能跳到低层道路。读取过的区块成为网格依赖，卸载/补路会局部重建。多个道路层无法唯一确定时留空，不向下无限投射；端点均未加载时，搜索预算最多 32 层，但只接受原曲线所指高度附近半格内的唯一表面，不能因桥面缺失而接受远处的桥下道路。

世界订阅保存对象定义而非大三角网格。`RoadWatch` 保留未变对象的信封/覆盖索引，只更新修订变化者；区域一次三角化，遮盖取同一真实道路层的精确差集。平滑轮廓和点序用 `RoadWireCodec` 的有界 Base64 双精度字段，保留 UUID、表面和微调，UI 再恢复本地数组。预览与提交使用同一规格和几何，字体仅捕获原生字形 UV/材质。

`RoadTrueTypeMixin` 仅在 1.21.1 加载，串行化同一原生 TrueType provider 的字形加载，修复引用共享字体时后台预热并行调用 FreeType 的崩溃；其他版本不包含该入口。使用现有 MixinExtras [WrapMethod](https://github.com/LlamaLad7/MixinExtras/wiki/WrapMethod) 同步封装，不添加字体引擎或新依赖。

`RoadText` 只保存内容、米制布局和字体选择，服务端不加载字体。客户端 `RoadFontCapture` 捕获当前原生字体图集的字形 UV，`RoadTextMesh` 细分到实际表面，现代绘制只消费提取帧。字体制作工具仅位于忽略的本地目录，产物使用原生字体资源和独立 OFL 许可；资源重载释放旧图集缓存。
