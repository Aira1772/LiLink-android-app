---
kind: plan
lang: zh
---

> 文档归属：[本目录入口](README.md)。

# Android 客户端：现状分析与原生实施方案

> 决策前提（来自产品负责人）：做成**独立 APK**、**Android 原生 UI（不做 WebView 套壳）**、**不接入国内应用商店与 Play 支付**、**GitHub 纯 APK 分发**、UI 风格与 Web 端保持一致、`targetSdk 34` / `minSdk 23`、用 **Android SDK Command-line Tools** + **Xperia 10 IV（Magisk rooted）** 真机调试。
>
> 范围约束（同上）：**不改服务端**。App 是现有 API 的纯客户端 —— 不新增端点、不改响应字段、不在 `www.lilink.top` 增加静态文件（包括 App Links 所需的 `assetlinks.json`）。本文所有改动都发生在 Android 仓内。
>
> 本文取代同名的 Capacitor 套壳方案（WebView 远程加载 + Cookie 复用）。套壳方案被否决的原因是产品要求原生体验，因此本文从零规划一个 Kotlin + Jetpack Compose 客户端。

---

## 0. 一页结论

| 问题 | 结论 |
| --- | --- |
| 能不能做 | 能。**API 契约已经天然适配原生客户端**：45 条非管理端路由、纯 JSON、零文件上传、零流式、零 WebSocket |
| 最大工作量在哪 | 不是网络层，是**四个 Tab 的 UI 重建**（Web 端用户侧约 1.1 万行 TSX + 配套 CSS）与**问卷编辑器** |
| 最大长期风险 | **双端逻辑漂移**：`agenda.ts`（431 行，首页任务卡文案与排序）、`match-estimate`、`hard-match` 这些业务判断目前跑在 Web 客户端里，原生端必须再实现一遍 |
| 建议工期 | 逐屏净开发 **47 人日**；加上工程地基与发布打磨合计 **54 人日**；1 人全职约 **12.5 周**（含 15% 缓冲），每周 20 小时约 **25 周** |
| 关键取舍 | **不做服务端推送**（无 GMS、无厂商通道、无备案通道），揭晓提醒用**本地定时通知**兜底；App 只在打开时同步 |
| 服务端改动 | **零**（硬约束）。代价：放弃 App Links 自动验证、`/me/agenda` 下沉、会话续期端点、版本协商端点 —— 四者都有客户端侧替代，见 §7 |
| 付费 | **App 内无支付**：VIP 只读展示，购买/激活跳系统浏览器，不接任何支付 SDK |
| 交付方式 | **Agent 主写 + 脚本化取证**（§8.5）：构建/装包/截图/日志/对拍全部自动化，人负责范围、评审、真机体感与发布 |

---

## 1. 现状对原生开发意味着什么

### 1.1 可以直接复用的（不用重写）

| 现成资产 | 原生端如何使用 |
| --- | --- |
| HTTP JSON API（`/v1/*`，45 条非管理端路由） | 直接调用，**后端零改动即可跑通全流程** |
| Cookie 会话（`lilink_token`，httpOnly，14 天） | OkHttp `CookieJar` + 加密持久化；原生请求无 `Origin` 头，不受 CORS 限制 |
| 权限与限流（`JwtAuthGuard`、`CustomThrottlerGuard`） | 与浏览器访问完全等价，无需新增设备鉴权 |
| 业务常量的单一事实源（`packages/shared`） | 逐条移植到 Kotlin `:domain`，用共享测试向量对拍 |
| 设计令牌（`apps/web/src/styles/tokens.css`，95 行） | 1:1 映射到 Compose `MaterialTheme` |
| 文案（中文，硬编码在组件内） | 直接搬到 `strings.xml` / Compose 常量 |

### 1.2 必须重写或重新实现的

| Web 实现 | 位置 | 原生替代 | 风险 |
| --- | --- | --- | --- |
| 首页任务卡生成与排序 | `apps/web/src/app/dashboard/_lib/agenda.ts`（431 行） | `domain/AgendaBuilder.kt`，逐条移植 + 单测 | **高**（文案与优先级是产品语义，易漂移） |
| 问卷编辑器（3 种题型 + 硬性条件表单 + 关注/确认流） | `apps/web/src/app/dashboard/profile/*`（约 1,600 行） | Compose 表单 + 状态机 | **高**（最重的一块） |
| 资料自动保存队列 | `packages/shared/src/autosave-queue.ts` + `use-profile-autosave.ts`（325 行） | `domain/AutosaveQueue.kt`（可用单协程 debounce 简化） | 中 |
| 优惠券动态二维码 | `coupon-code-dialog.tsx`（210 行）+ `qrcode` 库 | ZXing `QRCodeWriter` 生成 Bitmap，1 s 刷新 | 低 |
| 匹配度估算 | `packages/shared/src/match-estimate.ts` | `domain/MatchEstimate.kt` | 中（漏算会误导用户） |
| 错误文案中英映射（约 40 条） | `apps/web/src/lib/api.ts` | `data/ApiErrorMessages.kt` | 低（机械搬运） |
| 邀请分享面板 | `ReferralShareSheet.tsx`（183 行） | Android Sharesheet + 自绘二维码 | 低（且可去掉第三方 `api.qrserver.com`） |

### 1.3 API 侧与 App 相关的硬事实

- **认证只有 Cookie，没有 Bearer、没有 refresh**：会话 14 天到期后只能重新走邮箱验证码登录。原生端必须做「401 → 清会话 → 登录页 → 回跳原页面」。
- **维护开关**：非 `/v1/health` 全部返回 `503 + Retry-After: 60`，App 需要专门的维护页文案。
- **错误体**是 Nest 默认 `{statusCode, message, error}`，`message` 为**英文**，中文文案在客户端映射。
- **限流按用户桶**（`/me/*` 验签后按 `user:<sub>`，否则按 IP）：校园出口 NAT 下不会互相拖累，但验证码类接口极易触发（`request-code` **每邮箱 30 秒 1 次**，`login` 每邮箱 5 次/分，`redeem` 30 次/分）。
- **联系方式只在授权读取中出现**：`/me/dashboard`、`/me/bootstrap`、`/me/page-bootstrap/{home,profile,center}` 的 `latestMatch.participants[]`；`visibility = LIMITED` 时 `participants: []`。**App 不要缓存明文联系方式到磁盘或日志。**
- **优惠券 TOTP 密钥**由 `/me/coupons/:id/redeem-secret` 下发（仅本人 + 状态 `ISSUED`），60 秒一换、6 位、SHA1、窗口 ±1；二维码载荷 `https://www.lilink.top/r/<code>#t=<token>`。
- **管理端与商家端共 40 条路由**，全部不在 App 范围内（`/r/<code>` 由商家手机系统相机打开浏览器完成，见 §7.4）。

### 1.4 数据模型很小，这是好消息

首页只需要一个聚合响应，字段量级为「十几个」：

