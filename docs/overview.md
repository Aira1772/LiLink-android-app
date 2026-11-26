# 项目概览

LiLink（校园里的，认真相遇）的 **Android 原生客户端**：Kotlin + Jetpack Compose，不用 WebView 套壳，
直接调用现有 `https://api.lilink.top/v1`。

## 为什么是原生

| 理由 | 具体收益 |
| --- | --- |
| 揭晓提醒 | 匹配结果固定在周二 21:00 揭晓，本地通知是唯一不依赖服务端的触达手段 |
| 分享 | Android WebView 没有 `navigator.share`，原生才能拉起系统分享面板 |
| 体感 | 返回键、状态栏、滚动惯性、输入法行为都由系统负责 |
| 依赖 | 不依赖 Chrome/Play 服务，国内 ROM 与无 GMS 设备可用（已在无 GMS 的 API 25 上验证） |

## 硬约束

| 项 | 值 | 说明 |
| --- | --- | --- |
| minSdk | **23** | 硬需求。已在 API 25 真机验证（需内置 ISRG Root X2，见下） |
| targetSdk / compileSdk | 34 | 因此要处理 `POST_NOTIFICATIONS`、精确闹钟限制、前台服务类型 |
| 服务端 | **零改动** | 本仓只是现有 API 的客户端；不加接口、不改响应、不加 `assetlinks.json` |
| 分发 | GitHub Releases 纯 APK | 不上架应用商店，无内购 |
| 支付 | App 内无 | VIP 只读；购买/激活跳系统浏览器 |

## 技术栈

| 组件 | 版本 |
| --- | --- |
| AGP / Gradle | 8.7.3 / 8.9（wrapper） |
| Kotlin / Compose BOM | 2.0.21 / 2024.10.01 |
| 导航 / 序列化 | navigation-compose 2.8.4 / kotlinx-serialization 1.7.3 |
| 网络 | OkHttp 4.12.0（手写 `ApiClient`，不引 Retrofit） |
| 二维码 | ZXing core 3.5.3（离线渲染，编码器随包） |
| JVM target | 17（`coreLibraryDesugaring` 兜住 minSdk 23 缺的 `java.time`） |
| applicationId | `top.lilink.app`（debug 与 release 同包名，装的是同一个 App） |

## 代码结构

```
app/src/main/java/top/lilink/app/
├── LiLinkApplication.kt      Application，持有 AppContainer
├── AppContainer.kt           手写 DI：Json / SecureStore / CookieJar / OkHttp / ApiClient / 仓库
├── MainActivity.kt           唯一 Activity，enableEdgeToEdge + testTagsAsResourceId
├── core/
│   ├── net/                  ApiClient、错误文案映射、PersistentCookieJar、TlsTrust（补信任锚）、SessionSignals
│   ├── security/             SecureStore（AndroidKeyStore AES/GCM）
│   ├── reminder/             揭晓提醒：RevealReminderScheduler / Notifier / AlarmReceiver / BootReceiver / SyncWorker
│   ├── coupon/               CouponTotp（RFC 6238，60 s / 6 位 / SHA1 / ±1 窗口 + Base32 解码）
│   ├── qr/                   QrCodes（ZXing 离线生成核销码/邀请二维码）
│   └── WebLinks.kt           跳浏览器的 URL 常量（条款/隐私/VIP/云猫小铺/客服/一对一）
├── data/auth/                AuthDtos、AuthApi、SessionRepository
├── data/home/                HomeDtos、HomeSnapshot、SnapshotStore、HomeRepository（快照缓存）
├── data/coupons/             CouponDtos、CouponRepository（overview / page / redeem-secret / status / read-state）
├── data/referral/            ReferralDtos、ReferralRepository（summary / recordShare）
├── data/vip/                 VipDtos、VipRepository（status / activate）
├── data/education/           EducationDtos、EducationRepository（status / invite / 邮箱验证码 / schools）
├── feature/auth/             登录 / 注册 / 找回密码 + 各自 ViewModel
├── feature/home/             首页（问候、活动轮播、本周匹配卡、参与指引）+ 意向弹层 + ViewModel
├── feature/match/            我的匹配（本周参与条、来信空态、过往记录）
├── feature/profile/          我的资料（身份卡 + 关于我 / 生活习惯 / 择偶期待分组）
├── feature/center/           用户中心（身份卡、VIP 卡、教育卡、我的权益、账号操作）+ CenterViewModel
├── feature/coupons/          优惠券列表 + 核销码弹层（二维码 / 倒计时 / 轮询收尾）
├── feature/referrals/        我的邀请（邀请码、名额、分享渠道弹层、邀请二维码）
├── feature/vip/              VIP 只读 + 激活码激活（购买跳浏览器）
├── feature/education/        学历认证（邀请码 / 教育邮箱两种方式）
└── ui/                       LiLinkApp(NavHost)、Splash、theme（Colors/Typography/Tokens）、
                              components（Button/Input/Card/States/DashboardScaffold/SchoolPickerDialog/QrCodeImage）、
                              navigation（Routes / Destinations）
```

