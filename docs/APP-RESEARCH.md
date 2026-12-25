# Surfing All-in-One 原生 App 调研与复盘决策

> 日期：2026-12-22。方法：逐个查 GitHub README/官方文档/Release/源码索引（browser.search/browser.open），未下载、未运行任何第三方二进制。Star 为查证时快照（多为 2026-12-21 页面），会浮动。标「未核实」= 本次在 README/官方文档未查到，不等于没有。
> 目标场景定版：自研原生 Android App 替代闭源 SurfingTile，控制 Magisk/KernelSU/APatch 模块内的 mihomo（root 透明代理 TPROXY），App 是「本机 root 控制器 + external-controller 客户端 + 订阅/规则/用户编辑器」，**不是**自带核心的 VpnService 客户端。所有借鉴判断按此前提。

---

## 第一阶段：项目逐个查证

### A. Android 客户端组

| 项目 | Star/状态 | 定位 | 核心功能 | 快捷交互（已核实） | 可借鉴 | 不可借鉴及理由 |
|---|---|---|---|---|---|---|
| FlClash（chen08209→concord-net/FlClash） https://github.com/concord-net/flclash | 72,037，未归档，GPL-3.0；核心已由 mihomo 换为 Concord（约 0.9.6 起） | Flutter 跨平台代理客户端 | 规则路由/策略组/延迟测试/系统代理/TUN；Profile 来自链接或文件，内置编辑器、覆写脚本、自定义规则/节点/组；连接/请求/DNS/日志实时视图；WebDAV/本地备份；Material You | QS 磁贴✓；分应用（仅选中/排除选中）✓；自动化 Intent `com.follow.clash.action.START/STOP/TOGGLE`（Tasker/MacroDroid/adb）✓；深链 `clash://install-config?url=`（clashmeta/flclash 同效）✓；Android TV✓；小部件/长按快捷/手势/剪贴板二维码/收藏/批量/拖拽 未核实 | 覆写层与订阅分离（与我们独立状态+自动重应用同构）；连接/请求/DNS/日志四视图；Intent 三件套公开契约写法；仪表盘信息层级 | 自带核心+TUN/VPN 授权流程（我们是 root 透明代理，照搬误导）；Concord 配置语义已偏离 mihomo；Flutter 跨平台不符合原生定位 |
| ClashMetaForAndroid（CMFA） https://github.com/MetaCubeX/ClashMetaForAndroid | 51,930，未归档，GPL-3.0，F-Droid | MetaCubeX 官方 mihomo Android GUI（Kotlin+Go 内核） | 即 mihomo 全功能：Profile/策略组/规则/测速/日志；README 极简，跟随内核更新 | 自动化 Intent✓：`com.github.kr328.clash.ExternalControlActivity`，action `com.github.metacubex.clash.meta.action.TOGGLE_CLASH/START_CLASH/STOP_CLASH`；深链 clash/clashmeta install-config✓；QS 磁贴✓（第三方指南）；分应用三态 Allow all/selected/Deny selected✓，运行中锁定需重连；常驻通知✓；小部件/长按/剪贴板等未核实 | ExternalControlActivity 与主界面解耦；分应用三态语义与模块 blacklist/whitelist 天然对应；同源 mihomo 策略组/延迟/Profile 模型迁移成本最低 | **无门槛外部 Intent**：任何 App 可发；我们握 root，照搬=给任意 App 开 root 开关，必须加总开关（默认关）+可选 token；VpnService 重连模型不适用（我们热重载/重启 mihomo）；极简文档不够（我们功能面更大） |
| NekoBoxForAndroid https://github.com/MatsuriDayo/NekoBoxForAndroid | 23,756，**已归档**，末版 1.4.2（2026-02）；Play 版被第三方接管勿下 | sing-box 通用代理工具箱，节点级管理 | 协议面最广；订阅只解析节点、忽略分流规则；Yacd-meta 面板 | 剪贴板/二维码/文件/手动四入口导入✓；分应用 Off/Proxy/Bypass 三态✓；路由规则按域名/IP/应用→Proxy/Bypass/Block/节点✓；分组订阅✓；状态行点按自检（HTTPS 握手耗时）✓；QS 磁贴未核实 | 导入四入口+剪贴板智能识别分流；动态订阅组与手动组分离；状态行点按自检出口；按包名选出口 | 节点级管理丢完整 mihomo 配置；插件协议/sing-box JSON 无关；已归档不作长期基线（防冒名教训可记） |
| v2rayNG https://github.com/2dust/v2rayNG | 68,184，未归档，327 Release，GPL-3.0，Release GPG 签名 | Xray/v2fly 节点级客户端，系统集成最全 | 多协议手动添加、订阅组自动更新、TCPing/真延迟、规则首匹配、geo 数据、备份恢复 | QS 磁贴（标签=当前节点名）✓；桌面小部件（开关变色）✓；长按快捷方式四项 Switch/Scan/Start/Stop✓；Tasker 插件（switch+guid 指定节点启动）✓；开机自启 BootReceiver（解锁/配置守卫）✓；剪贴板/二维码/文件导入✓；分应用+搜索/全选/反选✓；批量测速/排序/删无效/去重/过滤/定位选中✓；常驻通知实时速度✓；收藏/拖拽未核实 | **系统集成四件套全套对齐**；批量测速→排序→标记无效；应用选择器搜索/全选/反选/计数；开机自启守卫；校验和发布习惯 | 节点池+单节点连接首页模型不适用（我们整份配置常驻）；Xray 专属设置（Mux/Hev TUN/.dat）无效开关；自动删无效节点破坏策略组引用，只可标记/隐藏 |
| sing-box SFA https://github.com/SagerNet/sing-box-for-android ，文档 https://sing-box.sagernet.org/en/docs/clients/android/ | SFA 1,480（核心仓约 41.1k），自称 Experimental | 官方参考客户端，管本地/远程 JSON 配置 | Profile 本地/远程、配置编辑、启停、日志/连接（Clash API 面板生态）；分应用 GUI 覆盖 include/exclude_package | 分应用✓；常驻通知✓；磁贴/小部件/长按/Tasker/剪贴板等官方未提（fork 普遍补磁贴，侧面说明缺位） | 「配置即 Profile、App 只做平台层」克制定位——模块+mihomo 是主体，App 是控制面；本地/远程二分；可复现构建+统一签名建信任 | 裸 JSON 编辑作主流程不适用；快捷交互缺位不能学（替代 SurfingTile 磁贴等是刚需）；sing-box 语义/附加许可证不兼容 |
| Surfboard https://github.com/getsurfboard/surfboard ，手册 https://getsurfboard.com/docs/changelog/ | 8,789，148 Release，闭源分发（无开源许可证标注），Android 7+，另有 TV 版 | Surge 风格 Profile 的 Android 客户端 | Profile 六段式；托管订阅 `#!MANAGED-CONFIG`；远程片段 `#!include` 后台刷新失败保留上一份；Dashboard/Profiles/Proxies；编辑器自动补全/高亮；Panel 信息卡；协议持续扩 | QS 磁贴+App 快捷方式✓；深链 `surfboard:///toggle|start|stop|install-config?url=`✓；分应用+PROCESS-NAME 两层✓；批量操作✓；外部编辑器✓；小部件/Tasker/剪贴板未核实 | 深链 toggle/start/stop/install-config 与 Intent 并列；远程刷新失败保留上一份+标注上次成功；Panel 信息卡（订阅用量/7890 用户到期流量）；编辑器轻量自动补全；两层分应用概念拆分呈现 | Surge INI 格式/闭源实现只能借交互；VpnService/USB 热点重复实现无意义；手写 Profile 高级定位不作主流程 |