```
DashboardPayload {
  profile, questionnaireSubmittedAt,
  currentCycle { id, codename, revealAt, participationDeadline, status,
                 participationStatus, intent },
  lastRevealedRound { cycleId, codename, revealAt, participationStatus, matched },
  latestMatch { id, score, introducedAt, reportStatus,
                participants[{ displayName, gender, partnerGenders? , contacts[] }] } | null,
  latestMatchVisibility, latestMatchLimitedReason,
  recentMatchHistory[{ cycleId, codename, revealAt, participationStatus,
                       result, visibility, limitedReason, match }],
  couponAgenda { target, version, availableCount, unreadAvailableCount, read, readAt, href }
}
```

`/me/page-bootstrap/{home,profile,center}` 在此基础上再包一层：`user`、`questionnaireProgress`、`questionnaireAttention`、`contactPreferences`、`vip`、`savedQuestionnaire`。**全站没有分页列表**（除优惠券 keyset 分页 20/页），没有图片上传，没有任何头像 URL —— 所以**不需要图片加载库**，也不需要相机/相册权限。

---

## 2. 技术选型

| 维度 | 选择 | 理由 |
| --- | --- | --- |
| 语言 / UI | **Kotlin + Jetpack Compose + Material 3** | 单文件声明式 UI，最接近现有 CSS 的表达力（`Box`/`Column`/`Row` ≈ flex），迭代速度与 Web 同量级 |
| 最低版本 | `minSdk 23` / `targetSdk 34` / `compileSdk 34` | 按产品要求；见 §2.1 的代价 |
| 架构 | MVVM + 单向数据流（`StateFlow<UiState>`），`ViewModel` + `UseCase` | 与现有 SSR 播种模式可对齐：原生端「首屏先渲染缓存快照，再静默刷新」 |
| 网络 | **OkHttp 4.12 + Retrofit 2.11 + kotlinx.serialization** | 45 条路由用接口声明最省事；`Json { ignoreUnknownKeys = true }` 保证服务端加字段不炸 |
| 依赖注入 | **Hilt**（KSP）；若想更快构建可用手写 `AppContainer` | Hilt 的收益在 `@HiltViewModel` 与测试替换 |
| 导航 | **Navigation Compose**（type-safe routes，`@Serializable` 路由对象） | 四 Tab + 二级页；`/dashboard/match` 等路径可 1:1 对应到 route |
| 本地存储 | **DataStore Proto** + Tink/Keystore 包裹的会话文件；**不引入 Room** | 没有离线需求；只需要「会话 + 上次快照 + 提醒时间」 |
| 定时 | **AlarmManager（精确，带降级）+ WorkManager（周期 15 min 兜底）** | 无推送情况下唯一的揭晓触达手段，见 §6.4 |
| 二维码 | **ZXing core 3.5.x**（纯 Java，无原生依赖） | 生成优惠券/邀请二维码；不申请相机权限 |
| 崩溃与埋点 | **Sentry Android**（可关）| Web 端已用 `@sentry/nextjs`；不要用 Firebase（国内无 GMS） |
| 测试 | JUnit5 + Turbine + **Roborazzi**（JVM 截图）+ Compose UI Test（真机） | CLI 环境没有 Layout Inspector，截图测试是唯一的视觉回归手段 |
| 构建 | Gradle Kotlin DSL + version catalog，AGP 8.5+（需 Gradle 8.9+/JDK 17+，本机 JDK 21 可用） | 无 Android Studio 场景下 `./gradlew` 是唯一入口 |

### 2.1 `minSdk 23` 的真实代价（请确认是否为硬需求）

API 23 = Android 6.0（2015 年）。选择它换来的是极旧机型覆盖，代价是：

1. **没有 `java.time`**：必须开启 **core library desugaring**（`isCoreLibraryDesugaringEnabled = true` + `desugar_jdk_libs`），否则所有时间计算要么崩要么写退化代码。本项目**重度依赖时间**（报名截止、揭晓倒计时、优惠券有效期），这一项是刚性成本。
2. **没有通知渠道（26+）**：建通知必须先判断版本，26 以下走裸 `Notification.Builder`。
3. **没有自适应图标（26+）**：需要同时提供 legacy PNG 与 adaptive icon。
4. **TLS**：API 23 只到 TLS 1.2（无 1.3），且默认加密套件较旧 —— 需要确认 `api.lilink.top` 的证书链与套件在 API 23 上可协商（`openssl s_client -tls1_2 -connect api.lilink.top:443`）。
5. **Compose 在 2 GB 内存机型上首帧较慢**：需要 baseline profile + 启动预初始化；这类机型占校园用户比例很低。
6. **无法测量**：APK 直分发拿不到设备分布数据，等上线后才知道是否真的有人用 23。

> 建议：**声明 23、按 26+ 优化**，并在 CI 里加一台 API 23 模拟器做「能装能启动」的冒烟测试。

### 2.2 明确不做的

- **不做服务端推送**：FCM 需 GMS（国内机型大量缺失），厂商通道（小米/华为/OPPO/vivo）需要应用市场上架与开发者资质，与「纯 APK 分发」冲突。替代方案见 §6.4。
- **不做商家扫码**：扫码核销属于商家端，`/merchant` 是独立会话域，不进用户 App。
- **不做应用商店上架、不做内购、不做 App 内支付**：VIP 在 App 里**只读**（权益说明 + 当前状态 + 到期时间），「购买 / 激活」一律 `Intent.ACTION_VIEW` 跳系统浏览器打开 `https://www.lilink.top/dashboard/vip`，激活码也在网页填。App 不引入任何支付 SDK，也不申请任何支付相关权限。
- **不做离线编辑**：所有写操作要求联网，失败即提示重试（与 Web 行为一致）。

---

## 3. 目标架构

```
LiLink-android/
├─ app/                          # 单 Activity，Compose 导航宿主
├─ core/
│  ├─ designsystem/              # Theme/Color/Type/Spacing、Button/Card/Sheet/Field 等原子组件
│  ├─ network/                   # OkHttp + Retrofit + CookieJar + 错误映射 + 维护页拦截
│  ├─ datastore/                 # 会话、快照缓存、提醒登记表
│  ├─ common/                    # 时间/货币/文本格式化（对应 dashboard/_lib/format.ts）
│  └─ testing/                   # golden fixtures 解析与断言工具
├─ domain/                       # 纯 Kotlin：AgendaBuilder、MatchEstimate、HardMatch、
│                                # QuestionnaireModel、Totp、AutosaveQueue —— 无 Android 依赖
├─ data/                         # Repository（api + datastore 组合，唯一可信来源）
└─ feature/
   ├─ auth/        # 登录、注册（个人/学校）、找回密码、验证码输入
   ├─ home/        # 首页：问候、揭晓倒计时、任务卡、优惠券角标
   ├─ match/       # 我的匹配：状态机四态 + 匹配信 + 历史列表/详情 + 举报
   ├─ profile/     # 我的资料：名片、问卷、硬性条件、联系方式、学历认证、学校排除
   ├─ account/     # 用户中心：VIP、设置、注销、退出
   └─ benefits/    # 优惠券（列表 + 动态码）、邀请、VIP 激活
```