界面结构对齐网站移动端（`LiLink-main/apps/web/src/app/dashboard`）：同一套页头（品牌鸽标 + 头像）、
同一份首页信息顺序（问候 → 活动卡 → 本周匹配卡 → 参与指引）。三个主标签（首页 / 匹配 / 资料）放在点
左上角「LiLink」从左滑出的折叠栏里（屏宽 3/4，上下三行 52dp；点行切换，遮罩与返回键可关）；
用户中心不在栏里，点右上角头像进入，在该页时头像带品牌色描边，修改密码与退出登录也随之下放到该页。
尺寸不用网站像素值，而是走本仓令牌（20dp 页边距、16dp 卡片圆角、19–26sp 衬线标题）。

依赖方向：`feature → data → core`。全部在单模块 `:app` 内，P2 页面变多后再拆 Gradle 模块。

应用图标由 `tools/agent/make-icons.ps1` 从网站品牌图 `LiLink-main/apps/web/public/icons/icon-512.png`
一次性派生：5 档 `mipmap-*/ic_launcher(_round|_foreground).png` + `mipmap-anydpi-v26/ic_launcher*.xml`
（前景画布 108dp、安全区 66dp），底色 `#FAF9F3`。

## 阶段划分与进度

| 阶段 | 内容 | 人日 | 状态 |
| --- | --- | --- | --- |
| **P0 地基** | CLI 工具链、Gradle 骨架、`tools/agent` 取证脚本、真机跑通 | 3 | ✅ 完成 |
| **P1 骨架与认证** | 设计系统、导航、通用态、会话/缓存/提醒、登录、注册、找回 | 14.5 | ✅ 完成 |
| **P2 资料** | 名片、问卷全题型、硬性条件、联系方式 | 13 | ✅ 完成 |
| **P3 匹配主环** | 首页、意向弹层、我的匹配、历史 | 10 | ✅ 完成 |
| **P4 权益** | 用户中心、优惠券动态码、邀请、VIP、学历 | 9.5 | ✅ 完成 |
| **P5 打磨与分发** | 离线/错误态、R8、深链、更新检查、README | 4 | ⬜ |
| | | **54** | |

1 人全职 ≈ 12.5 周；P0–P3（40.5 人日）即可形成「能注册 → 能填资料 → 能报名 → 能看匹配」的核心闭环。

> 界面先行：四个标签页的版式已按网站移动端排好（首页可报名/改意向、我的匹配、我的资料、用户中心）。
> P2 的资料页、P3 的匹配主环、P4 的权益四页（优惠券 / 邀请 / VIP / 学历）都已接通真实接口。

### P4 明细

| 项 | 状态 |
| --- | --- |
| 用户中心（VIP 真实状态、教育卡、邀请/券入口可点、券数） | ✅ 与 `page-bootstrap/center` 对齐 |
| 用户中心身份徽章（`VIP ✦` / `教育用户` · `非教育用户`） | ✅ 与 Web `MemberIdentity` 同文案 |
| 注销账号（密码 + 输入「注销账号」，5/900s，不确定态复核 `/auth/me`） | ✅ 契约已用 curl 验证；弹窗与门控真机取证，成功路径未在 UI 跑（adb 无法输入中文） |
| 优惠券列表（`/overview` + `/page` 分页、下拉刷新、可用/历史两段） | ✅ |
| 核销码弹层（二维码 TOTP + 6 位数字、每秒刷新、3s 起指数退避轮询状态） | ✅ 已核销即自动收尾 |
| 优惠券已读（`/read-state`，列表可见 2 s 后上报，幂等） | ✅ |
| 邀请（邀请码、6 渠道复制 + 记录 SHARE、微信/二维码分发） | ✅ |
| VIP 只读（状态/有效期/权益）+ 激活码激活（4 种结果文案） | ✅ 购买跳系统浏览器 `catfk.com/item/ry2djy` |
| 学历认证（邀请码 + 学校选择、教育邮箱验证码、已认证态） | ✅ 教育邮箱分支未在真机跑（需合作高校域名） |
| 应用图标（adaptive + 圆形 + 5 档 mipmap，同网页 `icon-512.png`） | ✅ 装机确认 |

