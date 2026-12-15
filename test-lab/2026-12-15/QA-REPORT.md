# YMTR 随行 1.0.0 初版独立实机测试报告

测试日期：2026-12-15（Asia/Shanghai）  
被测产物：`dist/ymtrphone-1.20.1-fabric-1.0.0.jar`、`dist/ymtrphone-1.20.1-forge-1.0.0.jar`

## 结论

**不建议以当前初版进入下一轮内部试玩。** Fabric 目标的核心路径大多通过，但 Forge 目标存在一个阻断全部服务端交互的缺陷；此外，Fabric 的实时到站和在线列车还有可复现的数据语义错误。没有观察到崩溃、存档损坏或已确认的重复扣款。

共确认 7 个缺陷：S2 级 3 个、S3 级 3 个、S4 级 1 个。另有 1 次未能复现的充值档位异常，单列为待复核，不计入确认缺陷。

## 基线与环境

| 项目 | 值 |
|---|---|
| Fabric 产物 SHA-256 | `d0d4520fec6ab077a6729601f246993e65fe910adfae4fa04c1a7fe1c90920ff` |
| Forge 产物 SHA-256 | `27d0b30b9ac598575741983441671b33cc712df092472f650dd4f1c468fed8fb` |
| 启动器 | HMCL 3.18.0.370（启动器程序版本 2026.1.5）、Prism Launcher 12.0.0 |
| Fabric | MC 1.20.1，Fabric Loader 0.20.1，Fabric API 0.92.13+1.20.1，Architectury 9.2.14 |
| Forge | MC 1.20.1，Forge 47.4.10，Architectury 9.2.14 |
| 公共依赖 | MCPhone 1.12.1，YMTR 1.20.1-3.6.7（均使用 `libs/` 中固定版本） |
| Java / 系统 | Java 17.0.21，Windows |
| 语言/界面 | 简体中文，1920×1080 游戏窗口，实际 CUA 截图归一化为 1708×1000 |

两个加载器分别使用新建的隔离实例：

- HMCL 的 `YMTRPhone-Test-Fabric`，只放上表依赖和 Fabric 初版 JAR；不启用用户原有的整合包或存档。
- Prism Launcher 的 `YMTRPhone-Test-Forge`，只放上表依赖和 Forge 初版 JAR、以及同一测试世界的副本。

测试前后逐文件复核了 `test-lab/2026-12-15/baseline.sha256` 中 42 个源码/发布产物文件：0 个变化、0 个缺失。没有修改任何被测源码、依赖或发布 JAR。

## 方法、夹具与证据

- 通过 `cua` 获取窗口截图，并用菜单、鼠标、键盘直接操作 HMCL、Prism 和 Minecraft；真实进入了单人世界并打开 MCPhone 的「YMTR 随行」。不是用开发服务端、单元测试或源码推断代替 GUI 实测。
- 游戏内命令只用于准备状态（给手机/绿宝石、读写 `mtr_balance` 计分板、设置天气/时间等）及回读旁证；实际功能操作在手机界面完成。
- 测试世界为专用超平坦创造存档 `YMTRPhone-QA`。`fixture/` 里的一次性 Fabric 夹具把**真实的 MTR 对象**写入该世界：14 个车站、22 个站台、7 条线路（其中 1 条隐藏）、普通直乘、换乘、环线、缆车、渡轮和一条通过不停站。创建后让 MTR 自己的 `PathFinder` 生成了 1 号线的真实轨道、站台、存车线和可运行列车；YMTR 的模拟与网络协议负责驱动它。
- 隐藏线路的 `id=9107` 等工作夹具数据、使用方法及已知夹具注意事项见 [`fixture/README.md`](fixture/README.md)。它与被测 JAR 完全分离，正式客户端不加载夹具源码以外的任何替身逻辑。
- 截图在 [`screenshots/`](screenshots)，原始日志摘要/副本在 [`logs/`](logs)，初始哈希清单在 [`baseline.sha256`](baseline.sha256)。`screenshots/superseded/` 是夹具修正或自动化点击未生效时的中间画面，**不作为 DUT 缺陷证据**。

## 用例结果总览