### B. 跨端/桌面/iOS 组

| 项目 | Star/状态 | 定位 | 核心功能 | 快捷交互 | 可借鉴 | 不可借鉴 |
|---|---|---|---|---|---|---|
| Hiddify https://github.com/hiddify/hiddify-app | 35,276，GPL-3.0，v5.9.15 | 多协议跨端客户端（sing-box 系） | 分应用代理、深链一键导入、订阅快速切换、用量/剩余流量、自动最低延迟、Smart 模式 | 长按置顶节点（Play 介绍）✓；深链导入✓；分应用（QUERY_ALL_PACKAGES）✓ | 长按置顶/收藏、用量展示、深链导入体验、新手默认 | 自带核心/VPN 模型；协议节点池 |
| Karing https://github.com/KaringX/karing | 16,737，许可证 NOASSERTION（借设计不抄码） | 跨端规则代理客户端 | 规则组跨多订阅源自动选高效节点、自定义规则/节点组、新手模式默认、内置 geo/ACL 规则集 | 备份同步 iCloud/LAN/WebDAV/ZIP✓ | 规则组跨源、内置规则集预设、新手默认、多通道备份 | iCloud 同步（Android 无）；自带核心 |
| Mihomo Party / Clash Party https://github.com/mihomo-party-org/clash-party | 27,659，GPL-3.0，v2.0.6（2026-12-20） | Electron 桌面 mihomo GUI | 内置 Mihomo+Smart 双核、开箱 TUN、覆写（YAML/脚本改任意部分）、深度 Sub-Store 集成、WebDAV 备份、主题/轻量模式 | 托盘/覆写/Sub-Store/WebDAV | 覆写不改源文件（同构我们的标记块）、Sub-Store 深度集成思路、WebDAV 备份列 P2 | 桌面托盘/热键；Smart AI 选节点依赖模型（P2 观察）；Electron |
| Clash Verge Rev https://github.com/clash-verge-rev/clash-verge-rev | 约 166,467，GPL-3.0，v2.6.0 | Tauri 桌面 mihomo GUI | Profile 远程/本地/合并/脚本、托盘菜单（模式/Profile/代理/系统代理/TUN/断连接/轻量/复制环境变量/日志/重启）、全局热键（面板/模式/系统代理/TUN/轻量/重激活/退出）、WebDAV/本地备份、解锁检测、可视化节点/规则编辑、深链导入 | 托盘+全局热键✓（桌面等价物=我们的磁贴/通知/快捷方式） | Profile 合并/脚本覆写、解锁检测（流媒体/AI 可达性）列工具、轻量模式概念 | 桌面热键/托盘本身；系统代理开关 |
| Stash https://stash.wiki/en | iOS 闭源 | iOS 规则代理 | iCloud 配置同步、局域网远程控制、Quick Actions 小部件/Siri Shortcuts 启停切节点、On Demand 按 SSID 排除、MitM/JS 重写 | 小部件/Siri✓；SSID On Demand✓ | SSID 场景、远程控制概念（我们已有 9090+zashboard）、小部件动作 | MitM/JS 重写（安全与定位不符，不做）；iCloud |
| Surge（官方手册） | iOS/macOS 闭源 | 规则代理标杆 | SSID 策略组、规则/策略体系、诊断工具 | SSID 策略✓ | SSID 场景语义、诊断呈现 | 闭源格式/实现；MitM |