### P3 明细

| 项 | 状态 |
| --- | --- |
| 首页结果横幅（可见 / 受限两种文案） | ✅ 与本周报名卡分开 |
| 本周报名卡（状态 / 倒计时 / 报名·改意向 / 资料未完成） | ✅ 报名、改意向落库 |
| 意向弹层（认识朋友 / 约会 / 都可以） | ✅ 复用 P1 的 `JoinIntentSheet` |
| 我的匹配 · 本周参与条（已参与 / 未参与 / 已截止 / 未开放） | ✅ |
| 来信卡（姓名、介绍、性别 / 意向 / 期待 / 学校、匹配度、联系方式复制） | ✅ |
| 受限卡（举报 / 屏蔽 / 对方注销三种说明） | ✅ |
| 无来信分支（上一轮未参与 / 未匹配 / 首轮欢迎） | ✅ |
| 过往记录（结果、时间、说明、展开对方资料与联系方式） | ✅ |
| 举报（五种原因 + 补充说明 → 立即转受限） | ✅ |
### P2 明细

| 项 | 状态 |
| --- | --- |
| 名片（昵称 / 一句话介绍） | ✅ 自动保存 |
| 问卷全题型（单选 / 多选 / 量表） | ✅ 27 题可答、可回显 |
| 硬性条件（生日 / 性别 / 颜值 / 身高 / 体重 / 生活方式） | ✅ 落库并参与匹配 |
| 联系方式（邮箱 / 微信 / QQ / 手机号） | ✅ revision CAS 保存 |
| 高级筛选（颜值 / 身高 / 体重 / 学校排除） | ✅ VIP 门 + 锁定态提示 |
| 自动保存（800ms debounce + ON_STOP flush + 失败重试） | ✅ 补全即提交 |
| 页尾完成卡（去补全 / 完成问卷） | ✅ 对齐 Web 阅读器

### P1 明细

| 项 | 状态 |
| --- | --- |
| 设计系统（令牌 + 12 个原子组件） | ✅ |
| 导航骨架（NavHost + 启动态恢复） | ✅ |
| 通用态（加载/空/错误/提示条） | ✅ |
| 骨架屏（首装首绘占位） | ✅ |
| 操作确认 Snackbar（报名 / 撤回） | ✅ |
| 会话（CookieJar 加密落盘 + `/auth/me` 恢复） | ✅ |
| 登录 / 注册 / 找回密码 | ✅ |
| 登录 429 倒计时（按钮同时禁用） | ✅ |
| 维护页（503 + `Retry-After` + `/health` 轮询自愈） | ✅ |
| 首屏快照缓存 | ✅ |
| 全局 401 → 回登录并保留目标页 | ✅ |
| 揭晓时刻本地提醒 | ✅ |

## 已验证的事实