依赖方向严格单向：`feature → data → domain`，`domain` 不依赖 Android，`core:*` 不依赖 `feature:*`。

```
┌────────────────────────────── app ──────────────────────────────┐
│ MainActivity (edge-to-edge)                                      │
│  NavHost: bottomBar = 首页 / 我的匹配 / 我的资料 / 用户中心        │
│   ├─ feature/home      ← HomeViewModel   ← DashboardRepository   │
│   ├─ feature/match     ← MatchViewModel  ← DashboardRepository   │
│   ├─ feature/profile   ← ProfileViewModel← ProfileRepository     │
│   ├─ feature/account   ← ...                                     │
│   └─ feature/benefits  ← CouponViewModel ← CouponRepository      │
├────────────────────────────── data ─────────────────────────────┤
│ Retrofit API (45 路由) │ SessionStore (加密) │ SnapshotCache       │
│ ReminderScheduler (AlarmManager + WorkManager)                   │
└─────────────────────────────────────────────────────────────────┘
```

### 3.1 会话与鉴权（无 Bearer 的情况下）

1. 登录 `POST /v1/auth/login`（或 `register` / `reset-password`）成功后，响应里 `Set-Cookie: lilink_token=...; HttpOnly; Secure; SameSite=Lax; Path=/; Max-Age=1209600`。
2. 自定义 `PersistentCookieJar` 实现 `CookieJar`：`saveFromResponse` 时把 cookie 序列化后写入加密文件（Android Keystore 生成的 AES-GCM 密钥包裹），`loadForRequest` 时还原。
3. 启动时并发做两件事：读缓存快照渲染首屏 + `GET /v1/auth/me` 校验会话。401 → 清会话 → 登录页（带 `redirect` 参数）。
4. 全局 `Authenticator`/`Interceptor`：任何 401 都触发一次 `SessionExpired` 事件（`SharedFlow`），由 `MainActivity` 统一导航，避免每个页面各写一遍。
5. **不做**「记住密码」：登录态即 cookie，密码不落盘。

> 服务端不可改，所以**没有续期端点**：14 天（`USER_SESSION_TTL_DAYS` 默认值）到期后必须重新走邮箱验证码登录。App 要在 401 时记住当前页面，登录成功后原地回跳，避免「刚填完问卷就被踢回首页」。

### 3.2 错误与状态处理约定

| 服务端 | 原生处理 |
| --- | --- |
| 400 `message` 为英文数组 | 取第一条 → `ApiErrorMessages` 映射中文，映射不到则展示原文 |
| 401 | 清会话 + 跳登录（保留回跳目标） |
| 409（`contact-preferences` 的 `revision` 冲突） | 静默重新拉取最新 `revision` 后重放一次，再失败才提示 |
| 429 | 按接口给倒计时（验证码 30 s、登录 60 s），并禁用按钮 |
| 503 + `Retry-After` | 维护页：`系统维护中，请稍后再试（N 秒）`，`health` 轮询恢复 |
| 网络异常 | 首屏用缓存快照 + 顶部「离线，显示的是上次数据」条；写操作不自动重试（无幂等键） |

### 3.3 首屏数据流（与 Web 的 SSR 播种对齐）

Web 是「服务端取数 → 注入初始 props → 客户端水合」。原生等价物：

```
onStart → 读 SnapshotCache(上次 dashboard + 时间戳) → 立即渲染（骨架屏仅首装）
        → 并发 GET /me/page-bootstrap/home → 成功后覆盖并回写缓存
        → 若 nowMs - cachedAt > 5min 显示「更新中」指示
```

这样弱网下的体验与 Web 的「秒出首屏」一致，也不会出现白屏。

---

## 4. 设计系统映射（「相似的 UI 风格」怎么落地）

### 4.1 令牌 → Compose Theme

`apps/web/src/styles/tokens.css` 已经是完整的设计令牌表，直接映射：

| Token | 值 | Compose |
| --- | --- | --- |
| `--color-canvas` | `#faf8f5` | `colorScheme.background` |
| `--color-surface` | `#ffffff` | `colorScheme.surface` |
| `--color-surface-muted` | `#f2eee8` | 自定义 `LocalSurfaceMuted` |
| `--color-text` | `#1a1210` | `onBackground` |
| `--color-text-secondary` | `#6b5b50` | `onSurfaceVariant` |
| `--color-brand` | `#8b3a4a` | `primary` |
| `--color-brand-soft` / `-tint` / `-ink` | `#f5dde3` / `#fbe9ee` / `#5d2330` | 扩展 `BrandSoft/BrandTint/BrandInk` |
| `--color-accent` | `#c8756a` | `secondary` |
| `--color-gold` | `#c9a86a` | 扩展 `Gold`（VIP/等待态） |
| `--color-danger/success/warning` | `#b8423a` / `#2a7d62` / `#b6802a` | `error` + 扩展 |
| `--radius-xs..pill` | `0.5 / 0.75 / 1 / 1.5 / 2 rem / 999px` | `Shapes`（`xs 8dp, sm 12dp, md 16dp, lg 24dp, xl 32dp`） |
| `--shadow-xs..lg` | 4 档柔和阴影 | `Modifier.shadow(elevation, ambientColor = …)` |
| `--tabbar-height` / `--appbar-height` | `4.5rem` / `3.75rem` | `72.dp` / `60.dp` |
| `--font-display` | `"Iowan Old Style", "Palatino Linotype", "Songti SC", serif` | `FontFamily.Serif`（Android 中文落到 **Noto Serif CJK**，观感接近宋体标题） |
| `--font-body` | `"Inter", "PingFang SC", "Noto Sans CJK SC", sans-serif` | `FontFamily.Default`（落到 **Noto Sans CJK SC**） |

**关键结论：不需要打包字体。** Web 端的 display 字体是系统衬线族栈，Android 上 `FontFamily.Serif` 即可得到同类观感；`apps/web/public/fonts/long-cang.woff2`（手写体）只用于品牌标，App 端用矢量 logo 代替即可，能省 2–4 MB。若产品坚持手写体标题，需先子集化并转 TTF。

### 4.2 组件清单（按 Web 的 BEM 类名对应）

| Web（`components/ui` + 全局类） | 原生组件 |
| --- | --- |
| `ui-button`（primary/secondary/ghost，loading 态） | `LLButton`（含 `CircularProgressIndicator` 内联） |
| `ui-card` / `semantic-*` | `LLCard`（白底 + 1 dp 边框 + 16 dp 圆角 + shadow-xs） |
| 表单 `Field` / `Input` / `Select` / `FormMessage` | `LLTextField` / `LLSelect` / `LLFieldError` |
| 底部 `nav.tabbar`（4 项 + 安全区） | `NavigationBar` + `WindowInsets.navigationBars` |
| `sheet.module.css` 底部弹层 | `ModalBottomSheet`（Material3，圆角 24 dp） |
| `ReportDialog` / 各类确认框 | `AlertDialog`（自定义宽度） |
| Toast | `Snackbar`（`SnackbarHost`） |
| 骨架/空态/错误态 | `LLSkeleton` / `LLEmptyState` / `LLErrorState` |