| 计划用例 | 结果 | 实测摘要与证据 |
|---|---|---|
| E-1 Fabric 启动 | 通过 | HMCL 从隔离配置启动；Fabric 日志记录 MCPhone、YMTR、YMTRphone 注册，MCPhone 首页有「YMTR 随行」。见 [首次启动](screenshots/E1-01-fabric-first-run.webp)、[主菜单](screenshots/E1-02-fabric-main-menu.webp)。 |
| E-2 Forge 启动 | 部分通过，核心失败 | Prism 启动 Forge 47.4.10，`Mod loading complete - 6 mods loaded`，App 出现，客户端静态线路/规划能用；但全部附属网络请求被 Forge 拒绝，余额、充值、在线列车均不可用，见 QA-01。 |
| E-3 无 YMTR | 未执行 | 未新开无 YMTR 的配置；不把源码逻辑当成实测结果。 |
| E-4 重进/持久化 | 部分通过 | 充值后退出重进仍为 $85、绿宝石 5，见 [重进后余额](screenshots/T2-05-persisted-after-world-reopen.webp)；带列车的夹具世界重进后线路和列车仍在。[未测] 断线/切维度/超时场景。 |
| U-1 入口与导航 | 通过（两加载器） | 默认 H 打开手机、右键物品也可打开；两种加载器均看到「YMTR 随行」图标；可进 App、查线路、进规划、返回、关闭再打开。见 [手机首页](screenshots/U1-02-mcphone-home-with-addon.webp)、[Forge 手机首页](screenshots/E2-02-forge-phone-home-with-addon.webp)。 |
| B-1 共享余额 | Fabric 通过 / Forge 失败 | Fabric：初始 $0；命令 `scoreboard players add @s mtr_balance 37` 后 App 重开显示 $37；成功充值后命令行回读 85；负数 -100 正确显示；int 上限 2147483647 正确显示。Forge：见 QA-01。 |
| T-1 十档展示 | 通过 | 在 Fabric 从顶部滚到底看到十档金额和绿宝石成本：10/1，22/2，48/4，104/8，224/16，480/32，1024/64，2176/128，4608/256，9728/512。见 [顶部](screenshots/T1-01-topup-zero-emeralds.webp)、[下半部](screenshots/T1-02-topup-all-ten-tiers-bottom.webp)。 |
| T-2 成功充值/持久化 | Fabric 通过 / Forge 失败 | Fabric：余额 $37、9 绿宝石 → 点 $48 档 → $85、5 绿宝石；计分板和 `/clear … 0` 分别回读 85 与 5。另用两个 63 绿宝石堆叠（126）买 $1024 档 → 余额 $1024、剩 62，跨堆叠扣款正确。见 [48 档结果](screenshots/T2-02-topup-success-48-credit.webp)、[跨堆叠结果](screenshots/T2-06-topup-64-from-two-stacks-success.webp)。 |
| T-3 不扣款失败 | 部分通过 | 0 绿宝石点 $10：提示「绿宝石不足，未扣任何物品」，命令回读仍 $37；未额外测“恰好少 1 个”。见 [提示](screenshots/T3-01-insufficient-with-zero-emeralds.webp)、[回读](screenshots/T3-02-score-unchanged-37-after-insufficient.webp)。 |
| T-4 上下界 | 通过（测试过的边界） | 2147483647 时 $10 被拒并显示上限说明，分数/物品不变；-100 时花 1 绿宝石入账→ -90，余额未被夹到 0。见 [超限提示](screenshots/T4-02-int-max-overflow-refused.webp)、[上限/物品回读](screenshots/T4-03-after-overflow-balance-and-emeralds-unchanged.webp)、[负数充值](screenshots/T4-04-negative-balance-topup-minus100-to-minus90.webp)。 |
| T-5 快速重复操作 | 基本通过，另有待复核 | 新打开充值页、指针在目标上时双击 $10：只增加 $10/扣 1，并显示「操作太快，请稍后再试」。见 [干净重测](screenshots/T5-03-double-click-retest-from-clean-page.webp)。另见 O-01 未复现异常。 |
| Q-1 线路列表/搜索 | 通过（发现交互缺陷） | 列表显示 6 条可见线路（1、2、3、汽车支线、渡轮线、环线），隐藏的「员工专线」未显示；输入 `L0` 与「环」均筛选到环线；追加不存在字串显示「没有匹配的线路」，Backspace 可清除。滚动后搜索的缺陷见 QA-04。 |
| Q-2 线路详情/停靠 | 通过（有显示缺陷） | 1 号线详情按序显示 松湾→公园→中央→白塔→金山→南港，其中白塔标「不停站通过」；点停靠站能进站点；滚动后能看完整列表。见 [完整六站](screenshots/Q2-02-line1-detail-full-six-stops.webp)、[滚动后](screenshots/Q2-03-line1-detail-scrolled-to-nangang.webp)。 |
| Q-3 站点详情/搜索 | 部分通过 | 从线路点入中央/松湾/南港，显示收费区、设为起点/终点、停靠线路；站点选择器的搜索能搜到松湾、南港、科技园、白塔等。未独立覆盖从首页「站点查询」进入的完整空/满列表流程。 |
| P-1 规划基础交互 | 通过 | 起终点未选齐时「规划」灰显不可用；选择器可搜索；交换起终点；相同起点终点显示「起点和终点相同，无需乘车」；无路线显示「没有可乘坐的路线」并有返回修改按钮。见 [同站](screenshots/P1-04-same-origin-destination.webp)、[空路线](screenshots/P2-08-nearby-unconnected-gongyuan-gongyuanbei-no-route.webp)。 |
| P-2 路径与偏好 | 功能通过，显示缺陷见 QA-05 | 中央→南港：1 号线直达，3 站/0 换乘/6 分钟。松湾→南港：推荐=环线→东门换 2 号线（2 站/1 换乘/9 分钟）；少换乘=1 号线直达（5 站/0 换乘/10 分钟），说明偏好切换生效。松湾→科技园使用「中央—中央东」相连站区换乘，显示两段及换乘标记。松湾→白塔、白塔→松湾均无路线，证明不停站通过不能上下车。公园→公园北（地理相近但未连接）无路线；公园北→北苑的缆车支线可规划。湖畔→北港走环线 3 站约 6 分钟，体现了环线绕回。点击段能到上车站。见 [推荐方案](screenshots/P2-03-recommended-songwan-nangang-transfer.webp)、[少换乘方案](screenshots/P2-04-fewest-transfers-songwan-nangang-direct.webp)、[相连站区换乘](screenshots/P2-07-connected-station-area-transfer-songwan-kejiyuan.webp)、[环线](screenshots/P2-10-circular-route-wrap-hupan-beigang.webp)。 |
| R-1 实时到站 | 部分通过 | Fabric 真实列车靠近松湾时显示「1号线 → 南港 / 即将到站」，到站后变「已到站」；页面时间从「刚刚更新」到「2 秒前更新」「1 秒前更新」，确认轮询在刷新。中央站也能显示「已到站」。但终点站南港始终空白，见 QA-02；副行有 QA-06。 |
| R-2 在线列车 | 部分通过 | Fabric 1 号线在线列车从「下一站：松湾」「下一站：白塔」「下一站：金山」「下一站：南港」推进，状态在「行驶中」「停靠中」之间变化；清空列车后显示「暂无在线载客列车」。Forge 显示「实时服务不可用」。另见 QA-03 的白塔通过站误列和 QA-06 的编组截断。 |
| C-1 Forge 核心对等 | **失败** | 静态线路/规划可用；全部依赖附属网络的功能不可用。见 QA-01。 |