| 项 | 证据 |
| --- | --- |
| 线上 API 可达 | 两台真机 `HTTP 200 {"ok":true,"service":"lilink-api"}` |
| Android 7.x 握手 | 系统信任库缺 Let's Encrypt 2025 代中间根，故随包内置 ISRG Root X2 自签根（`res/raw/isrg_root_x2.pem` + `TlsTrust`），验证通过 |
| 登录链路 | 登录 → 首页 → 冷重启仍登录（Cookie 解密成功）→ 退出 → 错误密码显示「邮箱或密码不正确。」 |
| 注册链路 | 全脚本驱动：邮箱 → 取码 → 填码/密码 → 勾条款 → 提交 → 进入首页（本地 API 的 `devCode` 被正则抓取回填） |
| 窄屏 | 480×1120（约 320dp 宽）版式无截断；三个 auth 页在 API 25 上补了 `navigationBarsPadding()`——此前注册页滚到底时「已有账号？返回登录」压在导航栏之后（y≈1070，导航栏顶边 1035），点击落空，补后 bounds 为 [48,951][246,977] |
| 首屏快照缓存 | 两台设备停掉 API 后冷启动：直接渲染缓存的本周卡与倒计时，横幅「当前展示的是缓存内容，联网后会自动更新。」，不落回登录页 |
| 全局 401 | 两台设备会话失效时点「刷新」→ 自动回登录页并带上 `redirect=home`；重新登录后直接回首页（`LiLink.Session` 日志：`session expired on home, returning to login` / `signed in, continuing to home (redirect=home)`） |
| 揭晓提醒（提前量） | API 25：提醒时间 = 揭晓 − 10 分钟，22:10:45 准点弹出「还有不到 10 分钟揭晓…」 |
| 揭晓提醒（窗口内打开） | 距揭晓不足 10 分钟才打开 App 时改为在揭晓时刻提醒（22:25:58 准点，「揭晓时间到了…」），不再出现「显示已开启但没挂闹钟」 |
| 揭晓提醒（API 34 降级） | `SCHEDULE_EXACT_ALARM` 默认不授予 → `dumpsys alarm` 显示 `window=+15m0s0ms`；用 `cmd appops set ... allow` 授予后变成 `window=0 exactAllowReason=permission` 并在 14:30:52 准点投递 |
| 提醒去重 | 同一 cycle 的闹钟重复投递只发一次通知（`already notified`），换 cycle 才会再次提醒 |
| WorkManager 兜底 | API 34 与 API 25 上都观察到 15 分钟周期任务真实执行：`LiLink.Reminder: worker started` → `GET /v1/me/dashboard → 200` → `Worker result SUCCESS` |
| 时区 | 同一份数据在 UTC（Xperia）与 UTC+8（Alps）两台设备上都显示本地时间 |
| 网站移动端布局 | 页头（鸽标 + LiLink + 头像菜单）、首页 问候 / 活动卡 / 本周匹配卡 / 三步骤指引 与网站一致；两台设备均截图核对，480×1120 无截断 |
| 侧滑折叠栏 | 点左上角「LiLink」从左滑出 3/4 屏宽的栏，三行 52dp（首页 / 匹配 / 资料）；打开 300ms 减速曲线，关闭 180ms **匀速**（10 倍慢放下三帧面板右缘 761 → 521 → 260 px，等间隔等位移）；慢放抽帧确认面板整宽位移（首帧右缘 ≈418 px、终值 810 px，旧实现的 1/4 位移最快也只能到 608 px）且遮罩渐显渐隐；用户中心改由右上角头像进入（该页头像带 2dp 描边），`uiautomator` 实测三行 y 间距 147 px ≈ 56 dp；遮罩点击、系统返回键（`BackHandler`）均可关闭；栏宽实测 809/1080 px（75%） |
| 意向弹层 | 底部弹层三选一（认识朋友 / 约会 / 都可以）可交互；未提交问卷时首页不给入口，服务端拒绝时提示「请先完成「资料」中的问卷，再参加本轮匹配。」 |
| 维护页（自动探活） | 本地 mock（`tools/agent/mock-maintenance.ps1`）对 `POST /v1/auth/login` 回 503 + `Retry-After: 4`：App 立刻盖全屏维护页「系统维护中 / 请稍后再试（N 秒）」，4 s 后自动 `GET /v1/health`，两次 503 各自把窗口续 4 s，第三次 200 后自行撤下、原样回到登录页（mock 日志：`:40 POST login → 503`、`:44/:48 GET health → 503`、`:51 → 200`） |
| 维护页（手动重试） | 维护页期间点「立即重试」立即探测，失败则重新倒计时（按钮变「正在检查…」并 inline spinner），成功后同样自动撤下 |
| 维护页不落成表单错误 | `ApiException.inlineMessage()` 让 503 不写入表单错误：恢复后登录页只剩用户填的邮箱/密码，不再残留红色「系统正在升级…」，避免服务已恢复却提示不可用 |
| 登录 429 倒计时 | mock 第二次 `POST /v1/auth/login` 回 429 + `Retry-After: 6`：提示条逐秒显示「尝试次数过多，请在 4 秒后重试。」，主按钮同时变灰并显示「4 秒后可重试」，倒计时结束自动恢复「登录」 |
| 维护页覆盖启动态 | 冷启动首个请求即 503 时，维护页盖在启动页之上（`MainActivity` 里与 `LiLinkApp` 同级），不会先闪一帧空白首页 |
| Android 7.1 登录栈 | AI_player（480×1120 / API 25 / 密度 240）上复测：登录 → 注册 / 忘记密码的横向推进与返回均正常，10 倍慢放抽帧（`a7p-2.png` 推入中、`a7b-2.png` 返回中）两页各自底色实心、无黑闪、无错位；`logcat` 只有系统 `BoostFramework` 的 NPE，无应用异常 |
| Android 7 键盘 | AI_player（API 25）上点表单最下面的「确认密码」：修复前键盘直接盖住该字段（bounds `[30,837][450,921]`，键盘顶边约 707）且页面不滚动；`imePadding()` 在 30 以下一直报 0（窗口不再为键盘让位），改为 `keyboardPadding()`（30+ 仍是 `imePadding()`，7.x 用 `getWindowVisibleDisplayFrame` 量遮挡高度）并放到 `verticalScroll()` 之前，键盘弹出后页面自动上滚，字段落在键盘之上（框底 668 / 键盘顶 675）；登录页也能滚到「登录」按钮 |
| Android 7 登录后四页 | AI_player 上用本地 API 登录后逐页看：首页底部「上次同步 / 刷新」原来压在导航栏里（y 1024-1048，栏顶 1035），用户中心「退出登录」同样只露半行（1040-1048），匹配页与资料页最后一行也被切；`DashboardScaffold` 的内容视口加 `navigationBarsPadding()` 后一次覆盖四页，复测页脚分别落到 936-1008 / 862-901 / 946-985 / 918-976，均高于 1035 |
| 登录栈横向推进 | 登录 → 注册 / 忘记密码不再是渐隐：被盖住的页面 360 ms 慢速左移 1/4 屏宽，新页面在上层 340 ms **先快后慢**从右侧扫入（`LinearOutSlowInEasing`；50 倍慢放下每 ~0.5 s 截一帧量注册按钮左缘：981 → 897 → 820 → 754 → 691 → 638 → 584 → 536 px… 逐段 84 / 77 / 66 / 63 / 57 / 53 / 52 / 48 px 单调递减，16.4 s/50× ≈ 330 ms 走完）；返回明显更快：上页 220 ms 右滑退出（`FastOutLinearInEasing`，左缘 58 → 1000 px 用 10.1 s/50× ≈ 200 ms），下页 240 ms 从 1/4 偏移处回位；10 倍慢放抽帧（`reg2-1.png` / `back-1.png`）确认两页各自底色实心、交界无透字，落定后页面完整 |