### C. 订阅/面板/网关/模块组

| 项目 | Star/状态 | 定位 | 核心功能 | 可借鉴 | 不可借鉴 |
|---|---|---|---|---|---|
| sublinkPro https://github.com/ZeroDeng01/sublinkPro | 约 1,959，MIT，v1.3.3 | Go+React 订阅管理/转换服务 | 机场管理、智能标签、测速/IP 质量/解锁检测、链式代理 dialer-proxy、订阅分享到期/统计/设备限制、代理网关按用户名路由、Host/DNS、备份、TG Bot、JS 脚本；输出 clash/mihomo；linux-arm64 约 25MB；默认 admin/123456、端口 8000、无绑定地址配置（疑全接口） | 已定版：可选组件按需下载（固定版本+SHA256）、App 内启停/打开/改密提醒；链式/到期/分享已原生实现核心 | 不内嵌核心包（体积/默认口令/全接口风险）；TG Bot/JS 脚本不进 App |
| Sub-Store https://github.com/sub-store-org/Sub-Store | 11,137，AGPL-3.0 | 订阅转换/聚合服务 | 格式转换、多订阅聚合一链接、过滤（正则/丢弃/地区/类型/无用/脚本）、操作符（旗帜/排序/正则排序/重命名/删除/设属性/解析域名/脚本）、cron 同步产物 | 设计借鉴：地区过滤/排序/重命名预设（已做地区/排除预设）；聚合思路 | **AGPL 代码不抄**；服务端常驻不进 App（SublinkPro 已覆盖可选组件位） |
| OpenClash https://github.com/vernesong/OpenClash | 28,625，MIT，LuCI | 路由器 mihomo 管理 | 多订阅+subconverter+自定义 UA/头、模块化覆写 YAML 刷新后保留、多配置一键切换/备份/Age 加密、黑白名单、fake-ip/redir-host/混合/TUN、面板 metacubexd/zashboard/Yacd、定时更新订阅/规则/GEO/核心、看门狗 | 覆写保留（同构）、定时更新、看门狗/健康检查、配置备份切换 | 路由器 LuCI 形态；subconverter 服务端依赖 |
| metacubexd https://github.com/MetaCubeX/metacubexd | 4,925，MIT，官方 Web Dashboard | mihomo Web 面板 | 实时流量、策略组延迟、连接追踪/历史、规则查看搜索、实时日志、主题、响应式 | 连接/规则搜索、实时流量呈现（App 工具页对齐）；zashboard 已随模块分发，webroot 恢复跳转 | Web 面板本身不再做（老板已放弃 WebUI） |
| zashboard https://github.com/Zephyruso/zashboard （随 Surfing 分发 v3.30.0） | 约 3,769，MIT | 社区 mihomo Web 面板 | 连接卡片分组/已关闭连接筛选、规则命中 tooltip（hitCount/hitAt）、长按测速、自动认后端、虚拟滚动定位当前节点 | 连接聚合形态、规则命中呈现、手势快捷（已落地工具页） | PWA/CSS/地球投影等装饰；WebView 渲染路径正是要摆脱的 |
| Surfing 上游及 forks https://github.com/GitMetaio/Surfing | 2,588 star / 154 forks，GPL-3.0；公开搜索未发现独特活跃第三方 fork（多为镜像式），老板 fork 是唯一已知带独特功能者 | Magisk/KernelSU/APatch mihomo 透明代理模块 | TPROXY/blacklist、7890/7891/1536/1053、allow-lan、controller 9090 secret 空、fake-ip、TUN 默认关、sniffer；SurfingTile v7.3.0 闭源（仓库只有 APK，issue #335）；逐项配置覆写快捷方式、应用过滤搜索、WiFi BSSID 检测、按 UID 阻断 | 模块脚本/后端全部复用；SurfingTile 已知功能逐项对齐（见复盘②） | SurfingTile 闭源无法集成，只能替代 |
| mihomo external-controller API https://wiki.metacubex.one/en/api/ | — | 内核控制面 | GET /proxies、PUT /proxies/{name} 切节点、GET /group/{name}/delay 测速、GET/DELETE /connections[/{id}]（metadata.inboundUser）、GET /rules hitCount、PATCH /rules/disable、POST /configs/geo、GET /dns/query、PUT /configs?force=true 热重载、PATCH /configs、/traffic（up/down B/s+总量）、/logs、/memory、POST /cache/dns/flush、providers 更新/健康检查 | App 直连范围定版见复盘③；/traffic 喂常驻通知/小部件速度；hitCount 做规则命中展示 | WebSocket 长连接日志（耗电，改轮询/按需拉取） |