### 4.3 视觉保真检查清单

- 圆角：卡片 16 dp、弹层 24 dp、按钮 pill（`RoundedCornerShape(999.dp)`）。
- 阴影极淡：`elevation 1–2 dp` + `ambientColor = Color(0x0A281810)`，不要 Material 默认的重阴影。
- 分隔线：`1.dp` + `#1A2C1810`（10% 墨色），不是纯灰。
- 标题用衬线、正文用无衬线；数字用 `FontFeatureSetting("tnum")`（`font-variant-numeric: tabular-nums` 的等价物）。
- 页面背景永远是 canvas `#faf8f5`，卡片白，绝不用纯白页面。
- edge-to-edge：`enableEdgeToEdge()` + 每个页面处理 `statusBars`/`navigationBars`，与 Web 的 `viewport-fit=cover` + `env(safe-area-inset-*)` 对应。

---

## 5. 页面清单与工作量

> 人日为「熟悉 Kotlin/Compose 的 1 名工程师」的净开发时间，不含评审与联调等待。

| # | 页面 / 模块 | Web 参照 | 原生要点 | 人日 |
| --- | --- | --- | --- | --- |
| 1 | 启动与导航骨架 | `AppShell.tsx`（201） | 4 Tab + 安全区 + 返回键策略 + 深链入口 | 1.5 |
| 2 | 登录 | `/login` | 邮箱+密码、错误映射、429 倒计时 | 1.5 |
| 3 | 注册（学校/个人双入口） | `/register/*` | 6 位验证码（`SMS`/`one-time-code` 自动填充用 `AutofillHints`）、邀请码透传 | 2.5 |
| 4 | 找回密码 | `/forgot-password` | 两步（发码 → 重置），复用验证码组件 | 1 |
| 5 | 首页 | `HomeOverview.tsx`（437）+ `agenda.ts`（431） | 问候、倒计时（每秒刷新但用 `remember` 冻结文案避免抖动）、5 类任务卡、活动条、优惠券角标 | 4 |
| 6 | 报名意向弹层 | `IntentSheet` | FRIEND/DATE/BOTH 三选、撤回、截止后只读 | 1 |
| 7 | 我的匹配 | `match-client.tsx`（189）+ letter | 四态：无匹配 / 已揭晓待查看 / 已送达 / LIMITED；联系方式展示与举报 | 3.5 |
| 8 | 匹配历史 | `/dashboard/match/history`（73） | 列表 + 详情弹层 + 受限原因文案 | 1.5 |
| 9 | 我的资料 | `profile-client.tsx`（276）+ self/partner（735） | 名片（昵称/一句话介绍）、自动保存、字段校验、`attention` 高亮 | 5 |
| 10 | 问卷编辑器 | 题型组件 + `question-components.module.css` | SCALE 滑杆 / SINGLE_SELECT / MULTI_SELECT（含 `selectionLimit`）、必填与待确认态、提交前校验 | 4 |
| 11 | 硬性条件表单 | `hard-match-form.ts` + `profile-school-exclusions.tsx`（206） | 学校/学历/性别偏好 + 排除名单 | 2.5 |
| 12 | 联系方式编辑 | `contact-editor.tsx`（201） | 渠道类型 + 值 + `revision` 乐观锁 | 1.5 |
| 13 | 用户中心 | `/dashboard/me`（61）+ education card | 身份卡、VIP 入口、学历认证入口、设置、注销、退出 | 2 |
| 14 | 优惠券 | `coupons-client.tsx`（120）+ `coupon-code-dialog.tsx`（210） | keyset 分页、TOTP 动态码（1 s 刷新 + 60 s 兜底重拉密钥）、复制码、已读回写 | 3 |
| 15 | 邀请 | `referrals-client.tsx`（263）+ share sheet（183） | 邀请码、人数统计、系统分享、本地生成二维码 | 2 |
| 16 | VIP（只读） | `vip-client.tsx`（240） | 权益说明 + 状态卡 + 到期时间；购买/激活跳浏览器，**App 内无支付** | 1.5 |
| 17 | 学历认证 | `education-form.tsx`（107） | 邮箱验证码流程 | 1 |
| 18 | 设计系统与主题 | `tokens.css` + `components/ui` | 上面的令牌与 12 个原子组件 | 3 |
| 19 | 通用能力 | — | 骨架屏/空态/错误态/离线条/Snackbar/维护页 | 2 |
| 20 | 会话、缓存、提醒 | `app/auth-session.tsx` | CookieJar、加密存储、快照缓存、AlarmManager | 3 |
| **合计** | | | | **47** |

> 说明：47 人日是「逐屏净开发时间」，**不含** P0 工程地基（3 人日）与 P5 发布打磨（4 人日），因此下表的合计为 **54 人日**。

### 5.1 分期计划

| 阶段 | 内容 | 交付物 | 人日 |
| --- | --- | --- | --- |
| **P0 地基** | `git init`、CLI 装 SDK、Gradle 骨架、签名、CI、**`tools/agent` 取证脚本（§8.5）**、Xperia 联调打通 | 能装到真机、能打 release APK 的空壳，且 Agent 可自证「装-启-截图-日志」 | 3 |
| **P1 骨架与认证** | 设计系统（18）、导航（1）、通用态（19）、会话/缓存/提醒（20）、登录（2）、注册（3）、找回（4） | 登录后看到真实空首页 | 14.5 |
| **P2 资料** | 名片（9）、问卷全题型（10）、硬性条件（11）、联系方式（12） | 资料可改可提交，达到 Web 的报名门槛 | 13 |
| **P3 匹配主环** | 首页（5）、意向弹层（6）、匹配（7）、历史（8） | 完整走完一个周期：报名 → 揭晓 → 看匹配 | 10 |
| **P4 权益** | 用户中心（13）、优惠券动态码（14）、邀请（15）、VIP（16）、学历（17） | 权益闭环 | 9.5 |
| **P5 打磨与分发** | 离线/错误态回归、R8、baseline profile、深链、更新检查、截图与 README | GitHub 上第一个正式 APK | 4 |
| | | **合计** | **54** |

**1 人全职 ≈ 12.5 周（含 15% 缓冲）；每周 20 小时 ≈ 25 周；2 人并行（P2/P3 拆分）≈ 7 周。**

> 想更早见到可用版本：**P0–P3 结束（40.5 人日）就是「能注册、能填资料、能报名、能看匹配」的核心闭环**。此时优惠券/VIP/邀请页可先用系统浏览器打开 `www.lilink.top` 对应页面兜底 —— 主流程仍是全原生，不构成套壳。