## 确认缺陷

### QA-01｜S2｜Forge 所有模组网络请求被拒绝，余额、充值、在线数据全部不可用

**环境与前置**：Prism Launcher 12.0.0 → Forge 47.4.10 隔离实例；Java 17；依赖为 MCPhone 1.12.1 Forge、YMTR 1.20.1-3.6.7 Forge、Architectury 9.2.14 Forge、ymtrphone 1.0.0 Forge。使用与 Fabric 相同的 `YMTRPhone-QA` 存档副本，进入世界后按 H 打开手机并进入 App。

**最短复现**：

1. 启动 Forge 客户端并进入世界，按 H 打开手机，点击「YMTR 随行」。
2. 首页「YMTR 余额」显示「不可用」。等待多次轮询仍是不可用。
3. 打开「线路查询」→「1号线」：线路和站点列表正常，但在线列车显示「实时服务不可用」。
4. 返回首页→「余额充值」，显示「当前余额 不可用」「背包绿宝石：53」；点击 $10 档，没有任何结果提示，物品和余额没有变化。
5. 退出手机，在聊天栏查：`scoreboard players get @s mtr_balance` → 1138；`clear @s minecraft:emerald 0` → 53。

**预期**：与 Fabric 相同，余额应读取 1138；在线列车可用；购买应到服务端校验并扣款/入账或给出明确失败原因。

**实际**：所有需要 `ymtrphone:main` 通道的服务端功能不可用。客户端静态功能（线路列表、1号线详情、规划计算结果）仍正确。Forge 日志在 15:03:13–15:04:48 共记录 32 条拒绝：28 条 `BalanceRequest`、3 条 `TrainsRequest`、1 条 `TopupRequest`，格式为：