### 功能/交互矩阵（✓已核实 / ?未核实 / —不适用）

| 交互 | FlClash | CMFA | NekoBox | v2rayNG | SFA | Surfboard | Hiddify | Stash | 我们定版 |
|---|---|---|---|---|---|---|---|---|---|
| QS 磁贴 | ✓单 | ✓单 | ? | ✓带节点名 | ? | ✓ | ? | — | 多磁贴：开关/模式/TUN/测速入口 |
| 桌面小部件 | ? | ? | ? | ✓开关 | ? | ? | ? | ✓动作 | ✓状态+开关+节点 |
| 常驻通知控制 | ? | ✓ | ? | ✓速度 | ✓ | ? | ? | — | ✓可关，状态/节点/速度+按钮 |
| 长按快捷方式 | ? | ? | ? | ✓四项 | ? | ✓ | ? | ✓Siri | ✓四项 |
| 自动化 Intent/Tasker | ✓Intent | ✓Intent | ? | ✓插件 | ? | ✓深链 | ? | ✓Shortcuts | Intent+深链，默认关+token |
| 深链导入 | ✓ | ✓ | ? | ? | ? | ✓ | ✓ | ? | clash://+surfing:// |
| 剪贴板/二维码导入 | ? | ? | ✓ | ✓ | ? | ? | ? | ? | ✓剪贴板识别+二维码生成/扫码 intent |
| 分应用代理 | ✓ | ✓三态 | ✓三态 | ✓ | ✓ | ✓两层 | ✓ | — | ✓黑/白/核心+搜索勾选 |
| SSID 场景 | ? | ? | ? | ? | ? | ? | ? | ✓ | ✓SSID 规则（权限说明） |
| 定时/开机自启 | ? | ? | ? | ✓开机 | ? | ? | ? | ✓OnDemand | ✓开机+定时启停 |
| 收藏置顶/批量/搜索/排序 | ? | ? | ? | ✓批量搜索 | ? | ✓批量 | ✓置顶 | ? | ✓全做（列表层） |
| 连接/DNS/日志实时 | ✓ | ✓日志 | ? | ? | ✓ | ✓ | ? | ✓诊断 | ✓工具页（API） |
| 覆写与订阅分离 | ✓脚本 | — | — | — | — | ✓include | ? | ? | ✓标记块+自动恢复（已有） |
| WebDAV 备份 | ✓ | ? | ? | 本地 | ? | ? | ? | iCloud | P2（先本地导出导入） |