## 未验证 / 已知缺口

- **没有在 API 23 上跑过**：minSdk 23 只用 API 25 与 API 34 两代真机覆盖（API 23 模拟器镜像约 800 MB，未装）。
- **没有推送通道**：揭晓提醒完全靠本地闹钟 + 15 分钟 `WorkManager` 轮询；用户手动「强制停止」应用、
  或 ROM 把后台彻底冻结时不会收到提醒，这是「零服务端改动、无推送」约束下的已知上限。
- **精确闹钟权限默认关闭**（targetSdk 34）：未授权时提醒可能落在揭晓后 15 分钟内，属系统行为；
  后续 P5 可在提醒卡片上引导用户去系统设置打开「闹钟和提醒」。
- 包名 `top.lilink.app` 尚未最终确认。
- **验证码/密码的自动填充暂缺**：Compose 1.7.5 的 `androidx.compose.ui.autofill.ContentType` 仍是
  `internal`，公开的 `Modifier.contentType()` 要 Compose 1.8（同时要求 compileSdk 35）。当前工具链是
  compileSdk 34 + Compose BOM 2024.10.01，只装了 android-34 平台，故不为此升级；表单已按平台键盘类型
  （`NumberPassword` / `Password` / `Email`）走，升级 Compose 后只要在 `LiLinkTextField` 上加一个参数即可。
- **骨架屏与 Snackbar 未在登录态真机上走通**：这两处只在「已登录且有数据」时出现，本次 mock 只覆盖
  503 / 429 两条链路，因此只有编译 + 单测保证，没有截图证据。
- **`keyboardPadding()` 的 30+ 分支未复测**：30 及以上直接走原来的 `imePadding()`，本轮 Xperia 没接线，只有 API 25 的真机证据；下次接上 API 34 的设备时顺带确认键盘弹出时表单仍然正确上让。
- 仓库尚未配置 remote，也没有 release 签名与 CI 流水线（P5）。

## 文档索引

| 文档 | 用途 |
| --- | --- |
| [plans/2026-11-05-android-app.md](plans/2026-11-05-android-app.md) | 完整实施方案（架构、页面工时、机制、风险、决策点） |
| [commits.md](commits.md) | 每次提交做了什么、为什么 |
| [debugging.md](debugging.md) | 构建、装机、脚本、本地服务端、常见故障 |
| [local-api.md](local-api.md) | 本地 Postgres + NestJS 的启停与账号 |
| [dev-environment.md](dev-environment.md) | 一次性工具链安装过程与踩坑记录 |