---

## 6. 关键机制

### 6.1 优惠券动态二维码（必须与 Web 逐位一致）

```kotlin
// 60 秒周期 / 6 位 / SHA1 / 窗口 ±1，等价于 packages/shared/src/coupon-totp.ts
val counter = (System.currentTimeMillis() / 1000) / 60
val mac = Mac.getInstance("HmacSHA1").apply { init(SecretKeySpec(base32Decode(secret), "HmacSHA1")) }
val hash = mac.doFinal(ByteArray(8) { i -> (counter shr (8 * (7 - i))).toByte() })
val offset = hash[19].toInt() and 0x0f
val binary = ((hash[offset].toInt() and 0x7f) shl 24) or
             ((hash[offset + 1].toInt() and 0xff) shl 16) or
             ((hash[offset + 2].toInt() and 0xff) shl 8) or
             (hash[offset + 3].toInt() and 0xff)
val code = (binary % 1_000_000).toString().padStart(6, '0')
```

- **对拍方案**：在仓库里离线跑一次 `node --test packages/shared`（或写个 10 行脚本）生成 20 组 `(secret, epochSecond, token)` 向量，作为 Kotlin 单测的 golden 数据。这是唯一能保证「App 出的码到店能扫」的手段。
- 二维码内容 `https://www.lilink.top/r/<CODE>#t=<TOKEN>`，用 ZXing `QRCodeWriter` 生成 `BitMatrix` → `Bitmap`，前景 `#1a1210`、背景白、边距 0（与 Web 的 `qrcode` 参数一致）。
- 刷新：`while(true) { delay(1000); if (second % 60 == 0) relaunchToken() }`，并在 `ON_RESUME` 时立刻重算（防后台冻结算错）。
- 界面需同时显示 6 位数字（离线兜底：店员可手输 `CODE-TOKEN`）。

### 6.2 首页任务卡（`AgendaBuilder`）

`agenda.ts` 的语义必须逐条搬：5 种卡片 ID、优先级 `high/medium/low`、`sortOrder`、以及每种状态下的文案。建议：

1. 把 `agenda.ts` 的 4 个生成函数（`matchAgendaItems` / `participationItem` / `profileItem` / `questionnaireItem`）原样翻成 Kotlin，**保留函数名与排序常量**，便于日后对齐 diff。
2. 单测直接复用 Web 的 fixtures（`apps/web/src/app/dashboard/match/match.fixtures.ts` 与 `_lib/*.test.ts` 里的构造），断言「同样的 dashboard + nowMs → 同样的卡片序列与文案」。
3. **服务端不可改，所以没有「下沉」这条退路**：唯一护栏是 §10.1 的跨语言对拍流水线 —— 每次改 `agenda.ts` 的文案或排序，Android 侧的对照测试必须同步通过。

### 6.3 自动保存

Web 用 `autosave-queue.ts`（顺序队列 + 去抖 + 冲突重放）。原生可以更简单：

```
输入 → 400 ms debounce → PATCH 全量 profile → 成功: 更新基线 / 失败(409): 重拉后重放一次
离开页面或 5 s 无输入 → 强制 flush
```

`PUT /me/profile` 是幂等的全量替换，不需要队列；但**必须**在 `onStop` 时 flush，否则用户切后台会丢字。

### 6.4 揭晓提醒（无推送条件下的唯一触达）

数据来源：`GET /me/page-bootstrap/home` 里的 `currentCycle.revealAt`（ISO 8601，UTC）。

1. 每次成功拉取首页后，把 `revealAt` 写入 `ReminderStore`，并 `AlarmManager` 登记一条「揭晓前 10 分钟」的闹钟。
2. `targetSdk 34` 下 `SCHEDULE_EXACT_ALARM` **默认不授予**（非闹钟/日历类应用）：
   - `alarmManager.canScheduleExactAlarms()` 为真 → `setExactAndAllowWhileIdle`；
   - 为假 → `setWindow(…, 15 min)`（Doze 下可能延后，可接受），并在首次进入首页时用一句话引导用户去「设置 → 特殊权限」开启（不要弹系统权限框硬闯）。
3. `WorkManager` 每 15 分钟（最小周期）跑一次轻量 `GET /me/dashboard`（仅当距上次同步 > 10 min），用于发现「新匹配已揭晓」并补发通知 —— 这是 Doze 下最可靠的兜底。
4. `BOOT_COMPLETED` 接收器重建闹钟（需 `RECEIVE_BOOT_COMPLETED` 权限）。
5. 通知需要 `POST_NOTIFICATIONS`（API 33+）运行时授权；用户拒绝则退化为「首页角标」。
6. 通知点击 → `PendingIntent` 直接进 `MainActivity`（API 31+ 禁止 trampoline，必须带 `FLAG_IMMUTABLE`）。
7. **文案**：「今晚 21:00 揭晓」「本轮匹配已揭晓，去看看 TA」。通知内容**不得包含对方姓名或联系方式**（锁屏可见性风险）。

### 6.5 深链（服务端零改动的限制）

不能部署 `assetlinks.json`，因此**拿不到已验证的 App Links**。实际有三层可用手段：

| 手段 | 需服务端改动 | 体验 |
| --- | --- | --- |
| 自定义 scheme `lilink://match/<cycleId>` | 否 | 100% 可靠，但只适合 App 内部与通知跳转 |
| **未验证**的 https intent-filter（`https://www.lilink.top/i/*`） | 否 | 系统弹「用浏览器 / 用 LiLink 打开」选择器（Android 12+ 明确如此），不是静默直达，但能进 App 并读到 `code` |
| 已验证 App Links | **需要** | 静默直达。放弃 |

落地设计：

- 分享文案 = 网页链接 `https://www.lilink.top/i/<code>` + APK 下载链接。未装 → 浏览器落地页；已装 → 选择器里可选 App。
- 邀请页额外显示 8 位邀请码 + 复制按钮，兜底「对方装了 App 但点的是别的入口」。
- `https://www.lilink.top/r/<code>#t=<token>` **不注册** intent-filter，商家核销永远走浏览器（`#t=` 片段本来也不会传给客户端）。
- 通知与 App 内部跳转统一用 `lilink://`，不依赖 https。

### 6.6 应用更新（GitHub 分发）

`version.json` 放在 **Android 仓（或公开的 releases 仓）**，与 `lilink.top` 无关：

```
GET https://raw.githubusercontent.com/<owner>/<repo>/main/version.json
  { "versionCode": 42, "versionName": "1.4.0", "url": ".../lilink-1.4.0.apk",
    "sha256": "...", "notes": "...", "minSupported": 30 }
```