---

## 第二阶段：复盘与决策

### ① WebUI 为什么被放弃、App 必须避开的坑

v1.1→v2.0 全过程复盘：功能本身一路做成了（规则四步、全局规则自动恢复、热重载、订阅中心、链式、SublinkPro 可选组件、节点/组/模板/DNS/连接/诊断），但载体选错了：
- **桥依赖**：面板跑在 SukiSU Nova WebView 里，靠 `window.ksu` 回调式 exec 桥；真机注入从未实测，桥不在/版本差异=整个面板瘫痪，且只能在 Root 管理器里打开，日常控制路径太长（开管理器→模块→WebUI）。App 是独立入口，su 直连后端，不依赖任何管理器 WebView。
- **交互不明确**：老板两次反馈规则添加看不懂（v1.2 前字段堆叠、无步骤引导），靠四步向导才救回来。教训：App 所有复杂表单必须分步/分组、每步一句话说明+实时预览句，禁止一屏堆字段。
- **系统集成缺位**：WebUI 做不了 QS 磁贴/小部件/常驻通知/长按快捷/分应用选择器（拿不到已安装应用列表与图标）/剪贴板与扫码/开机与 SSID 场景——而这些正是 SurfingTile 的日常价值。App 版必须把快捷交互层当 P0，不是点缀。
- **状态与逻辑双份**：面板 JS 逻辑与后端 shell 各一份，App 若再写第三份必漂移。对策：App 纯逻辑（Logic）与面板 payload 生成逐项等价并用样本单测锁死；状态文件共用同一份 `state.json`，标记块名不改，WebUI 时代数据无损迁移。
- 避坑清单：不依赖 WebView/桥；不一屏堆字段；危险操作（外部控制、secret、allow-lan、SublinkPro 默认口令）默认关/强提醒；所有列表可搜索；失败给人话原因+下一步，不甩堆栈。

### ② SurfingTile 闭源替代：完整功能对齐清单（它有的我们必须有）