```text
[Render thread/ERROR] [...IndexedMessageCodec/SIMPLENET]: Received invalid message dev.ymtrphone.net.PhoneMessage$BalanceRequest on channel ymtrphone:main
```

**证据**：[Forge App 首页](screenshots/E2-03-forge-addon-home.webp)、[线路详情的实时服务不可用](screenshots/E2-06-forge-line-detail-live-unavailable.webp)、[充值页不可用](screenshots/E2-08-forge-topup-unavailable.webp)、[充值失败后命令回读](screenshots/E2-09-forge-after-topup-attempt-balance-inventory-unchanged.webp)、[日志节选](logs/forge-network-rejections-excerpt.txt)。

**影响与线索**：Forge 是 README 明列的支持目标；此问题使该目标的主要卖点全部不可用，属于内部试玩阻断项。源码线索（仅帮助定位，不是黑盒判据）：`YmtrPhoneForge` 用 `CHANNEL.messageBuilder(PhoneMessage.class, 0)` 注册通道，而编码的实例是 `PhoneMessage` 的 record 子类；Forge 的 codec 在接收时报告类不匹配。需要用 Forge 能接受的具体消息类型或适合多态消息的编码方式处理；修后必须重测所有消息类型。

### QA-02｜S2｜Fabric 终点站的实时到站永远不显示

**环境与前置**：Fabric 正常在线，1 号线真实列车运行到 14:55 左右；沿线车站的实时到站页本应开始显示该列车。测试用 `YmtrLiveBridge` 的班次来自真实列车模拟，不是伪造数据。

**复现**：

1. 在 1 号线运行列车后，打开线路详情，看到「下一站：南港」（停靠中；或此前「下一站：金山」时也可）。
2. 从线路的沿途车站点「南港」，或从站点页直接打开南港。
3. 「实时到站」一栏显示「刚刚更新」但内容是「暂无实时预报」；等待轮询后再看仍是空。
4. 对照：同一列车此前到中央（非终点）时，中央的实时到站明确显示「1号线 → 南港 / 已到站」。

**预期**：终点站也是车站；列车接近、停靠南港时应出现到站行（README 未给终点站例外）。

**实际**：南港在列车下一站变为它之前、变为它之后都显示「暂无实时预报」。源码线索：`YmtrLiveBridge.arrivals` 把 `currentStationIndex >= route.platformIds.size()-1` 的班次过滤掉，正好排除所有线路的末站；应保留末站并让车型/目的地兜底逻辑生效。

**证据**：[列车下一站为南港时线路页](screenshots/R2-06-line1-train-next-nangang-stopped.webp)、[14:55 南港空态](screenshots/R1-05-nangang-upcoming-arrival.webp)、[线路页显示停靠南港时南港仍空](screenshots/R1-07-nangang-empty-while-train-stopped-there.webp)、[中央站正常到站对照](screenshots/R1-03-central-arrivals-live.webp)。

**影响**：乘客最常查询的终点站（例如从起点查到终点）得不到任何到站信息，且页面显示「暂无实时预报」会把“有车”说成“没车”。属于核心实时功能的数据错误；降级为 S3 也不影响其应被修复的结论。

### QA-03｜S2｜线路「在线列车」把不停站通过站当作下一站展示

**环境与前置**：Fabric；1 号线站点中白塔被夹具明确标为 `stopWithoutOpeningDoors=true`；线路详情的沿途车站也正确显示「白塔 · 不停站通过」。

**复现**：

1. 在同一列 1 号线列车经过白塔时打开 1 号线详情。
2. 在线列车卡片显示「下一站：白塔」，第二行显示「停靠中 · 通过站台 · 2…」。

**预期**：README 明确写「线路页的在线列车展示仍在路线上、下一站为载客站台的列车；不显示…无法确定下一载客站的列车」。白塔不停站开门，不是载客站台，不能把白塔当下一站展示。

**实际**：`YmtrLiveBridge.trains` 对 `train.getNextStopId()` 只检查它是不是任意平台，没有排除 `stopWithoutOpeningDoors` 的平台，于是显示通过站。**证据**：[白塔通过站被列为下一站](screenshots/R2-04-line1-train-shows-pass-through-baitai.webp)。

