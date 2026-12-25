# 真 Miuix 重写定稿（v3.0.0）

老板定版：视觉太丑换真 Miuix 组件库重写；功能与交互一并推倒重想，
不能只换皮。策略一级只放直连/拒绝/代理，选「代理」自动走总模式
策略组，不用再选组；二级菜单仅作可选「更换策略组」入口藏在编辑里。

## 版本矩阵（实测调研）

| Miuix | 要求 | 结论 |
|---|---|---|
| 0.9.4（最新稳定） | compileSdk 37、AGP 9.4、Gradle 9.7、JDK 21、Kotlin 2.4 | 本 VM 内存约 8GB 且可用内存低，工具链全换风险过高 |
| 0.9.0–0.9.3 | AAR minCompileSdk=37 | 同上 |
| **0.8.8（采用）** | AAR minCompileSdk=36、Kotlin 2.3.20、Compose foundation 1.10.3 | 最新可行真 Miuix；装 platform-36 + build-tools 36，AGP 8.13 + Gradle 8.14.3 + JDK 17 |

坐标：`top.yukonga.miuix.kmp:miuix-android:0.8.8`（0.9 起才拆 miuix-ui-android）。
sdkmanager 因代理认证失败，改 curl 直下 Google 官方 platform/build-tools 包手动安装。

## 功能去留（只留 SurfingTile 真正缺的）

主导航 3 页：**规则 / 用户 / 设置**。

保留：
- 自定义规则（核心）：全局生效、更新订阅自动恢复、热重载。
- 7890 共享用户：CRUD、固定随机/轮流/指定组、到期、分享复制/二维码。
- 设置二级：secret、allow-lan、热重载、状态与版本、模板入口在规则页。

砍掉（老板要再加回）：
- 动态订阅/智能筛选：SurfingTile 已有订阅管理，重复；旧数据仍保留在
  state.json 中不删除，buildPayload 继续生成，功能不丢数据。
- SublinkPro 入口：重型组件与日常无关，砍入口（后端组件不动）。
- 链式代理：使用频率低且依赖动态订阅，砍 UI（state 数据保留）。
- 节点/测速/组编辑/连接/诊断/分应用/DNS/场景/自动化页：与
  SurfingTile/zashboard 重复，v2 已砍，v3 不加回。
- 磁贴/小部件/通知/广播等系统组件保留（Java 原样），不占页面。

## 信息架构与交互

### 规则页（首页，打开即列表）
- 顶部：大标题 TopAppBar「规则」+ 状态小字（运行中·规则模式·全局生效）。
- 列表：一行一条（Miuix Card 分组），标题=域名/名单名，副标题=类型→处理方式，
  右侧 Switch 开关拨动即保存+热重载；顺序即优先级，长按菜单上移/下移/删除。
- 左滑删除（SwipeToDismiss 风格手势，删除后 Snackbar 可撤销）。
- 右下悬浮按钮「+」打开底部弹窗添加；空状态：图标+一句话+「添加第一条规则」按钮。
- 搜索框仅在规则 >8 条时出现，不占屏。
- 模板：列表底部一个「常用模板」入口行，点开底部弹窗一键套用。

### 添加/编辑规则（底部弹窗一屏）
1. 输入框：粘贴域名/IP/规则集链接，自动识别类型并即时显示识别结果一行；
   剪贴板有内容时提供一键填入。
2. 策略一级三选：直连 / 拒绝 / 代理（分段选择）。
   - 选「代理」自动映射总模式策略组：探测配置组名含 GLOBAL/总模式/主选择/
     模式选择/代理 的组，探测不到用第一个非面板生成的组；界面标注实际组名
     如「代理 · 走「节点选择」」。
   - 「更换策略组」小字入口（仅编辑时或点开后）进二级菜单：搜索+组列表
     （带当前节点），点选回填。默认不打扰。
3. 预览一行规则行（如 DOMAIN-SUFFIX,example.com,DIRECT）。
4. 保存按钮：保存即应用+热重载，Snackbar 即时反馈，不弹窗打扰。

### 用户页（列表+底部弹窗）
- 列表一行一个用户：用户名、模式/到期副标题、开关；点按进编辑弹窗；
  左滑删除可撤销；空状态引导添加。
- 添加/编辑弹窗：用户名、密码（可随机生成）、模式三选
  （固定随机/轮流/指定组，指定组才出现组选择二级）、到期日期、备注。
- 分享：一键复制连接信息；二维码弹窗（ZXing 生成）。

### 设置页（二级功能收纳）
- 状态卡：服务状态、模式、混合端口、局域网 IP、模块/内核版本。
- secret 设置、allow-lan 开关、立即热重载、刷新状态。
- 关于：版本、数据说明（规则/用户全局生效、更新订阅不丢）。

## 数据与逻辑兼容
- 状态仍 `/data/adb/box_bll/webui/state.json`，后端 box.webui 不变。
- Logic/Json/Root/Store/Components Java 原样复用（自动识别、规则生成、
  payload 与旧版逐字节等价由既有测试保证）；只重写 MainActivity 为
  Kotlin + Compose + 真 Miuix 组件。
- 旧规则/用户/订阅/链式数据不丢：state 全量读写，砍 UI 不砍数据。

## 视觉
- 全 Miuix 组件：MiuixTheme(System 深浅跟随)、Scaffold、TopAppBar、
  NavigationBar、Card、SuperArrow/SuperSwitch、TextField、Button、
  Switch、SuperBottomSheet、Snackbar、FloatingActionButton。
- 不自绘仿制控件；动效用组件自带。

## 官方示例参考（compose-miuix-ui/miuix v0.8.8 example）
通读 example/shared 后按其模式搭建，不自创样式：
- AppContent.kt：Scaffold + bottomBar NavigationBar/NavigationBarItem +
  HorizontalPager + FloatingActionButton + SnackbarHost。
- MainPage.kt / SettingsPage.kt：每页 Scaffold + TopAppBar +
  MiuixScrollBehavior + LazyColumn，SmallTitle 分组，
  Card(Modifier.padding(horizontal=12.dp).padding(bottom=12.dp)) 内放
  SuperSwitch/SuperArrow/SuperDropdown 行。
- component/ButtonSection.kt：TextButton + textButtonColorsPrimary 主按钮。
- component/TextFieldSection.kt：TextField label/useLabelAsPlaceholder。
- component/TabRowSection.kt：TabRow 分段选择（策略三选/用户模式三选）。
- component/BottomSheetSection.kt：SuperBottomSheet 添加/编辑/二级菜单。
- ui/Theme.kt：MiuixTheme + ThemeController(ColorSchemeMode.System)。
间距统一官方 12dp 卡片边距、SmallTitle 分组标题。

## 图标来源与授权
Miuix 自带扩展图标库 miuix-icons-android 0.8.8
（top.yukonga.miuix.kmp.icon.extended），Apache-2.0。
导航 ListView/Contacts/Settings，添加 Add，编辑 Edit，删除 Delete，
分享 Share，复制 Copy，刷新 Refresh，搜索/链接 Link，状态 Play/Pause，
模板 Layers，安全 Lock，关于 Info 等全部配齐，无纯文字凑合。

## 构建说明
Gradle daemon 在本 VM 无法启动（可用内存约 300MB，daemon 被终止，
空项目 help 同样失败）。改手工管线 build-manual.sh：
curl 拉官方 AAR/JAR 到 deps/，aapt2 + kotlinc 2.3.20（Compose 编译器
插件）+ javac + d8 + zipalign + apksigner，同签名覆盖升级。
Gradle 工程文件保留，内存充足时可直接 Gradle 构建。