| SurfingTile 已知功能 | App 对齐方式 | 状态定版 |
|---|---|---|
| QS 磁贴启停 | 多磁贴：服务开关（副标题模式/节点）、模式循环、TUN 开关、测速/节点入口 | P0 |
| 服务启停/重启 | 首页大开关+重启+热重载，走后端 `service`/`restart`/`reload` | P0 |
| 订阅管理与配置覆写 | 订阅中心动态订阅+智能预设+测速+刷新；固定三槽位状态展示；覆写=标记块全局规则 | P0 |
| 应用过滤（黑白名单、搜索） | 分应用选择器：图标/名称/包名搜索勾选、全选/反选/计数，写 `box.config` 黑/白/核心模式，重启生效明示 | P0 |
| SSID/MAC 过滤 | 场景设置：SSID 规则（连指定 Wi-Fi 自动启停/切模式）+权限说明；MAC 层仍由模块脚本（App 只展示说明，不假装能改） | P0（SSID）/说明（MAC） |
| 测速 | 节点/组/订阅测速（API delay+后端 speedtest），批量测速+按延迟排序+无效标记 | P0 |
| 节点/策略组切换 | 节点页浏览点选、组编辑器、链式代理 | P0 |
| 配置项快捷覆写 | 设置页：模式/日志/IPv6/嗅探/TUN/DNS 模式/端口/secret/allow-lan，应用并热重载 | P0 |
| 状态展示 | 首页状态卡（运行/模式/端口/控制器/局域网 IP/版本/全局规则/上次热重载）+常驻通知+小部件 | P0 |

### ③ 架构决策及依据

- **语言/UI**：Java + Android Views（程序化布局，单 Activity 多页+底部导航），不用 Compose/Kotlin。依据：VM 约 8GB 且当前可用内存极低，Gradle+Compose 依赖下载与守护进程内存风险高；Java+Views 零第三方依赖（二维码生成定版用 ZXing core 3.5.3 单 jar，Maven Central 下载、SHA256 锁定记录在 app/README.md，APK 仍约 0.34MB；自研 QR 编码器版本表易错、收益低，放弃。扫码走系统/第三方 intent+粘贴兜底）。深浅色跟随系统（values/values-night 主题）。
- **构建**：手工流水线 javac + aapt2 + d8 + zipalign + apksigner，JDK 17 + build-tools 34 + platform 34 已下载到 `~/workspace/android-sdk/` 并实测 aapt2 可用。依据：无 Gradle 守护进程、内存可控（javac/d8 限堆）、产物可复现；代价是资源/清单手写，单 Activity 可承受。构建失败换路：先查资源链接→再降 targetSdk→最后才考虑 Gradle 精简版。
- **root 执行与安全**：`su -c` 只执行固定后端路径+固定子命令，外部字符串一律 base64 参数（沿用现有协议），禁止拼 shell；无 root/模块未装/服务未运行三态明确提示。外部自动化 Intent/深链默认关，开启需二次确认，可选 token；只暴露启停/模式/节点，不暴露 shell。secret 经 root 从配置读、只进内存不落日志；订阅链接/密码不进日志。
- **状态共享与后端复用边界**：状态共用 `/data/adb/box_bll/webui/state.json`（路径名保留 webui 是为兼容已装数据与后端 inotify，不改名 `box.allinone`——改名收益为零、迁移风险真实）；后端 `box.webui` 保留原名供 App 调用与全局规则自动恢复（inotify 不动）；App 只新增调用 `appfilter-get/set`、`service` 两个子命令（已在 patch 后端实现并本地验证）。payload 生成 App 内等价实现，标记块名 `SurfingWebUI:*` 不改。
- **控制器 API 直连范围**：节点切换/测速/连接/诊断/流量走 `127.0.0.1:9090` 直连（secret 内存持有）；配置类改动走后端合并+热重载；API 不通时降级走后端 `api` 子命令代理。日志按需拉取不长连 WebSocket（耗电）。
- **离线可用**：无网时状态编辑、规则/用户/设置、备份导出、日志查看照常；订阅刷新/测速/出口 IP 明确报离线原因。远程刷新失败保留上一份有效配置（学 Surfboard `#!include`）。
- **包体积与耗电**：目标 APK < 2MB（无第三方库）；常驻通知可关、轮询间隔克制（通知/小部件低频刷新）、无后台常驻进程（场景靠系统广播/AlarmManager），不做 WebSocket 长连。

### ④ all-in-one 边界