- 用 raw 而不是 GitHub API（API 未认证 60 次/小时/IP，校园 NAT 会打满）。
- 下载到 `context.getExternalFilesDir(null)/updates/`（**不需要存储权限**），校验 SHA-256，`FileProvider` + `ACTION_VIEW` + `FLAG_GRANT_READ_URI_PERMISSION` 拉起安装器。
- API 26+ 需要用户授予「安装未知应用」；API 23–25 是全局开关。引导文案要按版本分支。
- `minSupported > 当前 versionCode` → 强制更新页（用于服务端不兼容变更）。

### 6.7 安全

- `network_security_config.xml`：`cleartextTrafficPermitted="false"`；**仅 debug 变体**允许用户 CA（`<debug-overrides>`），这样 Magisk 装 mitmproxy 证书不必改正式包。
- **补信任锚（已在 P0 落地）**：`api.lilink.top` 用的是 Let's Encrypt 2025 代链 `api.lilink.top ← YE2 ← Root YE ← ISRG Root X2`，API 23–25 的系统库（API 25 只有 156 个 CA）里没有后两者，握手直接失败：`SSLHandshakeException: Unacceptable certificate: CN=YE2, O=Let's Encrypt, C=US`。服务端不可改，所以随包内置 `ISRG Root X2` 自签根（`app/src/main/res/raw/isrg_root_x2.pem`，有效期到 2040），由 `core/net/TlsTrust.kt` 的复合 `X509TrustManager` 与系统库合并。**只多信这一个公共根，不改主机名校验，API 26+ 上等同无效**。
- 不记录 `Authorization`/cookie/联系方式到 logcat；`HttpLoggingInterceptor` 仅 debug 且 `redactHeader("Cookie")`。
- 匹配信页面可选 `FLAG_SECURE`（防截屏外泄联系方式）——建议做成设置项，默认关闭（用户常要截图分享给朋友）。
- R8 全开 + `-keep` 规则（kotlinx.serialization、Retrofit 接口、Hilt 生成类）；`isMinifyEnabled = true`、`isShrinkResources = true`。
- 不集成任何广告/统计 SDK（Sentry 可选），隐私说明可写得极短：只收集邮箱、资料、问卷答案、匹配记录。

---

## 7. 服务端零改动：放弃什么、怎么补

逐项核对过：App 需要的 6 个领域（账号、资料、匹配、优惠券、邀请、VIP）**全部由现有 45 条路由覆盖，没有功能缺口**。零改动真正的代价只有下面五项，且都有客户端侧替代：

| 原本想要的 | 需要服务端做什么 | 客户端替代 | 代价 |
| --- | --- | --- | --- |
| App Links 自动验证 | 部署 `/.well-known/assetlinks.json` | 未验证的 https intent-filter + 自定义 scheme（§6.5） | 点邀请链接会弹选择器，转化率略降 |
| `GET /me/agenda`（任务卡下沉） | 新端点 + Web 同步切换 | Kotlin 逐条移植 `agenda.ts` + **跨语言对拍流水线**（§10.1） | 产品改文案要改两处，靠对拍测试兜住 |
| `POST /auth/refresh` | 新端点 | 14 天会话（`USER_SESSION_TTL_DAYS`）+ 全局 401 回登录 | 长期不打开会掉登录，需邮箱验证码重登 |
| `GET /app/version` 版本协商 | 新端点 | GitHub raw 上的 `version.json`（§6.6） | 依赖 GitHub 可达性，需镜像 |
| 设备令牌 / 服务端推送 | 新表 + 厂商通道 + 资质 | 本地闹钟 + WorkManager 15 min 轮询（§6.4） | App 被彻底杀死时无法实时触达 |

> 也就是说：**没有任何一项是「做不了」，只有推送与深链的体验降级，以及 agenda 的双份维护成本。** 后者用 §10.1 的流水线控制，前者靠产品侧运营补偿（揭晓日引导打开 App）。

---

## 8. 工程与工具链（无 Android Studio）

### 8.1 一次性环境（CLI only）

```powershell
# 1) 命令行工具（解压到 C:\Android\cmdline-tools\latest）
#    https://developer.android.com/studio#command-tools  →  commandlinetools-win-*.zip
$env:ANDROID_HOME = "C:\Android"
$env:Path += ";C:\Android\cmdline-tools\latest\bin;C:\Android\platform-tools"

# 2) 安装 SDK 组件（targetSdk 34 + 一台 API 23 冒烟 + 一台 API 34 行为验证）
sdkmanager --install "platform-tools" "platforms;android-34" "build-tools;34.0.0" `
  "cmdline-tools;latest" "emulator" `
  "system-images;android-34;google_apis;x86_64" "system-images;android-23;default;x86"
sdkmanager --licenses

# 3) 项目内：local.properties → sdk.dir=C\:\\Android
# 4) 签名（不入库）
keytool -genkeypair -v -keystore lilink-release.jks -alias lilink `
  -keyalg RSA -keysize 4096 -validity 10000
```

- **JDK**：本机 `21.0.12.1` 可直接用（AGP 8.5+/Gradle 8.9+ 支持 JDK 21）。若遇到 `Unsupported class file major version`，用 `JAVA_HOME` 指向 JDK 17。
- **Gradle**：用 wrapper（`gradle-8.9-bin`），首次生成需要一个临时 Gradle 或从官方下载 wrapper jar；之后全部 `./gradlew`。
- **版本**：`compileSdk 34`、`targetSdk 34`、`minSdk 23`；`buildToolsVersion 34.0.0`；AGP ≥ 8.2（支持 34），Kotlin 2.x（Compose 编译器插件 `org.jetbrains.kotlin.plugin.compose`）。

### 8.2 没有 Studio 时的替代手段

| Studio 功能 | CLI 替代 |
| --- | --- |
| 布局预览 | **Roborazzi/Paparazzi** JVM 截图测试，`./gradlew recordRoborazziDebug` 生成 PNG 直接看 |
| Layout Inspector | `adb shell dumpsys activity top` + Compose 语义树（`printToLog`） |
| Profiler | `adb shell perfetto` + `Perfetto UI`；启动耗用 `am start -W` |
| Logcat 面板 | `adb logcat -s LiLink:* AndroidRuntime:E` |
| 模拟器管理 | `avdmanager create avd -n api34 -k "system-images;android-34;google_apis;x86_64"` + `emulator -avd api34` |
| 依赖冲突 | `./gradlew :app:dependencies --configuration releaseRuntimeClasspath` |

### 8.3 Xperia 10 IV + Magisk 调试手册

设备是 21:9（1080×2520），正好压测「长页面 + 手势导航 + 底部安全区」。Magisk 带来的能力：