**影响**：在线列车的“下一站/站台”是用户据此候车的数据；对不停站通过站显示为下一站会误导等车。应跳过此类站，或改报后续实际载客站；如果确实没有任何载客站应整列不显示。

### QA-04｜S3｜滚动长列表后，点击固定的搜索栏会打开不可见的线路行

**环境与前置**：Fabric，线路列表为 6 条可滚动。

**复现（重复 2 次）**：

1. 进入「线路查询」，列表停留在顶部。
2. 向下滚动到 1 号线被裁出列表视口、顶部仍显示搜索栏。见 [滚动到底](screenshots/BUG1-01-lines-scrolled-to-bottom.webp)。
3. 点顶部绿色搜索栏（屏幕坐标约 850,292）。结果不是搜索框聚焦，而直接进入不可见的「1号线」详情。见 [点击后的结果](screenshots/BUG1-02-clicking-search-opens-hidden-row-line1.webp)。
4. 重新打开页面并滚回顶部后，再点搜索栏可正常输入——所以可绕过。

**预期**：被裁剪的行不应参与点击命中；点击搜索栏应让输入框获得焦点。

**实际**：`renderLines` 仍为部分/完全被裁剪的行调用 `addHotspot`，而 `mouseClicked` 遍历热点时不做裁剪判断，后面的不可见行抢到了点击。用户会以为点搜索却跳到错误页面；长列表中类似遮挡可能同样影响其他操作，修时应对所有可滚动列表统一处理。属于可见功能错误，但滚回顶部即可绕过。

### QA-05｜S3｜规划结果标题重复「约」且右侧被裁掉，无法读到完整时间

**环境与前置**：Fabric；分别对 中央→南港、松湾→南港 的推荐与少换乘方案规划。结果下方分段卡里的时间正确。

**复现**：进入「线路规划」→ 选择 中央 和 南港 → 规划（推荐）。

**预期**：标题应为例如「3 站 · 0 次换乘 · 约 6 分钟」。

**实际**：标题显示「3 站 · 0 次换乘 · 约 约 6 分…」，出现两个「约」，末尾被手机右边缘裁切。松湾→南港的推荐是「2 站 · 1 次换乘 · 约 约 9 分…」；少换乘是「5 站 · 0 次换乘 · 约 约 10…」（单位也被裁掉）。原因是 summary 字符串的 `约 %s` 又接收了已带「约 N 分钟」的翻译；文本也没有换行/裁剪计算。

**证据**：[放大的摘要裁剪](screenshots/P2-01-summary-crop.png)、[直接结果](screenshots/P2-01-planner-result-central-nangang-direct.webp)、[推荐结果](screenshots/P2-03-recommended-songwan-nangang-transfer.webp)、[少换乘结果](screenshots/P2-04-fewest-transfers-songwan-nangang-direct.webp)。

**影响**：计算本身正确、分段卡也正确，但首行概览是用户第一眼读到的时间/站数，重复和裁切应修；S3。

### QA-06｜S3｜平台名稍长时，在线列车/到站卡片把编组信息截成省略号

**环境与前置**：Fabric；夹具的站台名称为正常的 5 个汉字「1号线站台」，列车为 2 节编组（`/ymtrfixture seedlive` 输出 `cars=2`），无裁剪配置修改。

**复现**：打开 1 号线在线列车或任意列车即将到站的车站页，查看卡片第二行。

**预期**：README 承诺显示编组，应读到「2 节编组」。

**实际**：在线列车第二行显示 `行驶中 · 1号线站台 · 2…` 或 `停靠中 · 通过站台 · 2…`，只剩「2…」；到站卡片副行 `1号线站台 · …` 连数字都看不到。完整 2 节编组只在 `seedlive` 的控制台输出中可见，手机 UI 里读不到。若站台名更短可能能显示，因此这是布局鲁棒性缺陷。

**证据**：[在线列车截断](screenshots/R2-04-line1-train-shows-pass-through-baitai.webp)、[到站行截断](screenshots/R1-03-central-arrivals-live.webp)、[4 秒后的到站列表](screenshots/R1-09-songwan-arrival-after-refresh.webp)。

**影响**：核心“编组”字段被省略，影响判断列车大小和站台候车；S3。

### QA-07｜S4｜多个中文提示把句号单独挤到下一行

**环境与前置**：Fabric。

**复现**：规划 起点=终点=松湾→规划；或 0 绿宝石时在充值页点 $10。

**预期**：中文标点应与前一个句子的末字同行，或至少不要成为孤立的单字行。