- **进 App**：全部日常控制与编辑（首页/订阅/节点/规则/用户/设置/工具七页）、快捷交互层（磁贴/通知/小部件/快捷方式/深链/剪贴板二维码/分应用/列表交互/自动化/场景）、备份导出导入、日志查看。
- **留模块脚本**：透明代理 iptables/TPROXY、配置合并与校验、全局规则 inotify 自动恢复、热重载、服务启停、SublinkPro 组件启停、appfilter 写 `box.config`。App 不重写这些，只调用。
- **靠 SublinkPro 可选组件**：重型订阅转换/机场管理/智能标签/IP 质量/解锁检测/TG Bot/JS 脚本——按需下载、默认关、改密提醒，不内嵌。
- **明确不做**：自带核心/VpnService/VPN 授权；节点池首页；MitM/JS 重写；AGPL 代码复制（Sub-Store 只借设计）；无权限门外部控制；自动删无效节点；Web 面板重做（zashboard 跳转保留）；Smart AI 选节点（P2 观察）；WebDAV 同步（P2，先本地导出导入）。

### ⑤ 风险清单与兜底

| 风险 | 兜底 |
|---|---|
| 构建失败（内存/工具链） | 手工流水线分步跑、限堆；失败按资源→清单→dex→签名逐段定位；实在不行降 targetSdk/拆类，不换重型 Gradle 硬扛 |
| 真机未测（安装/root/UI/磁贴/小部件/通知/SSID 权限/ROM 差异） | 报告明说未实测；代码按 Android 官方 API 写、权限缺失给说明与降级（SSID 拿不到时提示开定位权限，扫码无应用时粘贴兜底） |
| 签名与升级覆盖 | 自有 keystore 存 `app/signing/` 不进 repo；同签名可覆盖升级；报告说明保管与丢失后果（丢钥匙=无法覆盖升级需卸载重装） |
| 与原 SurfingTile 共存/替换冲突 | 包名不同可共存；模块包不再装 SurfingTile、改装本 App；customize.sh 保留音量键询问与版本比较逻辑最小改动；不自动卸载 SurfingTile（老板自行决定） |
| 模块升级保留数据 | 状态在 `/data/adb/box_bll/webui/` 不随模块目录替换丢失；标记块合并幂等；应用前自动备份、校验失败不写入 |
| secret/allow-lan/SublinkPro 暴露 | 默认提醒、secret 设置入口、SublinkPro 默认口令强提醒+默认关自启 |
| 自动化被滥用 | 默认关+二次确认+可选 token，只暴露有限动作 |

### ⑥ 功能清单定版与实现顺序

**P0 本版必做**（实现顺序即此序）：
1. 纯逻辑层 Logic（JSON 解析/写、状态迁移、payload 生成、校验、四步状态机、预设、模板、到期、分享文本、连接聚合、QR 编码）+ JVM 单测与面板样本等价。
2. 后端补齐同步（appfilter/service 已实现）+ 状态读写/apply/热重载/服务启停 root 通道。
3. 七页 UI：首页状态启停重启热重载；订阅中心（动态订阅 CRUD/预设/测速/刷新/SublinkPro 组件）；节点与组（浏览点选测速/组编辑/链式）；规则（四步向导/单条/模板/命中测试）；用户（CRUD/到期/分享/二维码）；设置（模式等九项+secret/allow-lan+自动化开关+场景）；工具（诊断/连接聚合断开/DNS 测试/GEO/缓存/Webhook/定时刷新/备份导出导入/日志）。
4. 快捷交互层：四 QS 磁贴、常驻通知、小部件、长按快捷方式、深链导入、剪贴板识别、二维码生成/扫码 intent、分应用选择器、列表搜索收藏置顶长按复制分享批量启停删除上下移排序、自动化 Intent+token、开机自启/SSID 场景/定时启停。
5. 打包：APK 签名校验、模块包 allinone.1（内置 APK 替代 SurfingTile、webroot 恢复 zashboard 跳转、module.prop 1663）、源码同步 repo 本地 commit、后端测试全跑。