| 用途 | 命令 |
| --- | --- |
| 系统级 CA（抓包） | `adb push mitm.pem /sdcard/` → Magisk 模块挂载到 `/system/etc/security/cacerts`；或直接用 debug 变体的 `<debug-overrides>` |
| 静默安装 | `adb shell su -c "pm install -r /data/local/tmp/app.apk"` |
| 强制重启应用 | `adb shell su -c "am force-stop top.lilink.app"` |
| 绕过「安装未知应用」 | 调试期用 `su -c "pm install"` 完全跳过 UI |
| 抓通知 | `adb shell dumpsys notification --noredact` |
| 抓闹钟 | `adb shell dumpsys alarm | Select-String lilink` |
| 弱网/断网 | `adb shell su -c "svc wifi disable"`、`adb shell settings put global airplane_mode_on 1` |
| 时间旅行（测揭晓倒计时） | `adb shell su -c "date 2026-11-10 20:55:00"`（root 才可改；测完 `su -c "settings put global auto_time 1"` 恢复） |

**重要提醒**：Xperia 10 IV 出厂 Android 12，若只升到 13，则**看不到 targetSdk 34 的行为变更**（前台服务类型、精确闹钟、隐式 intent 限制等只在 Android 14 生效）。因此要把两台真机的职责分开：

| 设备 | 角色 |
| --- | --- |
| Xperia 10 IV（API 34，Magisk） | **行为验证主设备**：targetSdk 34 的权限/精确闹钟/隐式 intent/前台服务全部只在这里成立 |
| Alps `AI_player`（API 25，480×1120 @240dpi，无 GMS，Magisk） | **下限与窄屏验证**：`minSdk` 的实际地板、320dp 宽布局、无 GMS 时的降级路径、TLS 信任锚 |

- **API 23 冒烟仍未覆盖**：`system-images;android-23;default;x86` 镜像尚未安装，API 23 与 25 之间还有 `java.time`（desugaring 已开）与通知渠道差异，等真机或镜像到位再补。
- **两台同时插着时必须带 `-s`**：`adb` 会以 `more than one device` 失败；`tools/agent/*.ps1` 均已支持 `-Serial`。
- 冒烟脚本已可断言：`.\tools\agent\probe.ps1 -Serial <sn> -Fresh -TapText '检查后端连通性' -Expect 'HTTP 200'`。

### 8.4 仓库形态

建议**独立仓库 `LiLink-android`**，而不是塞进现有 npm monorepo：

- 理由：Gradle 与 npm workspaces 工具链完全不同；`npm run build` 不应被 Android 拖慢；CI 用 `paths` 过滤也更干净。
- 代价：与 `packages/shared` 无法代码共享 —— 但本来也只能手工移植（TS → Kotlin），共享价值有限。
- 若坚持单仓：放在 `apps/android/`，`package.json` 的 `workspaces` 不用改（只有 api/web/shared），CI 加 `apps/android/**` 触发的工作流即可。

### 8.5 Agent 驱动的开发-调试闭环（不做人工迁移）

实现与验证都不靠「人肉抄一遍、点一遍屏幕」，而是把「构建 → 装包 → 启动 → 取证 → 判定」全流程脚本化，让 Agent 每一轮都能自证，人只在阶段门与体感验收上介入。

**目录约定（Android 仓 `tools/agent/`）**

| 脚本 | 作用 |
| --- | --- |
| `build.ps1` | `./gradlew :app:assembleDebug --console=plain`，失败即输出首个 `e: ` 行 |
| `deploy.ps1` | `adb install -r`（root 设备走 `su -c pm install -r`，跳过「未知来源」UI） |
| `probe.ps1` | `am start -W`（冷启动耗时）+ `screencap` + `uiautomator dump` + `logcat -d -v time`（过滤 `AndroidRuntime`、`LiLink`、`StrictMode`、`ANR in`） |
| `flow.ps1` | `am instrument` 跑主链路（登录 → 报名 → 匹配），或 `input tap/text` 走关键补丁 |
| `root.ps1` | 封装需要 root 的动作：改系统时间（测倒计时）、断网、清数据、静默安装 |

**判定优先级：语义断言 > 截图回归 > 像素对比**

1. 所有可交互元素必须带 `Modifier.testTag(...)` 与中文 `contentDescription`；Agent 用 `uiautomator dump` 的 XML 断言「元素存在 + 文案正确 + 可点击」，这比截图稳定得多。
2. 视觉回归用 **Roborazzi**（JVM 内跑，不需要设备）：`recordRoborazziDebug` / `verifyRoborazziDebug`，diff 图落盘后由 Agent 读图判断是「预期变更」还是「回归」。
3. 日志判据固定：出现 `FATAL EXCEPTION`、`ANR in top.lilink.app`、或 debug 树里的 `ApiError` 结构化错误即失败；debug 的 `Timber` 输出必须脱敏（不打印 cookie、联系方式）。

**「不是人工迁移」的具体含义**

- `agenda.ts` / `match-estimate.ts` / `hard-match.ts` 由 Agent 对照 TS 源码**逐函数**翻成 Kotlin，保持函数名与常量名一致，方便日后 diff；
- 正确性不靠人读代码，而靠 §10.1 的**跨语言对拍流水线**机械验证（同一批 fixtures，Node 侧输出 vs Kotlin 侧输出必须逐字段相等）；
- 文案不靠 Agent 发挥：先把 §13 第 4 步的文案对照表落到仓库里（能直接生成 `strings.xml`），Agent 只做映射，不改字。

**边界**：Agent 不进设计决策（留白、字号、动效节奏）与真机体感（滑动跟手、键盘遮挡）；这两项必须人看。

---

## 9. 分发（GitHub 纯 APK）

### 9.1 前置判断：仓库必须公开

GitHub 的 Release 附件**在私有仓库中不对未登录用户开放**。因此「GitHub 纯 APK 分发」意味着：

- 方案 A：整个仓库公开（含 Web/API 源码）。要先做一次**密钥与配置审计**（`.env*`、`docker-compose.*`、任何硬编码的 JWT/SMTP/Sentry DSN）。
- 方案 B：私有主仓 + **单独一个公开的 `LiLink-releases` 仓库**，只放 APK、`version.json`、CHANGELOG。推荐 B。

### 9.2 发布流水线

```
tag v1.4.0 → GitHub Actions (ubuntu-latest)
  → setup-java 21 + gradle/actions/setup-gradle
  → ./gradlew :app:assembleRelease  (keystore 从 secrets 解码)
  → apksigner verify --print-certs
  → 生成 SHA-256 与 version.json
  → gh release create v1.4.0 lilink-1.4.0.apk version.json --notes-file CHANGELOG.md
```

- `versionCode`：`git rev-list --count HEAD` 或 CI 的 `run_number`（单调递增，不复用）。
- **keystore 必须离线备份两处**：GitHub Secret 只是副本，Secret 丢失 + 本地丢失 = 无法再更新（同包名签名不一致，用户必须卸载重装）。
- 国内可达性：GitHub Release 直链在校园网经常 100 KB/s 以下甚至超时。建议同时提供一个镜像（自建对象存储/Cloudflare R2/校园网盘），并在 README 里写明。别用 `raw.githubusercontent.com` 做更新检查的唯一下载源。

### 9.3 安装说明（README 必写）

