plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.agent.idcode"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.agent.idcode"
        minSdk = 31          // Android 12
        targetSdk = 35       // Android 15 平台；Android 16 设备直接向上兼容
        // vc301：① 快照收漏掉的淘宝在途（tbTransit）+ App 内刷新也走跃迁通知
        //        ② 淘宝详情页抠取件码（格口码优先、官方短码兜底）
        //        ③ 已到站的淘宝件进第 4 栏取件码列表
        // vc302：④ 首见到站/派件补报（判定 + 自检用例同步）
        // vc304：⑤ 直连查码链（fetchList HTTP + 直开详情页，退役盲点坐标链）
        // vc304b：⑥ 直开 assistant_pickup 取件页，真码 59-6-6012 上卡闭环
        // vc305：⑦ 批量抓码 —— 查码链多单化：一次取件页配回驿站全部「单号↔码」
        // vc306：⑧ 鲸鱼娘装扮 12→8 套（删原 1/9/11/12，重排为装扮一~八；默认套改 study）
        // vc307：⑨ 流体云左侧小图标换 App 图标（原系统日程本图标）；⑩ 设置页删左上角返回键
        // vc308：⑪ 淘宝侧查码桩 —— 校园「我的快递」页（last-mile-fe/m-end-school-tab）探针
        // vc309：⑫ 淘宝侧查码**生产通道**（TbSchoolChannel：queryMultisitePkgs + shelfNo）
        //        挂到批量链尾（⑤），只补拼多多看不到的件，不拖慢原有 4.3s 快路
        // vc310：⑬ 淘宝通道去掉固定 2.2s 等待，改 250ms 轮询 lib-mtop 就位即注入 + 毫秒自计时
        // vc311：⑭ 长按取件码卡片可手动打/撤「已取件」（SP 持久化，24h 后自动清）；
        //        debug_dump_cache / debug_tb_picked
        // vc312：⑮ 「全是终态 ⇒ 0 张卡」不再误判成中断（真机实锤：只有一单且已取走时
        //        整个收尾被 failed 挡住）
        // vc313：⑯ 取证开关：淘宝校园接口原始返回落盘（查「已取走的件在接口里还有没有记录」）
        // vc314：⑰ 卡里顺带存 bizOrderId（SP tb_oid_<运单号> 留档：详情页只认订单号）
        // vc316：⑱ ★ 删除「取件后自动打已取件标记」整条链（同志 10-18 定）：
        //        自动判据（拼多多状态表 / 在站快照 / 淘宝详情终态 / 静默复查）全部删除 ——
        //        「已取件」灰标从此**只由长按卡片手动打**，24h 后自动清。
        //        理由：状态文案会滞后或说谎（极兔「已签收」只是到代收点，vc315 真机实证），
        //        机器猜错一次就把还要用的码划掉；让用户点一下最可靠。
        //        保留的自动行为只有一件：某源本次抓取成功、且明确说这单已不在它那儿
        //        ⇒ 把取件码从「取件码」栏移除（不打标记）。
        // vc317：⑲ ★ 顺丰登录页「UI 拥挤」修复（同志 10-18 报，K70 Ultra 真机取证）：
        //        顺丰官网 rem 字号断点表在 375~376px 有缝（K70 Ultra 1220÷3.25=375.38 掉缝），
        //        根字号退回 16px ⇒ 正文 .16rem=2.56~8px ⇒ 整页缩小成"微生物"。
        //        修复：createWebView 对 loginMode=sf 的页面按顺丰自家断点表补设 html 根字号
        //        （onPageStarted + onPageFinished 双注入，幂等）。另加 --ez debug_webdev 调试开关。
        // vc318：⑳ ★ 取件码页底部快捷导航（同志 10-18 定）：淘/拼/菜 三个 48dp 圆角方块徽标
        //        （与主页三栏同款；同晚同志改口"只要单纯栏图标+按压动效"，立体球形版已弃），
        //        点击直达对应身份码页；dock 非 clickable ⇒ 空白处触摸穿透；列表底部加 96dp
        //        让卡能滚出图标区；动效只保留按压（按下 0.90 缩、松手 Overshoot 回弹）。
        // vc319：㉑ ★ 快捷导航深色样式（同志 10-18 深夜定："深色下不突兀、不刺眼抢眼"）：
        //        近黑画布上直铺满饱和品牌色像霓虹灯 ⇒ 「暗面徽章」：底=画布混 20% 品牌色、
        //        文字=品牌色混 45% 白、描边=品牌色 20% 透明 1dp；浅色模式维持原样。
        // vc320：㉒ ★ 快捷导航与页面同进同出 + 淡入淡出（同志 10-18 深夜报"退出时图标晚一拍
        //        消失有割裂感"）。根因：dock 挂 root，而预测性返回的跟手滑出只动页面层 ⇒
        //        页面滑走了图标还留在原地。修复：dock 改挂取件码层内部（层改 FrameLayout
        //        外壳+column 纵列），跟手滑出/取消弹回天然同步；closePickup 增加 180ms
        //        整层淡出（无手势路径的退场，图标随层一起淡出）；淡入继承 layerIn 220ms。
        // vc321：㉓ ★ 小米超级岛（HyperOS3 焦点通知）——照 Maling-Island 一比一复刻（同志 10-19 定）。
        //        IslandHelper（miui.focus.param JSON 模板+本地 Icon 图片+保温两连发+三查询）
        //        + IslandBypass（Shizuku/Stellar 掐网绕白名单：断 com.xiaomi.xmsf 网→发布→100ms 恢复）
        //        + IslandActionReceiver（岛上「已完成」撤岛）。
        //        设置页：「ColorOS 系统功能」改名「系统功能适配」，新增 超级岛主开关（硬闸：
        //        Shizuku 与 Stellar 都未授权开不了，弹自绘提示条）+ 绕过开关 + 支持状态行；
        //        到件链 TrackWorker/快照 5 处挂同步；debug 开关 --ez debug_island true。
        //        非澎湃OS 设备能力探测不过 ⇒ 一条不发（防 ColorOS 抽屉垃圾通知）。
        // vc322：㉔ ★ vc321 追改（同志 10-19 01:24 反馈）：① 超级岛行名改「超级岛（实验版）」；
        //        ② 删「超级岛支持状态」独立行 —— 授权提示只在点击开关那一刻弹（appToast）；
        //        ③ 闸门加取证日志（shizukuReady/stellarReady/engine），排查"取消 Stellar 授权
        //        后开关还能开"——1.0.3 客户端 checkSelfPermission 是现场远程调用（上游源码实锤），
        //        怀疑 Stellar 服务端/兼容通道仍认旧授权，真机拨一次看日志定责。
        // vc324：㉖ ★ 闸门口径终定（同志 10-19 03:48+拍板「简单一些」）：**完全不看授权**，
        //        只看设置里 Shizuku / Stellar 两个开关 —— 有一个开着 ⇒ 超级岛开关正常打开；
        //        两个都关着 ⇒ 弹回 + appToast 提示。删底层探测与取证日志（管理器"拒绝"与
        //        服务端授权实测两套账，无可读信号，不再纠缠）。
        // vc325：㉗ 开启提示文案定稿（同志 10-19 04:01）：「已开启。这台手机检测不到超级岛，仅澎湃系统可用」。
        // ★ vc316b（同志 2026-10-18 20:26 定）：显示版本号改为 **0.9.8.1**（同志自己的编号口径）。
        //   ⚠️ versionCode 仍必须是单调递增的整数（它才是安装器判定"新旧/能否覆盖安装"的依据）。
        // vc341：㉙ PDD 卡「有码没地址」统一补口子（PME110 复检）—— vc340 只挂在 AutoCode 链上，
        //        而码来自 native 兜底的单"缺码=0"，链根本不启动。vc341 加 ensurePddStationAddress：
        //        谁发现 PDD 卡有码但 stationText/stationName/nickName 三位全空，谁按订单号问一次
        //        cabinet 接口补地址（6h 限频）；渲染期全量扫描兜底，轨迹行族放宽 + 显示端认领
        //        stationName/nickName。
        // vc342：㉚ ★ 结构性优化 A+B（同志 10-20 定「先备份，然后把 A 和 B 做了」）：
        //        A 止血：① 补码改"一次刷新一批"（纯 HTTP 批量扫 → 取件页批量配对 → 最多 2 单逐单兜底），
        //        ② PddTraceChannel 由"忙就拒绝"改**优先级队列**（前台优先/后台让路、同键去重、硬兜底），
        //        ③ 第 5 栏完成计数统一结算（修 tbTransitDone/忙路径的漏账 ⇒ 转圈不停、缓存不落盘），
        //        ④ 每个源 20s 单源硬超时（不再一个源拖整栏 70s），⑤ 补码状态落盘（6h 衰减）。
        //        B 顺畅：⑥ 第 4/5 栏共享订单页 60s 缓存（同一批接口不重复拉），
        //        ⑦ 轨迹增强批次改"排队补跑"（不再整批丢掉；作废路径清零忙碌标记），
        //        ⑧ 90s 进页闸分级（手动刷新写时间戳、手动单号不受闸），⑨ 直连驿站失败重试一次。
        // vc343：㉛ 修同志 2026-10-20 报的两个取件码问题（日志 v1.0 / 小米 2407FRK8EC）：
        //        ① 淘宝件在取件码页显示「菜鸟」—— 菜鸟通道本就是淘宝登录态查的，
        //           srcName 一直叫「淘宝」，唯独卡片 chip 写死了 cainiao_tag；
        //           现在按包裹平台字段判断，无字段则按账号归属显示「淘宝」。
        //        ② 重复取件码 —— 缓存补卡判据只认 orderSn/waybillNo，而菜鸟卡的号在 mailNo，
        //           两个字段都空 ⇒ 每轮渲染都把缓存卡再补一遍；改为 pickKey + 同码兜底，
        //           并在写新键时清掉同源同码的旧键；另修 allDone 在 expect=0 时误判"完成"
        //           导致无端清缓存（键漂移的源头）。
        // vc344：㉜ 同志 2026-10-20 两份日志（20:41 / 21:48）修四件事；
        //        显示版本改回 1.0.x，**以后每版 +0.01**（1.0.2 → 1.0.3 → …）。
        //        ① 重复取件码：vc343 的缓存键/补卡判据修复，本版一起交付；
        //        ② 小米商城老单混进途中栏：补「已收货/已签收…」终态词 + 45 天年龄兜底；
        //        ③ 拼多多该进取件码却在途中：cabinet 接口交叉确认，有码即搬进取件码栏；
        //        ④ 手动单号该显示已签收却显示运输中：ischeck 漏报时用轨迹文案兜底。
        //        ⚠️ 「无平台不显示角标」「流体云/通知加地址」两项**按同志要求暂缓**，本版不含。
        // vc345：㉝ 同志 2026-10-20 恢复的两项（之前按他要求暂停过）：
        //        ① 认不出平台的菜鸟卡**不显示平台角标**（不再兜底写「淘宝」）；
        //        ② 流体云 + 常规通知加入**取件地址**：fromPkg 统一收
        //           stationText/stationName/nickName，流体云 body 写「取件地址：X」，
        //           通知展开态补一行。
        //        （vc344 的另一批：重复码、小米老单、PDD 到站搬栏、手动签收，保持不变）
        // vc346：㉞ 同志 2026-10-20 22:29 日志：途中两个 bug 仍在，复盘出两处"改了没生效"的路径：
        //        ① 小米：fetchMiChannel 是 if(pickup) else if(transit)，且 err 非空就跳过解析
        //           ⇒ 有品那一路失败一次，miTransit 永远停在旧缓存（2020 老单刷不掉）。
        //           改成两栏独立 + **err 非空也用已抓到的 captures 重算**，并打出丢弃原因。
        //        ② 手动单号：卡片右侧走 etaText()，它不管 status 是什么都兜成"在途中" ⇒
        //           已签收也显示在途中。改成终态优先返回"已签收"；Kd100 签收判定改为任意轨迹命中。
        // vc347：㉟ 同志 2026-10-20 报「拼多多有两个途中快递识别不出来」：
        //        日志里那两条是「已签收，待确认收货」—— 驿站代签、用户还没确认，
        //        旧逻辑按"已签收"当终态整条丢掉 ⇒ 两栏都看不见。
        //        修：PddChannel.isTransitTerminal 对「待确认/待收货」放行；
        //        inTransitScan 的驿站文案 / shipping_status 两道过滤对这类单也放行，
        //        交给 cabinet 交叉确认：有码进取件码栏，没码留途中；
        //        WAIT_HINTS 补「待确认」，批量取码链也会去问一次。
        // vc348：㊱ 同志实证：拼多多两个件显示"运输中，预计明天到达"，但订单状态字段
        //        写的是「已签收，待确认收货」—— **订单状态会说谎，物流文案才是真的**。
        //        旧逻辑按订单状态整条丢掉 ⇒ 途中栏少两个件。
        //        修：新增 MSG_IN_TRANSIT（运输中/派送/预计…），冲突时以物流为准；
        //        退款/取消/交易成功等"硬终态"仍然无条件丢弃；驿站文案与 shipping_status
        //        两道过滤只在"物流没说在途"时才生效。vc347 的待确认放行保留作兜底。
        // vc349：㊲ 同志 10-21 报「之前签收的快递在途中刷出来」：
        //        「已签收」+ 物流文案为空的单分不清真假签收（订单状态会滞后，物流又没给词）。
        //        修：这类**歧义单**不再进途中，交给 cabinet 接口裁决 ——
        //        有取件码 → 进取件码栏；无码 → 保持不显示。TransitReport 增加 ambiguous 通道，
        //        上限 5 单、仅 45 天内、每单 10 分钟限频。
        // vc350：㊳ 同志 10-22 截图实证：多多买菜单（PO-开头，无运单号/无物流直链/物流文案为空，
        //        订单状态恒「待收货」）被当成"在途快递"挂了 5 天。
        //        修：① inTransitScan / PddChannel.parseInTransit 对"三无"单（无运单号+无直链+
        //        物流文案空）不再进途中 —— 它们不是快递；② etaText 不再给这种卡编"在途中"，
        //        如实显示「待收货」。
        // vc351：㊴ **验证版（不改任何显示逻辑）**：新增 PddNative.trackStatuses +
        //        adb 调试入口 `--ez debug_enum_probe true`，把拼多多自己的
        //        express/track/status 枚举逐单打出来（含卡片当前状态），先核对语义再改分栏。
        // vc352：㊵ 拼多多判断改成"两层 + 补码链"（同志 2026-10-23 逐条拍板）：
        //        ① 枚举层：单批 10、总上限 25、首屏等枚举（≤1.5s）；
        //        ② 只信已证实的 OUT_CABINET/GOT=已取走；SIGN/未知/3001 一律走文案兜底；
        //        ③ 无码件补码链：拼多多驿站直连 → 淘宝按运单号（一次最多 4）→ 页面扣字兜底；
        //        ④ 无码拼多多卡占位文案「正在拉取取件码，10 秒后再刷新一下」。
        // vc353：㊶ 轨迹增强兜底：新版订单卡印「待收货」而不是「运输中」，旧锚点匹配不到 ⇒
        //        必然 no-card。补「待收货」锚点；直链/快递100 都失败时，最后再走一次
        //        订单列表页点「查看物流」（硬校验 realOrderSn，点错单也不会串数据）。
        // vc354：㊷ 淘宝也接入"枚举优先"（阿里/菜鸟标准物流状态表）：
        //        物流详情页 SSR 里抠 logisticsPackageStatus.statusCode，STA_INBOUND=已入柜/驿站
        //        → 取件码；STA_SIGN/SIGN/AGENT_SIGN=已签收/已取出 → 不显示；
        //        TRANSPORT/DELIVERING/ARRIVE_CITY… → 途中。未知值走文案兜底。
        //        拼多多补 DEPARTURE（已实证 2/2）→ 强制留途中，跳过文案误杀。
        //        每次抓到轨迹/枚举都打一行 TBEnum / PddEnum 日志，用于继续补全枚举样本。
        // vc355：㊸ 淘宝按阿里/菜鸟标准表补全枚举：INBOUND→取件码、OUTBOUND/SIGNED→已取走、
        //         SENT→途中；异常类（FAILED/RETURN/ISSUE/REJECTION/SIGNFAIL）不硬判，走文案层。
        //         拼多多维持既定映射（OUT_CABINET/GOT=已取走、DEPARTURE=在途、SIGN/未知=文案）。
        // vc356：㊹ 修「已到站但没码 → 两栏都消失」：
        //        ① cabinet 返回 place 但 code 空，也记入到站结果（以前直接丢）；
        //        ② 已到站无码 → 出占位卡（"正在拉取取件码…"）+ 触发淘宝按运单号补码；
        //        ③ 枚举 IN_CABINET（已入柜/驿站）同样按到站处理。
        //        典型场景：件在菜鸟驿站，码在菜鸟手里，拼多多只给地址不给码。
        // vc357：㊺ 重新加回「自动打已取标签」（同志 2026-10-23 拍板，推翻 vc316 的"只手动"）：
        //         开关在设置页「快递跟踪」分类，默认开。
        //         判据：拼多多 OUT_CABINET/GOT；淘宝 STA_SIGN/SIGN/SIGNED/AGENT_SIGN/OUTBOUND/RETURN_SIGN。
        //         命中时取件码卡打灰标（已取件 chip + 划线），保留 24h 自动消失；关掉开关则维持剔除行为。
        // vc358：㊻ ①「自动打已取标签」默认改为**关闭**（同志拍板，要用自己开）；
        //         ② 后台轮询也给取件码卡做已取判定：开关开时查枚举，出库(OUT_CABINET/GOT)
        //            打灰标；打标满 24h 的卡在轮询里顺手清掉（以前只有打开取件码页才清）。
        // vc360：㊻+1 身份码页诊断：打开后 4s 起每 6s 探一次（共 5 次），把
        //        最终网址/标题/正文字数/登录字样记入 IdDiag 日志——
        //        以后"身份码刷不出来"一条日志就能分清：没登录/账号没码/加载失败。
        // vc360：㊺+2 京东运单号探针（只读验证，不改生产行为）：--es debug_jd_wuliu <订单号>
        //        打开详情页 → 自动点「查看物流」→ 扫全部旁听响应+DOM，找各家运单号形态，
        //        落盘 jd_wuliu.txt。能拿到 ⇒ 京东轨迹（快递100）与取件码（淘宝按运单号）可接。
        // vc361：㊻ 拼多多分栏彻底按"枚举优先 + 文字兜底"两层：
        //        ① 打「已取」灰标只认"本轮之前在屏幕上"的单（历史单直接剔除，不再挂 10 多张旧码）；
        //        ② 终态词补「待评价」（待评价/已评价/交易成功 都算完结）；
        //        ③ 补码不再拿空地址覆盖缓存（修"底部地址几秒后变待取件+时间"）；
        //        ④ 已打灰标的卡不再参与补码作业。
        // vc646：账号换号/退出改为来源级清理；不再因淘宝变化清空拼多多、京东、小米数据。
        // vc647：修复 PDD 订单 JSON 中「申请退款」按钮文案误判为退款终态，恢复真实待取订单查码。
        // vc648：修复淘宝退出后身份码诊断读取旧字符串时间戳导致 ClassCastException 闪退。
        // vc649：副号扫描清理账号空订单缓存、扩大分页，并将副号取件码直接落持久缓存。
        // vc650：副号候选订单用副号 Cookie 走物流页补码，成功后写入取件码缓存并刷新第4栏。
        // vc651：副号补码优先使用订单列表提供的直链，避免页面点错相似订单。
        // vc652：副号详情补码改为逐单串行提交，避免共享 WebView 队列批量超时。
        // vc653：副号补码改为逐单独立等待并扩至10单，避免固定批次闩锁提前放弃后续订单。
        // vc654：副号失败订单各重试一次，并从物流页文本补齐取件地址。
        // ★★ vc690：同志定 —— 对外版本 **1.2**，内部 versionCode **690**（紧接着历史的 682 往上）。
        //   以后每版在 690 基础上 +1；任何 ≤689 的旧包都无法覆盖安装。
        // ★★ vc691/692 → 对外 **1.2.5**，内部 **691**（同志 2026-11-04 14:44 要求提版本）。
        // v1.4.5：dedupKey 补 validNo() 闸（optString 读到 JSON null 返回字符串 "null"、
        //         normNo 会把 "-"/"—"/"(无)" 滤成空串，两种退化都会让缺号的卡共用同一个键）；
        //         在途卡补 put("orderSn") 稳定锚点；TransitTerminal 豁免日志字段名修正。
        // v1.4.6：★★ 在途 9 件塌成 1 件的**真正根因**修复 ——
        //   整套补轨迹子系统（enhancePddTransitTraces 的 targets、applyTransitTrace 的匹配键、
        //   `firstOrNull { waybillNo == sn }` 的查找）都把 `waybillNo` 当**订单号**在用，
        //   而 applyTransitTrace 却把它就地改写成真运单号 ⇒ 身份被整体污染。
        //   真机日志实证（2026-11-10 10:09:43）：9 张卡 orderSn 各不相同，
        //   `waybillNo` 却全被涂成同一个 `79157444920500` ⇒ dedupKey 全等于 W:791... ⇒ 9 并成 1。
        //   ① applyTransitTrace：真运单号只写 `realWaybill`，**永不改写 `waybillNo`**；
        //      匹配键改「orderSn 优先，waybillNo 兜底」，让 firstOrNull 查找不再失效。
        //   ② dedupKey：pdd 卡先看 realWaybill（真号）、再退 orderSn，不再拿订单号当运单号比。
        //   ③ dedupPkgs：**同源、orderSn 不同 ⇒ 绝不合并**（一个源不会把同一件抓成两张），
        //      上游字段被写脏时不再等于"包裹消失"。
        // v1.4.7：收尾 1.4.6 留下的脏数据 —— 被写脏的轨迹缓存/卡片缓存会让**所有卡片显示同一段物流**
        //   （真机实证 2026-11-10 10:16：10 张卡运单号各不相同，文案逐字相同）。
        //   判据：两个不同包裹不可能有逐字相同的多行全程轨迹 ⇒ 同一段轨迹挂多单即为脏数据，
        //   整组丢弃，由下一轮按 orderSn 重补（1.4.6 起匹配 1:1，不会再串）。
        // v1.4.8：①「取消已取件」当场不生效——标记只写了磁盘，内存卡片没同步，而 renderMerged
        //   全程只读 pkg.pickedAt；更糟的是下次点击仍按内存旧值判成“已取件”，又走取消分支，
        //   用户于是觉得“怎么点都取消不掉”。改成渲染前按 PddCodeStore 对齐 + 判定以磁盘为准。
        // v1.4.8：「没取件却显示已取件」—— TrackFetcher 把含"驿站/代收点"的**签收轨迹**当站名写进
        //   station，卡片副标题就显示「已取件…已领取」。新增 StationNames 判定，写读两侧都过滤。
        // v1.4.11：①「已取件但没确认收货的件两栏都看不到」—— v1.4.10 让已取件卡整张不上屏，
        //   取件码页与首页同时没了记录，用户想核对"还有哪些没点确认收货"无从下手。
        //   改回 vc229 口径：灰卡照常显示（划掉码、不计"N 件待取"），保留期 24h → 72h。
        //   ②「114-4-9453 明明是今天润唇膏的码」—— 上一版误判成"借来的码"直接摘掉/拒写。
        //   真因是驿站会**复用格口码**：只把"同码 + 已取件 + 同天下单"当抽取污染，跨天一律放行；
        //   「已取件」标记也不再认取件码身份，只认订单号/运单号，避免上一件的标记传染下一件。
        // v1.4.12：①标记已取件后**卡片照旧留 24 小时**（可核对"还没确认收货"），
        //   到期自动退场；也可「清已取」立即删。
        //   ②标记/手删都**按之前的形式进黑名单**（订单号+运单号+取件码一条记录，强度规则不变），
        //   只是生效时间推后 —— 24h 内不拦（卡片还在），到点后接管，缓存怎么重建都不会再被抓回来。
        // v1.4.13：**重写在途快递的抓取与过滤规则**（同志 13:26，参照 1.2.5 的单线判据）。
        //   原来 renderInTransit 叠了 4 段 removeAll（终态/已有码/黑名单/小米陈旧）+ 渲染循环里
        //   再判一次黑名单 + PickupVerdict 只打日志，一件事判三遍、三套词表互相对冲。
        //   现在收敛成 TransitRules 一处：一张卡判一次，判据顺序照 1.2.5（黑名单 > 已取件 > 已有码
        //   > 三无 > 15天 > 硬终态 > 已取走 > 到站 > 已签收 > 小米陈旧 > 默认在途），
        //   运输中/待确认两条豁免当护栏，丢弃必带原因。
        // v1.4.14：**「清已取」后快递不得回到在途栏**（同志 13:53 的正根，真机 14:04 复现）。
        //   `MuteStore.addEntry` 合并 holdUntil 时取了"更晚"的时刻（24h 压过"立即"）；
        //   更关键的是 `TransitRules` 判据① 对 `picked:` 型记录也套了"待确认豁免"，
        //   而拼多多侧常年停在「已签收，待确认收货」⇒ 名单等于没生效，还会被
        //   「连续 3 轮仍运输中自动移出」顺手打掉。现在「已取件」型记录不给豁免、不参与自动移出。
        // v1.4.15：**一码多单 ⇒ 该码整批作废（持久 + 7 天）**。同志 14:09：「73-3-5888 是沐浴露的
        //   取件码，我已经取件了，但他还在缓存，所以会造成重复的出现，并且没有匹配的快递」。
        //   格口码一个时刻只属于一件；同码挂到 ≥2 单 = 抽取污染。1.4.13 的"保早删晚"只跑一次，
        //   抓取链下一轮又贴回来 ⇒ 现在把作废码记进 `pdd_code_dead`，put/putForce 直接拒写。
        // v1.4.16：**首页/取件码栏不再显示黑名单里的码**（同志 14:20）。原来黑名单只挡了
        //   「在途快递」，「取件码」这条链一直缺闸：清已取撤掉标记与缓存后，平台下一轮照样
        //   把它当"在驿站待取"报上来 ⇒ 卡片重新变成普通待取卡，首页跟着发格子。
        // v1.4.17：**设置页「权限与保活」三处入口修好**（同志 14:27）。
        //   ① 一键申请权限：通知已开 + 电池已加时一路 return ⇒ 点了零反馈；现在三项体检
        //      （通知 / 电池白名单 / 通知使用权）缺什么补什么，每次点击都有 toast 说明；
        //   ② 电池优化白名单：batteryExempt() 为 true 时静默 return ⇒ 同上，现在开列表页核对；
        //   ③ 后台运行：原来跳 ACTION_MANAGE_OVERLAY_PERMISSION（悬浮窗），本应用没声明
        //      SYSTEM_ALERT_WINDOW ⇒ 改跳各 ROM 的真自启动页（本机实测 com.oplus.battery 的
        //      StartupAppListActivity 就是「自启动」），全不认时兜到应用信息页。
        // v1.4.24：**通知抓码平台化 + 自定义定时提醒 + 关于应用检查更新**（同志 22:43~23:12 定）。
        //   分 8 个 vbs 提交（vbs 1..8），按同志要求**任务之间不编译、只分别提交代码**。
        //   ① NotifyRules：10 个白名单平台（拼多多/抖音/淘宝/京东/小红书/菜鸟/丰巢/微信/快手/美团）
        //      + 平台关键词 + 码正则（提货码/自提码/货架号/取件凭证/纯数字长码）+ 误抓过滤 + 19 条自检样例。
        //   ② NotifyCodeSink：通知码唯一写入出口，补 MuteStore 黑名单 / 作废码 / 同码去重 / 同单号接口优先；
        //      Cached 加 platform（兼容旧 JSON），取件码卡显示「通知·抖音」；不再落通知全文。
        //   ③ PickupReminder：用户自定义「每天时间段 + 逐个指定时刻（最多 6 次）+ 可选一键铺点」，
        //      独立 WorkManager 排程（轮询关掉也工作），到点补发容差 120 分钟，数据只走 PickupGate。
        //   ④ UpdateChecker + update.json + tools/publish_update.py：版本由用户主动确认后才分发；
        //      关于应用行内检查/下载，不弹窗、不主动通知、不自动下载安装；force 只做醒目态。
        //   ⑤ 设置页三块 UI、自检页、debug 入口（debug_notify_text / debug_remind_now / debug_update_check）。
        // v1.4.23：**首页「在途 N 件」改走唯一裁决出口**（同志 21:35 报：真在途 6 件却显示 10 件）。
        //   根因：首页把 pddTransit+jdTransit+… 各源**拉到的商品总数**直接相加，
        //   到站待取 / 已取件 / 已签收 / 黑名单 / 非快递（多多买菜）全被算成「在途」；
        //   而在途页走「跨源去重 → TransitRules.judge 一次裁决 → all.size」，两条口径。
        //   ① 把 renderInTransit 里的合并/去重/裁决整段抽成 adjudicateTransit()，
        //      返回裁决后卡列表 + 按源统计（transitShownCount）；副作用（连续 3 轮自动移出名单）
        //      仍只在在途页发生，首页调用不会误删名单。
        //   ② 首页 transitCount = adjudicateTransit().all.size；平台标签 transitCountOf 也读同一份统计，
        //      删掉「进页前回退原始数组数」的兜底（那正是 6→10 的病根），改补跑一次裁决。
        //   ③ 新增 HomeTransit 日志：原始 X 张 → 去重 Y 张 → 裁决留 N 张，方便真机对账。
        //   功能/抓取链一行未动，只把「哪些算在途」收敛成单一出口。本次真机离线，未装机实测。
        // v1.4.22：**v2 全页面对齐 + 卡片半融入背景 + P2 动效套件**（同志 19:00 定，手机断开后逐步修复）。
        //   ① 卡片半融入：昼卡不再是死白，改「顶 92% 白 → 底 84% 白」垂直渐变（UiTok.cardBgTop/Bottom），
        //      四角马卡龙环境光从卡后透出来；夜间保持 10% 白半透。
        //   ② 首页 v2 重排：顶栏 26px 标题+副行、齿轮移到右上角 36dp、主卡 hero（68px 数字 / 41px 主码 /
        //      绿点驿站 / 双按钮）、在途行 41dp 图标+摘要+19px 件数、身份码横排三格（樱/薰/薄）。
        //      删除 2×2 网格（与主码重复且把首页撑过一屏），改「其余 N 件」单行胶囊。
        //   ③ 在途页：26px 大标题+副行、平台标签条改薰衣草四等分胶囊（fillViewport=true 让 weight 生效）。
        //   ④ 设置页：26px 大标题；卡片标题统一 16dp 左缩进（去 7 处卡级 padding），全部对齐。
        //   ⑤ P2：FollowGlow.kt 跟手光（RadialGradient 裁到超椭圆、按下起光/MOVE 跟随/190ms 淡出）、
        //      动效回弹（松手 OvershootInterpolator）、渐进遮罩（滚动区 foreground，仅顶部 28dp 雾化）。
        //   ⑥ 修两个隐患：bindTopBarInset 不再覆盖调用方 padding；ProgressiveFadeDrawable 的 alpha
        //      不能用 or（cBg 自带 FF alpha，or 完仍全不透明 = 同志反对的"大白边"）。
        //   功能代码一行未动。真机四页复测全部通过。
        // v1.4.21：**v2 马卡龙光色层落地 + 凝光可见化 + 设置页排版统一**（同志 2026-11-10 定，按 D-凝光-v2.html）。
        //   ① 环境光 AmbientGlowDrawable：八个页面根铺四角马卡龙柔光（樱/薰/薄荷/奶油），
        //      白卡浮在上面 —— "卡片全白看不到凝光"就是缺这层光；磨砂面采样到的也是带色的光。
        //   ② 卡片软阴影：linearCard 挂框架 elevation + 超椭圆 outline（阴影画在 view 边界外不被裁），
        //      昼 6dp / 夜 2dp，阴影色 rgba(15,26,44,.42) 偏蓝墨（v2 box-shadow 口径）。
        //   ③ 设置页排版统一（v2 .rowcard 口径）：行主标题 16px Medium、右侧值 14px 次级色、
        //      分组标题 13px Medium、卡内提示 11.5px —— sourceRow/trackRow/switchRow/homeRow 四类行一套。
        //   ④ v2 配色：平台胶囊樱粉（.plat）、商品名中性灰（.gtag）、在途分段薰衣草容器+白选中项（.seg）、
        //      开关白滑块+凝光渐变轨道；身份三格樱/薰/薄（淘/拼/菜），途=天青、云=薄荷绿。
        //   功能代码一行未动。
        // v1.4.20：**凝光管线端到端走通：背景采样 → 模糊 → 材质混色 → 轮廓光**（同志 15:56 定路线 C，一加 13）。
        //   ① 新增 NingguangGlass：BackropBlurDrawable 四段管线 + NingGuang.glass() 接入器；
        //      采样 = 1/8 降采样捕获"玻璃背后的内容"（玻璃自身采样时隐藏，零递归）；
        //      模糊 = RenderNode.setRenderEffect 高斯（Paint 没有 setRenderEffect，SDK javap 实锤）；
        //      材质 = 先 luminosity 压明度、再 blendAlpha 混第二层（CouiMaterial 文档口径，两色输入）；
        //      轮廓光 = 近边线（顶 55% 白）+ 远边线（底 30% 白）双线（CouiContourPresets 口径）。
        //   ② 落地两处悬浮面：取件码页底部 dock 升凝光玻璃胶囊（列表滚过模糊跟手）、
        //      首页设置键换玻璃圆钮（采样 homeView，惰性取源防重建尸体）。
        //   ③ SquirclePath 抽出共用几何（SquircleDrawable / BackdropBlurDrawable 弧线严格一致）；
        //      SquircleDrawable 轮廓光同步升级双线。
        //   功能代码一行未动。一加 13（8 Elite / ColorOS 16）无降级路径顾虑。
        // v1.4.19：**UI 整体换成 ColorOS 17「凝光」**（同志 2026-11-10 15:11 定，从 A/B/C/D 四稿里选的 D）。
        //   功能代码一行未动，只换视觉层：
        //   ① 色板改凝光官方值（昼 #F0F1F2 底 + 白卡 + #0080FF；夜纯黑底 + 10% 白卡 + #1A8CFF）；
        //   ② 圆角全部换成**超椭圆**（SquircleDrawable，n=2.5，照 COUI 的 CouiShape 几何），
        //      不是 GradientDrawable 那种四分之一圆弧 —— 这是和系统自带卡片"看起来是一家"的关键；
        //   ③ 深色卡片加**顶部轮廓光**（光从上面来），纯黑底上全靠它把卡边提起来；
        //   ④ 首页主卡改凝光版式：待取数字 56sp 独占一行（全 App 只有它和 41sp 的取件码算大字）、
        //      「取件码」做成胶囊 chip、主按钮统一凝光蓝胶囊（上浅下深，昼夜都蓝，不再反白）；
        //   ⑤ 圆角档位 6/10/14/20 → 8/12/16/22（22 给分组卡、28 给主卡），字号新增 41 / 56 两档。
        // v1.4.18：**流体云/小组件/岛通知统一走 PickupGate（含黑名单闸）**。同志 14:36：
        //   「流体云仍然弹出有 3 个快递，但目前只有一个取件码」。根因是"哪些码该发布"
        //   在四条链上各判一遍，后三条（PickupPublish / LiveUpdate 补推 / IslandHelper 补推）
        //   都只判 "有码 + 未取件"、**没过黑名单**；而且 PickupPublish 用整个 PddCodeStore、
        //   补推用 ExpressStore 快照交集 ⇒ 两个数据源互相覆盖，指纹来回翻（"没遵循规则"）。
        // ★★ v1.4.26：2026-11-11 全仓审查整改（P0×3 / P1×6 / P2×6）——
        //   清单地址归一、承运商口径统一、屏蔽名单弱匹配补缺、小组件过闸、提醒闹钟可配、
        //   渠道回退说明原因、CI 改 Secrets、自检版本动态读取。
        // ★★ v1.4.27：更新检查改**多源自动回退**（清单 + 安装包）——
        //   raw.githubusercontent.com 境内被链路重置（Connection reset），单源必失败。
        // ★★ v1.4.28：五个 bug —— 首页在途不自动刷新 / 通知码被"一码多单"和"已取件"误杀 /
        //   通知渠道被关导致抓码后不提示 / 定时提醒开关开着却没有时刻 / 首页大卡片误触。
        // ★★ v1.4.29：首页在途「必须点进在途页才显示」——
        //   首页读落盘缓存打底 + 首页自己静默抓一轮（不再依赖在途页 UI）。
        // ★★ v1.4.30：首页取件码与取件码页同源（PickupGate）+ 作废码表 2 小时过期
        //   + 一码多单不再全删（保留最新一条）+ 快速轻点不再被吞。
        // ★★ v1.4.31：刷新条不再顶内容（PullRefreshLayout）+ 深色模式改暮色并加总开关。
        // ★★ v1.4.32：下拉刷新时"内容被顶下来"的真凶是系统 overscroll 拉伸（Android 12+），
        //   不是刷新控件 —— 已在 PullRefreshLayout 里关掉子树全部 overscroll。
        // ★★ v1.4.33：点「一键申请权限」不再重建设置页（会滚回顶部），改原地刷新三行状态。
        // ★★ v1.4.34：合并上游 1.4.5 的两项 —— AI 识别取件码（正则兜底，可选）+ Item.title。
        // ★★ v1.4.35：顺丰末端 SF-x-xxxx 取件码识别；拼多多换货/补寄单不再被上一件的 OUT_CABINET 误杀。
        // ★★ v1.4.36：换货单从售后详情抠新运单号、轨迹改用新件、隐藏旧取件码、显示「换货中」。
        versionCode = 755
        versionName = "1.4.36"
    }

    buildTypes {
        release {
            // ★ vc282：APK 8MB → 唯一大头是 dex 7.18MB（kotlin/coroutines/androidx 全量未裁）。
            //   开 R8 裁剪 + 资源收缩；keep 规则见 proguard-rules.pro
            //   （Worker 反射实例化 / AIDL Binder 接口 / Shizuku 全保）。
            //   ★ vc286 A/B 实证：淘宝身份码白屏与 R8 无关（关 R8 依旧白屏，根因在淘宝
            //   服务端风控——菜鸟同 cookie 亮码正常），R8 恢复启用。
            isMinifyEnabled = true
            // ★★ v1.3.4：**关掉资源收缩**。1.3.3 装上后一启动就崩：
            //   `Resources$NotFoundException: String resource ID #0x7f0a0015`，
            //   同时桌面图标退回系统默认图标 —— 都是"资源被裁掉"的典型表现。
            //   资源收缩只省几十 KB，代价是不可预测的启动失败，不值。
            //   R8 代码裁剪（isMinifyEnabled）保持不变。
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    packaging {
        // dex 默认 STORED 不压缩；改 DEFLATED 换 1~2MB 体积，解压开销一次性（安装后 dex 已优化）
        dex { useLegacyPackaging = true }
    }
    // ★ AIDL：跨进程接口（Shizuku 看门人 IWatchDog）。新版 AGP 默认可能不生成，显式打开。
    buildFeatures {
        aidl = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

// ★ Stellar-API 的传递依赖带了 androidx.core 1.17.0（要求 compileSdk 36），
//   而本机 SDK 只装到 35、AGP 8.9.2 —— 不为此升 SDK，把 core 压回 35 兼容的 1.15.0。
//   风险可控：Stellar-API 只用 Binder/Provider 基础能力，不依赖 core 1.17 的新 API。
configurations.all {
    resolutionStrategy {
        force("androidx.core:core:1.15.0")
        force("androidx.core:core-ktx:1.15.0")
    }
}

// 零 native 库 => 32/64 位设备通用，arm64 上自动以 64 位运行。
dependencies {
    // 只为 WebViewCompat.addDocumentStartJavaScript：必须在页面 JS 执行【之前】注入钩子，
    // 否则京东首屏的 JSONP（订单列表）会在钩子装上之前就发出去，数据永远抓不到。
    implementation("androidx.webkit:webkit:1.12.1")

    // 后台快递轮询：WorkManager 是系统级任务调度（不需要 root / Shizuku / 无障碍，
    // 也不用常驻前台服务），15 分钟为周期下限。TrackWorker / TrackScheduler 用它。
    implementation("androidx.work:work-runtime-ktx:2.10.0")

    // 预测性返回（侧滑跟手动画）。
    // ★ 为什么必须用它：系统 `android.window.OnBackInvokedCallback` 里
    //   onBackStarted/Progressed/Cancelled 是 **@SystemApi**，应用层 override 不了
    //   （实测 android-35 存根里只有 onBackInvoked，编译报 overrides nothing）。
    //   AndroidX 的 OnBackAnimationCallback 内部桥接系统能力，才是给应用用的口子。
    implementation("androidx.activity:activity-ktx:1.9.3")

    // ★ 下拉刷新（vc264m，同志要求第 4/5 栏支持"下拉松手刷新"）：
    //   SwipeRefreshLayout 自带跟手下拉 + 转圈 + 收起动画；配色接项目色板适配深浅模式
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")

    // ★ Shizuku（vc264，可选增强）：用来拉起一个**独立特权进程**当"看门人"。
    //   主进程被系统回收后，看门人（shell/root 权限）能发一条带令牌的广播把服务叫回来。
    //   ⚠️ 前提是用户自己装了 Shizuku 并激活；**没装时全部逻辑静默降级**，
    //      绝不允许因为它不存在就崩溃或功能异常（KeepAliveService 的三层基础不依赖它）。
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")

    // ★ Stellar（同志 10-15 要求）：Shizuku 的深度定制分支，API 高度同源。
    //   同志手机上只装了 Stellar（没装原版 Shizuku）⇒ 原生适配它，
    //   与 Shizuku 路径并存：装了哪个走哪个，都没装则全部静默降级。
    implementation("com.github.roro2239:Stellar-API:1.0.3")
    // ⚠️ userservice 模块**上游没发布到 Maven**（jitpack.yml 漏列模块，构建日志实锤）
    //   ⇒ 该模块 3 个必需源码文件已拷入本项目自编译（app/src/main/java/roro/stellar/userservice/）。
    //   别再试图加 `com.github.roro2239.Stellar-API:userservice:x` 依赖，Maven 上没有。
}