**实际**：结果文案第一行「起点和终点相同，无需乘车」，第二行只有「。」；余额不足提示第一行「绿宝石不足，未扣任何物品」，第二行只有「。」。属于文本布局问题，不阻塞功能。

**证据**：[同站换乘结果](screenshots/P1-04-same-origin-destination.webp)、[绿宝石不足提示](screenshots/T3-01-insufficient-with-zero-emeralds.webp)。

## 未复现但应复核的观察（不计入确认缺陷）

**O-01 充值档位异常（仅出现 1 次）**：

1. Fabric 已连续测试多次充值，当前显示余额 $1024、绿宝石 62。充值页之前从底部滚动回顶部，显示了「已入账」历史提示。
2. 对可视的 $10 行用自动化的 `clickCount:2` 双击；结果画面为余额 $1128、绿宝石 54，即**差额 +104/−8 对应 $104 档**，不是 +10/−1 的 $10 档。截图：[T5-01](screenshots/T5-01-anomaly-first-doubleclick-104.webp)。
3. 随后相同坐标单点没有改变状态，见 [T5-02](screenshots/T5-02-after-anomaly-single-click-no-change.webp)。
4. 重新打开新的充值页后再次双击 $10，只成交一次（$1128→$1138，54→53），同时出现「操作太快，请稍后再试」限速提示，见 [T5-03](screenshots/T5-03-double-click-retest-from-clean-page.webp)。

这不是正常结果，但它只出现一次，且涉及“滚动后立刻双击”的自动化时序，无法排除 Computer Use 注入/帧时序的影响；按“故障复现两次才确认”的标准不把它列为确认缺陷。若开发者能复现，优先检查滚动后可见行与热点重排/输入时序；**目前没有观察到重复入账或物品丢失**——该次扣款与入账在数值上自洽，只是所购档位不对。

## 覆盖缺口与残留风险

- 没有无 YMTR 配置的实测，“无 YMTR 时 App 不出现”；也没有“服务端无附属”的多人/专服实测。两者仅为 P1，未执行。
- 只有一列真实列车，未覆盖同站多班到站的排序、多列车列表、人工驾驶/调度扣留（MTR 仪表板需要登录/操作控制），所以没有验证全部状态文案与排序。
- 未测量“约 3 秒刷新”的严格时延；能确认的是页面时间/状态在多次轮询间变化，且同页从「即将到站」到「已到站」。
- 未做真实断线、超时回执、切换维度、移动中（步行界面的 HUD 手机）等场景；未做 en_us 文案、窗口缩放和超长站名/线路名的全量穷举。
- 仅验证单人世界内置服务端。README 所述的专用服务端场景未由本轮复核；已有的自动化/开发服务端记录不能替代 Forge 客户端实测。
- `Q-3` 的独立「站点查询」入口未单独走完整流程（站点选择器和线路进站点已覆盖）。
- 因为 Forge 上的网络阻断使多条 P0 无法继续执行，本轮没有把所有 P1 边界做完；这些缺口不能视为“无缺陷”。

## 复测建议（按优先级）

1. **阻断项**：修 Forge `ymtrphone:main` 消息编解码后，用本报告同样的 Forge 隔离实例重跑：余额读取→成功充值→在线列车→到站→重进；日志不能再出现 `Received invalid message`。
2. **实时数据**：至少增加“终点站有列车”和“通过不停站有列车”的实机用例；修复后应分别看到到站行和“不显示/报告下一载客站”。
3. **UI**：滚到底后点搜索栏；核对规划摘要应为「… · 约 6 分钟」且完整在屏；用「1号线站台」这种普通长度的名字确认到站/在线列车的编组字段可读；修复中文标点孤行。
4. 再补 P1：无 YMTR、无附属服务端、所有列车状态、多车排序与断线。

## 证据索引

- 基准与日志：[`baseline.sha256`](baseline.sha256)、[`logs/fabric-latest.log`](logs/fabric-latest.log)、[`logs/forge-latest.log`](logs/forge-latest.log)、[`logs/forge-network-rejections-excerpt.txt`](logs/forge-network-rejections-excerpt.txt)
- 夹具说明：[`fixture/README.md`](fixture/README.md)、带真实轨道路线的世界快照：[`world-live-template/`](world-live-template/)、静态世界快照：[`world-static-template/`](world-static-template/)
- 截图：`screenshots/` 下按上面的编号引用；`screenshots/superseded/` 仅保留夹具修正/未生效点击的中间证据。