1. 允许「安装未知来源应用」（Android 8+ 是逐应用授权）。
2. 下载后如提示「解析包错误」→ 多半是 32 位机型或下载不完整（校验 SHA-256）。
3. 首次启动会请求通知权限（用于揭晓提醒），可拒绝，功能不受影响（只是没有提醒）。

---

## 10. 测试策略

| 层 | 工具 | 覆盖 |
| --- | --- | --- |
| 单元 | JUnit5 + `kotlinx-coroutines-test` + Turbine | `AgendaBuilder`（对照 Web fixtures）、`Totp`（对照 node 生成的向量）、`MatchEstimate`、时间格式化、错误映射 |
| 契约 | 手动下载的 JSON fixtures（从 `apps/api` 的 e2e 或 `apps/web` 的 MSW handler 抄） | `ignoreUnknownKeys = true` 前提下的解析健壮性 |
| 截图 | **Roborazzi**（Robolectric，JVM 内跑，无需设备） | 四 Tab + 匹配四态 + 优惠券弹层，作为视觉回归基线 |
| UI | Compose UI Test（`androidTest`，跑在 Xperia 上） | 登录 → 首页 → 报名 → 匹配 的主链路 |
| 冒烟 | `./gradlew connectedDebugAndroidTest` 或 `adb shell am instrument` | API 23 模拟器上「装、启、登录」 |
| 手工 | 真机 + 弱网 + 改系统时间 | 揭晓倒计时、通知、二维码刷新的边界 |

CI 里能跑的只有单元 + 截图（GitHub runner 跑 Android 模拟器不稳定），UI 测试留在本地 `./gradlew`。

### 10.1 跨语言对拍（agenda 双份的唯一护栏）

服务端不能下沉逻辑，`agenda.ts` 与 `AgendaBuilder.kt` 就必须长期保持一致。做法是把「一致性」变成 CI 里的失败条件：

1. 在 Web 仓放一个 30 行脚本 `tools/dump-agenda.mjs`：读 fixtures 的 JSON（`{dashboard, nowMs, contactPreferences, counterpartDisplayName, questionnaire}`），调用 `resolveAgenda()`，输出规范化 JSON。
2. 用 **Node 24 的原生 TS 类型擦除**直接跑（`node --experimental-strip-types tools/dump-agenda.mjs`），不需要 tsx/ts-node。
3. Android 仓的 CI（或本地 pre-push）先 `git clone <web 仓> && git checkout <pinned-sha>`，跑上述脚本得到 `expected.json`；再跑 `./gradlew :domain:test --tests "*AgendaParityTest"`，把 Kotlin 输出与 `expected.json` 逐字段比较。
4. 每新增一个「卡片状态」fixture，两边同时加。

成本约 0.5 人日，收益是把「文案/顺序漂移」这类最难靠人眼发现的问题变成红灯。同样的手法可用于 `MatchEstimate` 与 `HardMatch`（它们有纯函数边界，更容易对拍）。这条流水线同时是 §8.5 Agent 闭环的一部分：Agent 改完 Kotlin 就地跑对拍，不需要人逐一比对。

---

## 11. 风险登记

| 风险 | 概率 | 影响 | 缓解 |
| --- | --- | --- | --- |
| **双端逻辑漂移**（agenda/估算/资格判断各写一遍） | **高** | 高 | 逐条移植 + §10.1 跨语言对拍流水线（服务端不可改，对拍是唯一护栏）；产品文案变更走「同一 PR 改两边」清单 |
| 问卷编辑器低估（题型看似 3 种，实际含关注态/待确认态/联动校验） | 高 | 中 | P2 资料阶段按 13 人日排期；先做只读展示再放开编辑，避免一次做全 |
| `minSdk 23` 上的 desugaring/TLS 问题 | 中 | 中 | P0 就在 API 23 模拟器验证一次「装+启+登录」；TLS 用 `openssl` 预检 |
| Xperia 非 Android 14，测不到 targetSdk 34 行为 | 高 | 中 | API 34 模拟器补位（§8.3） |
| 无推送 → 揭晓日用户流失 | 高 | 高 | 本地闹钟 + 15 min WorkManager 兜底 + 邮件（服务端已有）；产品侧加「揭晓日打开 App」激励 |
| keystore 丢失 | 低 | 致命 | 离线双备份 + 密码管理器 |
| GitHub 在国内不可达 | 中高 | 高 | 镜像下载 + 校园网内分发（群文件/网盘），README 双链接 |
| 用户不信任侧载 APK（"是不是病毒"） | 中 | 中 | 公开源码 + 公开构建流水线 + SHA-256 + 最小权限（无相机/通讯录/定位） |
| 法务：APP 备案义务 | 中 | 中 | 直分发避开了商店审核环节，但**备案义务在法理上仍存在**；校园推广前建议咨询，至少准备好主体资质 |
| 人力：1 人 + 54 人日 | 高 | 高 | 先交付 P0–P3 的核心闭环（40.5 人日），权益页用浏览器兜底，按使用数据决定后续 |

---

## 12. 待确认的决策点

1. **源码公开范围**：整仓公开（方案 A）还是「私有主仓 + 公开 releases 仓」（方案 B，推荐）？
2. **仓库形态**：独立 `LiLink-android` 仓（推荐）还是放进现有 monorepo 的 `apps/android/`？
3. **`minSdk 23` 是硬需求吗**：若可提到 26，能省掉 desugaring、通知渠道分支、自适应图标三处历史包袱。
4. **邀请链路的降级可接受吗**：服务端不可改 ⇒ 无 App Links 静默直达，只能「选择器 + 邀请码兜底」。若不可接受，后续唯一出路是在 `www.lilink.top` 放一份 `assetlinks.json`（一次性的静态文件，不是改 API）。
5. **首版范围**：先发 P0–P3 的核心闭环（40.5 人日，权益页跳浏览器），还是等 P4 权益做完再发（54 人日）？
6. **包名与签名主体**：`top.lilink.app`？签名主体是团队还是公司（影响日后能否迁到商店）？
7. **通知文案与隐私边界**：锁屏通知能否出现「匹配成功」字样（会暴露使用者身份）？

---

## 13. 建议的下一步（不写代码）

1. `git init` 现有仓库并首次提交 —— 现在没有版本控制，任何重构都没有退路。
2. 装 CLI 工具链 + 打出第一个空壳 APK 装到 Xperia（半天，验证 §8 全部假设），同时落地 `tools/agent/` 的四个脚本 —— 从第一天起「装-启-截图-日志」就是可自动重复的动作。
3. 用 `node` 跑一次 `packages/shared` 的 TOTP 测试，导出 20 组对拍向量（半天，消除最大的「码扫不出来」风险）。
4. 把 `agenda.ts` 的 4 个函数与全部文案抽成仓库内的对照表（建议 `docs/copy.md` + 一个生成 `strings.xml` 的脚本，**不要用 Excel**：Agent 要能直接读、直接生成，人只负责审字）。
5. 定下 §12 的 7 个决策，然后按 P0 → P1 开工。