**P1 本版尽量**：连接/请求/DNS 实时细化、规则 hitCount 展示、订阅用量信息卡（Panel 化）、解锁检测（流媒体/AI 可达性）、节点无效标记隐藏。
**P2 后续**：WebDAV 备份同步、Smart AI 选节点观察、Tasker 插件本体（Intent 已覆盖多数）、拖拽排序（先上下移）、Android TV。
**不做**：见④。

---

## 快捷交互调研清单（来源→落地）

| 快捷交互 | 来源项目 | 本版落地 |
|---|---|---|
| QS 磁贴带状态标签 | v2rayNG/FlClash/CMFA/Surfboard | 四磁贴：开关（副标题模式/节点）、模式循环、TUN、测速入口 |
| 桌面小部件 | v2rayNG/Stash | 状态+开关+当前节点，点击进对应页 |
| 常驻通知速度+按钮 | v2rayNG/CMFA/SFA | 可关；状态/节点/实时速度（/traffic），按钮启停/切模式/打开 |
| 长按快捷方式四项 | v2rayNG/Surfboard | 启停/添加订阅/测速/节点页 |
| 自动化 Intent START/STOP/TOGGLE | FlClash/CMFA | 同名风格+模式/节点动作，默认关+token（root 安全修正） |
| 深链 toggle/install-config | Surfboard/CMFA/FlClash/Hiddify | clash://install-config + surfing:// 导入/启停 |
| 剪贴板智能识别/二维码 | NekoBox/v2rayNG | 剪贴板订阅链接一键导入；二维码生成分享、扫码 intent+粘贴兜底 |
| 分应用三态+选择器 | CMFA/NekoBox/v2rayNG/FlClash/SFA/Surfboard | 黑/白/核心+图标搜索勾选全选反选计数 |
| SSID 场景 | Stash/Surge/SurfingTile | SSID 规则自动启停/切模式+权限说明 |
| 开机自启守卫/定时 | v2rayNG/Stash/OpenClash | 开机自启、定时启停、定时刷新 |
| 批量测速排序标记 | v2rayNG/Surfboard | 批量测速/排序/无效标记（不真删） |
| 收藏置顶/搜索/排序 | Hiddify（置顶）+空白点 | 收藏置顶节点、搜索过滤、上下移排序、批量启停删除、长按复制分享 |
| 状态行点按自检 | NekoBox | 首页状态卡点按测出口 IP/连通 |
| Panel 信息卡 | Surfboard | 订阅/用户到期流量信息卡（P1） |
| 远程刷新失败保留 | Surfboard/OpenClash | 保留上一份+上次成功标注 |
| 覆写与订阅分离 | FlClash/Clash Party/OpenClash | 标记块+自动恢复（已有机制保留） |

未落地及理由：Tasker 插件本体（Intent 已覆盖，P2）；拖拽排序（上下移替代，P2）；WebDAV（P2）；TV（P2）；MitM/Siri/iCloud（不做，见④）。


---

## 实施结果（2026-12-22）

P0 全部落地，P1 中连接聚合/规则 hitCount/解锁检测已落地，订阅用量信息卡未做
（控制器 API 无订阅流量字段，需解析 subscription-userinfo 头，后续）。
APK 约 0.34MB，手工流水线构建，签名 v3 校验通过；Logic 单测 59 断言 +
payload 与面板样本 6009 字节完全一致；后端 7 个测试文件全过。
真机安装/root/UI/磁贴/小部件/通知/SSID 未实测。
旧 WebUI 面板源码归档在 `docs/legacy-webui/index.html`（规格来源，webroot 已恢复 zashboard 跳转）。

补充借鉴（跨端/订阅组子调研，后续 P1/P2）：覆写管理页可视化（开关/排序/作用域/合并预览，Party+Verge）、
Merge+Script 双层覆写与最终生效配置预览（Verge）、模块健康守卫一键修复（Verge 守卫模式映射）、
新手/专家双模式与首页卡片可定制（Karing/Stash）、操作符流水线卡片栈（Sub-Store 设计，AGPL 不抄码）、
智能标签+节点体检计划（sublinkPro）、连接聚合历史与规则临时禁用（zashboard/API）、
分享菜单一键加规则（Surge Safari 扩展映射）、局域网远程控制其他设备（Stash，P2）。
