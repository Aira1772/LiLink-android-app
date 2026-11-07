# 提交记录说明

本仓按「阶段 + 目的」提交，一次提交是一个可独立验证的状态。下面按时间倒序，每条说明**为什么做**、
**改了什么**、**怎么验证**。

约定：

- 格式 `type(scope): subject`，type 取 `feat/fix/chore/docs/test`，scope 用阶段号（`p0`/`p1`）或模块名。
- 每条提交都应能通过 `tools/agent/build.ps1 -Quiet`；涉及界面的还要附上真机 `probe` 结论。
- 作者身份目前是占位值 `LiLink Dev <dev@lilink.local>`（未配置全局 git identity），
  需要改成真实身份时用 `git commit --amend --reset-author` 或 `git rebase --exec 'git commit --amend --reset-author --no-edit'`。

---

## `21b5ebc` feat(p4): finish the user center — identity badges and account deletion

**为什么**：对照 Web 的 `user-center.tsx`，App 的用户中心还差两件事：昵称旁的 `MemberIdentity` 徽章，
以及头像菜单里的「注销账号」。缺了它们，P4 的「用户中心」只是能看不能管。

**改了什么**

- `core/net/ApiClient.kt`：`delete(path, bodyJson)` 支持带体；401 处理加例外——`/me/account` 的 401
  是「密码不正确」的表单错误，`/auth/me` 在会话前缀之外，两者都不触发全局登出。
- `data/account/AccountRepository.kt`（新增）：`DELETE /me/account` + `isStillSignedIn()`（走 `GET /auth/me`：
  200 → 仍登录、401 → 已注销、其他/网络 → 不知道）；`CONFIRMATION = "注销账号"`。
- `feature/center/CenterViewModel.kt`：`DeleteAccountState` 把「密码 ≥ 8 位 + 确认文案完全一致 + 不在提交中 +
  非待确认态」收成一个 `canSubmit`；≥500 或网络异常 → `uncertain`，自动复核会话，禁止盲目重试。
- `feature/center/CenterScreen.kt`：副题「管理你的账号与权益。」、昵称旁 `IdentityBadge`（`VIP ✦` /
  `教育用户` / `非教育用户`）、危险色「注销账号」行与二次确认弹窗。
- 单测 `DeleteAccountStateTest`（3 例）。

**怎么验证**：`testDebugUnitTest` 54 例全绿，`assembleDebug` 13,706 KB 装机；真机打开弹窗，密码/确认
任一不满足时「确认注销账号」保持禁用（`tools/agent/out/p4-36-center-badges.png`、`p4-37-delete-dialog.png`）。
服务端契约用 curl 单独验证：错密码 → 401「密码不正确，账号未注销。」；确认文案不符 → 400；
成功 → `{"ok":true}`，随后 `/auth/me` 401。

**踩坑**：KDoc 里写 `/me/*` 会让 Kotlin 的块注释嵌套（`/*` 又开一层），编译器报「Unclosed comment」并
连带整文件失效——注释里别出现 `/*`。另外 adb 无法输入中文，注销的成功路径没能在 UI 上点通，
只验到弹窗与门控。

---

## `db6c90b` feat(p4): entitlements — coupons with TOTP code, referrals, VIP activation, education

**为什么**：P0–P3 把「注册 → 填资料 → 报名 → 看匹配」跑通了，但整个变现与增长层还是占位：
用户中心的 VIP 卡写死「未开通」，邀请/券两张卡没有点击，优惠券、VIP、学历三页根本不存在。
服务端这五个域的接口早已齐备（契约见主仓 `apps/api`），所以 P4 是纯客户端补齐；
唯一不能照搬网页的是支付——App 内不做内购，购买跳系统浏览器打开云猫小铺。

**改了什么**

- **优惠券**（`data/coupons`、`feature/coupons`、`core/coupon`、`core/qr`）：
  `GET /me/coupons/overview` 两段列表 + `GET /me/coupons/page`（keyset、20/页）加载更多；
  列表可见 2 s 后 `POST /me/coupons/read-state`（幂等，失败静默）。
  核销码弹层走 `GET :id/redeem-secret` 取 TOTP 密钥，本地按 RFC 6238 算 6 位码
  （60 s / SHA1 / ±1 窗口，`Base32` 严格解码，非法字符直接抛错而不是静默出错码）；
  二维码载荷 `${WebLinks.BASE}/r/${code}#t=${token}`，用 ZXing 离线渲染。
  `GET :id/status` 从 3 s 起指数退避（上限 20 s，连败 3 次显示「状态暂时无法更新」），
  拿到 REDEEMED / EXPIRED / VOID 即切终态；同组券（`redemptionGroupId`）被核销时重载两个分页。
- **邀请**（`data/referral`、`feature/referrals`）：邀请码与教育认证名额来自 `GET /me/referral`；
  六个渠道复用共享包的 `CHANNEL_META` 文案，复制成功才 `POST /referral/events` 记 `SHARE`，
  微信类渠道在复制后拉起 `weixin://`；扫码渠道直接弹二维码。
- **VIP**（`data/vip`、`feature/vip`）：`GET /me/vip` 只读渲染状态/有效期/权益；
  激活码在客户端先按服务端同一规则归一（去空白与连字符、大写、必须 24 位）再提交，
  四种 `activationOutcome` 各配一套结果文案（`ALREADY_REDEEMED` 是 HTTP 200，不是错误）。
  「购买激活码」用 `openExternal` 打开 `https://catfk.com/item/ry2djy`，App 内不出现支付。
- **学历**（`data/education`、`feature/education`）：邀请码 + 学校选择、教育邮箱验证码两条路径；
  `request-code` 后 30 s 冷却，`sentTo` 与当前输入不一致时禁止提交验证码；
  服务端有两条英文 400（`No valid verification code was found.` 等）在客户端映射成中文。
  学校选择器从注册页抽成 `ui/components/SchoolPickerDialog.kt` 共用（并补 `containerColor`，
  否则 AlertDialog 继承 primary 色调出粉底）。
- **用户中心**（`feature/center`）：新增 `CenterViewModel` 并发拉 VIP 状态、教育状态与券数
  （失败保留旧值，降级为「状态待刷新」）；VIP 卡、教育卡、邀请/券入口全部可点，
  昵称兜底与权益文案对齐网页。
- **图标**：新增 `tools/agent/make-icons.ps1`，从网站 `icon-512.png` 派生 5 档 `mipmap-*`、
  圆形裁剪与 adaptive 前景（先扫非奶油像素量字形 bbox，再按对角线取景，避免四周留白不均）。
- **构建**：`settings.gradle.kts` 在两个仓库块最前面加腾讯镜像——本机直连 maven central /
  dl.google.com 时 TLS 握手失败，而 Gradle 遇传输错误直接中止、不会回退到下一个仓库。
- **单测** 39 → 51：`CouponTotpTest`（RFC 6238 向量 + 边界秒 + base32 容错）、`CouponFormatTest`、
  `VipFormatTest`（归一化与四种结果文案）、`ReferralChannelsTest`。

**怎么验证**

- `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug` → 51 例全绿，APK 13.57 MB。
- Xperia 10 IV（API 34）+ 本地 Postgres 16 / NestJS（`adb reverse tcp:4000`）真机跑通：
  券列表分段与「查看核销码」弹层，屏幕上的 `ABC234-250775` 与 Python 独立实现同窗口一致；
  `update "Coupon" set status='REDEEMED'` 后约 30 s 弹层自动切「优惠券已核销。」并移入历史；
  邀请页 6 渠道弹层与扫码二维码；激活码 →「VIP 开通成功 / 有效期至 2026/12/07 北京时间」；
  未认证账号用「邀请码 + 选择学校」完成认证；应用信息里显示鸽子图标。

**踩坑**

- PowerShell 里 `[byte] -shl 16` 会按 byte 截断，算出来的 TOTP 是错的——宁可先用 Python 对
  RFC 6238 向量自检，再回头怀疑设备；另外 RFC 向量用 period=30，优惠券是 60，别混用。
- `CouponCard` 一度只接了 `onShowCode` 参数却没挂 `clickable`，点卡片毫无反应：
  所有「看起来能点」的行为都要在真机点一遍，不能只看有没有传 lambda。
- `api.decode` 返回的 `error.message` 是 `String?`，构造 UI 错误态时要显式兜底。

---

## `4bec9e1` fix(p3): make the phone-sized layout and the 401-to-home handoff hold up

**为什么**：P2/P3 只在 Xperia 10 IV（411dp 宽、Android 14）上验过。换成手边最老的设备
Alps `AI_player`（Android 7.1.2 / API 25、480×1120 @240dpi，即 **320dp 宽**）后，三个问题立刻显形，
其中一个与屏幕无关、所有机型都会中招。

**改了什么**

- `feature/home/HomeViewModel.kt`：外壳在登录前就构造了这个 ViewModel，它唯一的一次 `refresh()`
  没有 cookie、拿到 401 并落成「空错误帧」；`started` 又把「只加载一次」锁死，于是刚登录成功的用户
  看到的是「当前暂无开放的匹配」，必须杀进程重开才有数据。现在收集 `session.user`，从 null 变为
  非空时重置 `started` 并重新拉取。**这是 P1 遗留的真 bug，不是小屏特有。**
- `feature/profile/ProfileScreen.kt`：`LazyColumn` 加 `keyboardPadding()`（`ui/components/ImeInsets.kt`
  已存在的 pre-R 方案）。Android 7–10 弹键盘时窗口高度不变，列表没有理由滚动，昵称/介绍框会整块
  被键盘盖住，用户看不见自己在打什么。
- `feature/profile/ProfileScreen.kt`：出生日期三个选择器去掉 ` 年/ 月/ 日` 后缀——上方 label 已经写了。
  320dp 下「1994 年」正好超过一格宽度，折成两行，把下面所有字段顶歪。
- `feature/profile/ProfileWidgets.kt`：`PickerField` 的值改为单行 + 省略号，任何窄屏都不会再把一个
  字段撑成两行。
- `feature/match/MatchWidgets.kt`：举报弹窗的补充说明支持键盘 Done 键直接提交。浮动 Dialog 在
  API 25 上不会为 IME 收缩（`setSoftInputMode(ADJUST_RESIZE)` 无效，系统只做平移），提交按钮会被
  键盘压住。

**怎么验证**：`tools/agent/build.ps1 -Quiet` 通过，`:app:testDebugUnitTest` 34 例仍全绿。真机
（`0123456789ABCDEF`，本地 API + `adb reverse tcp:4000`）：

- `pm clear` 后重新登录 → 首页立即显示「你好，AsterX」+ 结果横幅 + 本周报名卡（修复前是「你好，同学 /
  报名未开放」，要重启才有数据）；
- 资料页昵称/介绍框聚焦后列表自动上滚，输入内容全程可见；
- 出生日期一格显示 `1994 / 3 / 12`，三格等高对齐；
- 举报弹窗里输入补充说明后按键盘 ✓ → `Report(reason=骚扰, details="hello there", status=OPEN)`
  落库、页面转受限卡（验证后已删 Report/Block/快照复原夹具）；
- 复制联系方式 → 到资料页粘贴，昵称得到 `wx_test2`，确认 `LocalClipboardManager` 在 API 25 正常。
## `74de67c` feat(p3): render the reveal, the history and the report flow

**为什么**：P1 的「我的匹配」只是占位——`HomeDtos` 里 `latestMatch` 只有 `id/score/introducedAt`，
没有 `participants`，所以那一页只能写「这封信会在 P3 阶段打开」；历史也只有「已匹配 / 未匹配」两个字。
P3 要把服务端已经算好的东西原样呈现：对方是谁、四个事实、唯一公开的联系方式、这一轮是否受限、
过往每一轮的结果，以及举报。

**改了什么**

- `data/home/HomeDtos.kt`：补齐 `participants`（含 `contact`）、`reportStatus`、`lastRevealedRound`、
  `result` / `visibility` / `limitedReason`、`latestMatchLimitedReason`。
  顺带修了一个真 bug：`questionnaireSubmittedAt` 其实在 `dashboard` 里，不在响应顶层——P1 读错了位置，
  于是所有已提交问卷的用户都被当成「还没填资料」，首页一直显示「去完成匹配资料」、报名按钮永远不出现。
- `data/home/HomeSnapshot.kt`：快照仍然**不落**对方联系方式（见文件头注释），只多存 `lastRound` 与
  历史结果字段；对方资料放在内存模型 `MatchDetail` / `MatchParticipant` 里，冷启动靠一次刷新补。
- `data/home/HomeRepository.kt`：`refreshHome()` 返回 `HomePayload`（快照 + 当前来信 + 每轮来信的映射）；
  `joinCycle` / `leaveCycle` 复用同一条路径；新增 `reportMatch()`——举报成功后必须立刻重拉，因为服务端
  会把这一轮改成 `LIMITED`。
- `feature/home/HomeViewModel.kt`：新增 `match` / `matchVisibility` / `matchLimitedReason` / `lastRound` /
  `historyMatches` / `reporting` / `reportError`，以及 `submitReport()`。两个 tab 共用这一个状态。
- `feature/match/MatchFormat.kt`：结果与说明文案、举报状态、意向副标题、`希望认识 X、Y` 的映射，
  文案逐条对齐 Web 的 `MatchHistoryList` / `limitedHistoryExplanation`。
- `feature/match/MatchWidgets.kt`：信件卡（姓名 + VIP/学历徽章 + 介绍 + 四项事实 + 匹配度 +
  联系方式一键复制）、受限卡、欢迎卡、待加载卡、可展开的历史行、举报弹窗（五种原因 + 补充说明）。
- `feature/match/MatchScreen.kt`：本周参与条（已参与 / 未参与 / 已截止 / 未开放，可改意向）、
  上一轮三种分支、历史区。进度条与按钮文案都跟随 `ParticipationStrip`。
- `feature/home/HomeScreen.kt`：把「结果已公布」拆成独立横幅。原先它抢了本周卡的位置，
  一个「上轮收到信、本周还要不要报名」的用户看到的只有「查看匹配结果」和一个 4 天后的倒计时，
  标题却是「结果公布时间已到」。

**怎么验证**：`:app:testDebugUnitTest` 34 例全绿（新增 `MatchFormatTest` 7 例）。真机
（Xperia 10 IV / HQ625X4B01，本地 API + `adb reverse tcp:4000`）用 SQL 造了一轮 OPEN（桂花轮）
和一轮 REVEALED（梧桐轮，含 `Match` / `MatchParticipant` / `introducedAt`）。走完：
点「确认参与本轮」选「都可以」→ `CycleParticipation` 落 `OPTED_IN/BOTH`、卡片转「本轮已参与」并出现
「调整意向」；改成「约会」→ `intent=DATE`；信件显示对方姓名、学校、匹配度 87%、微信号，点复制后
系统剪贴板收到 `wx_test2`；展开历史行显示对方资料与联系方式；举报「骚扰」→ `Report` 落库、
`UserCycleDashboardSnapshot` 转 `LIMITED/REPORTED`、来信变「上一轮匹配已受限」、历史行标「展示受限」。
首页同时显示「结果已公布（受限）」横幅与「你已报名本轮匹配 · 距公布 04 天 07 时」。
## `38f837c` feat(p2): build the profile editor on the account endpoints

**为什么**：P1 的资料页是只读排版——六个字段全写「待完善」、末尾一句「资料编辑与问卷将在 P2 阶段开放」。
而报名的前置条件就是这个资料：没有它，首页的「报名」永远停在「先完善资料」。P2 要把这一页接到
`/me/page-bootstrap/profile`、`/me/questionnaire`、`/me/contact-preferences` 上，做到「资料可改可提交」。

**改了什么**

- `data/profile/ProfileDtos.kt`：资料页三个接口的 DTO。
- `data/profile/HardMatchForm.kt`：`packages/shared/src/hard-match-form.ts` + `hard-match.ts` 的 Kotlin 移植。
  表单值一律字符串（服务端自己转数字），`validationMessage()` 与 Web 同序同文案；`fromAnswers` 读已提交答案，
  `fromJson` 读草稿，`toJson` 生成 `PUT` 的 `hardMatchForm`。
- `data/profile/ProfileRepository.kt`：`load()` / `saveQuestionnaire()` / 联系方式读写。
- `feature/profile/ProfileViewModel.kt`：三个 tab 的状态机。改一个字就 `editSequence++` 并起 800ms 防抖，
  到点 `PUT /me/questionnaire`；`flush()` 供 `ON_STOP` 用；失败 2s 后最多再试 2 次；400 里的
  `Questionnaire version is outdated` 自动重拉。联系方式 500ms 防抖，409 先 `GET` 拿新 revision 再重放一次。
- `feature/profile/ProfileScreen.kt` + `ProfileWidgets.kt` + `ContactEditor.kt`：关于你 / 希望遇见谁 / 价值观
  三页；通用控件是 `ProfileCard`、`ChoiceChips`、`PickerField`/`PickerDialog`、`ProfileTextArea`。
  高级筛选在非 VIP 时可看不可改，点任意控件弹升级提示。
- `AppContainer.kt` / `LiLinkApp.kt`：挂上 `profileRepository`，资料 tab 换成新的 `ProfileViewModel`；
  提交成功后回调 `dashboardViewModel.refresh()`，让首页的报名门槛立刻更新。

**怎么验证**：`tools/agent/build.ps1` → `BUILD OK`；`:app:testDebugUnitTest` 27 例全绿（新增
`HardMatchFormTest` 7 例：生日补零、生日当天才长一岁、校验文案顺序、草稿里的 `null` 不进表单、
答案回填、草稿往返）。真机（Xperia 10 IV / HQ625X4B01，本地 API + `adb reverse tcp:4000`）走完：
改昵称与介绍 → `draftAnswers` 落库；填完 27 题软题 + 硬性条件 → `submittedAt` 写入、`answers` 51 键、
草稿清空，页面转绿卡「问卷已提交」；手机号 `+8613800138000` → `preferredContactChannel=PHONE`、
`revision=1`；手动 `revision+1` 后再改 → 自动重放成功、`revision` 递增到 4；输入后立刻按 Home，
`ON_STOP` 的 `flush()` 把昵称 `AsterX` 保住了。VIP 未开通时点高级筛选弹「VIP 高级筛选」，
SQL 插一条 `VipActivation` 后同一位置变成「已开通 VIP，以下条件会参与硬性匹配」。

**取舍**

- 不做提交按钮：接口没有「提交」语义，`PUT /me/questionnaire` 在校验全通过时本身就落成提交
  （`saveState: "SUBMITTED"`）。Web 的「完成问卷」也只是跳到未完成项或显示一句成功文案。为对齐，
  页尾加一张完成卡：缺项时「还有 N 项必填待完善 / 去补全 →」，齐全时「资料已提交 / 完成问卷」。
- 区间一律在客户端夹紧：下限大于上限在服务端是 `BadRequestException`（不会退化成草稿），
  所以 `setPartnerAgeMin` 这类 setter 顺手抬上限，避免用户被一个 400 打断。
- 锁定的 `PickerField` 仍然 `clickable`：`enabled = false` 会把点击一起吃掉，VIP 弹窗就永远打不开；
  现在只用底色区分锁定态。

---


**为什么**：AI_player（Android 7.1.2 / 三键导航）上登录后逐页看，四页的结尾都压在导航栏里：
首页页脚「上次同步 / 刷新」在 y 1024-1048、用户中心「退出登录」在 1040-1048，而导航栏顶边是 1035，
所以最后一行只露半截、也点不到；匹配页与资料页同样。auth 页当初补了 inset，登录后的页面漏了。

**改了什么**

- `ui/components/DashboardScaffold.kt`：`Scaffold` 的 `content` 从直接透传改成包一层
  `Box(Modifier.fillMaxSize().navigationBarsPadding())`，四页共用，不用逐页改。

**怎么验证**：`tools/agent/build.ps1` 对应构建 → `BUILD OK`；`:app:testDebugUnitTest` 20 例全绿。
对着本地 API（`adb reverse tcp:4000`，`-Plilink.apiBaseUrl=http://127.0.0.1:4000/v1`）登录
`android.test1@nefu.edu.cn` 后复测四页，页脚 bounds 分别落到 936-1008（首页）、862-901（中心）、
946-985（匹配）、918-976（资料），全在 1035 之上，滚动到底不再有半行内容被栏遮住。

**取舍**：inset 加在内容视口而不是每页的 `LazyColumn` contentPadding——四页都是 `LazyColumn`，
缩短视口就能让最后一项滚到栏上，且一处改动覆盖全部；如果加在 contentPadding 里，还需要每页各自维护，
将来新增标签页又会漏。

---
## `edc9782` fix(auth): lift the form above the keyboard on Android 7

**为什么**：在 AI_player（Android 7.1.2 / API 25）上点注册页最下面的「确认密码」，键盘直接盖住这个字段
（字段 bounds `[30,837][450,921]`，键盘顶边约 707），页面也不会自己滚——输入时看不见自己输的字。
`imePadding()` 在 API 30 以下一直报 0：窗口不再为键盘让位（edge-to-edge），Compose 拿不到 inset。

**改了什么**

- 新增 `ui/components/ImeInsets.kt` 的 `Modifier.keyboardPadding()`：30+ 直接委托 `imePadding()`；
  7.x 用 `View.getWindowVisibleDisplayFrame` 量出被遮住的高度（键盘收起时这段正好是导航栏高度，
  用「超过窗口高度 1/5」的门槛过滤掉），以 `padding(bottom = …)` 的形式交给布局。
- `LoginScreen` / `RegisterScreen` / `ResetPasswordScreen`：把 `keyboardPadding()` 从
  `verticalScroll()` 之后挪到之前——inset 加在滚动视口外，键盘弹出时视口才会变矮，聚焦的字段才可能被
  滚到键盘之上（加在内容里只会多出一段空白）。

**怎么验证**：`tools/agent/build.ps1` → `BUILD OK`；`:app:testDebugUnitTest` 20 例全绿。AI_player 上复测：
点「确认密码」后页面自动上滚，字段框底 668、键盘顶 675，光标与输入都在可见区；登录页同样能滚到
「登录」按钮。键盘收起、页面回到常规排版时与改动前一致（导航栏 inset 仍在滚动内容里，最后一行仍可
滚到栏上）。

**取舍**：没有为了键盘去关掉 edge-to-edge（那会连带改掉状态栏与标题区的既有排版），也没有升级
WindowInsets API；7.x 用最朴素的可见区域测量，30+ 一行不写。门槛用「窗口高度 1/5」而不是精确等于
导航栏高度，是为了容错不同 ROM 的导航栏与状态栏尺寸。

---
## `5558b6f` fix(auth): keep the auth pages clear of the navigation bar

**为什么**：在 AI_player（Android 7.1.2 / 480×1120 / 密度 240 / 三键导航）上复测登录栈的滑动过渡，顺手发现
一个与动效无关、但更严重的老缺陷：注册页滚到底后最后一行的「已有账号？返回登录」压在导航栏底下
（`uiautomator` bounds `[48,1070][246,1096]`，导航栏顶边 1035），点击被系统吃掉。原因是
`enableEdgeToEdge()` 让窗口延伸到导航栏之后，而三个 auth 页只消费了键盘 inset（`imePadding()`）。

**改了什么**

- `feature/auth/{Login,Register,ResetPassword}Screen`：滚动内容在 `imePadding()` 之后补 `navigationBarsPadding()`。
  三页结构一致，同一个模式加三处。

**怎么验证**：`tools/agent/build.ps1` → `BUILD OK`；`:app:testDebugUnitTest` 20 例全绿。
同机复测：同样滚到底，「已有账号？返回登录」bounds 变成 `[48,951][246,977]`，落在导航栏（1035）之上；
注册并登录按钮同步上移，「内容仍在栏下滚动、但最后一项一定能滚出来」的 edge-to-edge 观感保留。
另外复测了过渡本身：登录 → 注册 / 忘记密码的推入与返回在 API 25 上都正常，10 倍慢放抽帧
（`a7p-2.png` / `a7b-2.png`）无黑闪、无错位；`logcat` 只有系统 `BoostFramework` 的 NPE。

**取舍**：inset 加在滚动内容内侧而非根布局——加在根布局会把导航栏高度的空白固定留在页面底部，
滚动到底时内容提前停住；放在内容里则只影响“能不能滚出来”。也没改用 `WindowInsets.safeDrawing`：
顶部状态栏目前由 48dp 标题间距和 `LiLinkTopBar` 自行处理，换成 safeDrawing 会把整页再往下推一截，
变成与既有排版打架的新问题。

---
## `c688092` fix(auth): slow the push down and speed the pop up

**为什么**：进下一级页面偏赶、返回却要等，两个方向的手感不对称。之前进和出共用 `IncomingMillis` /
`OutgoingMillis` 两个常量，只动一个方向必然连带改另一个——所以先把常量拆开，再分别调。

**改了什么**

- `ui/navigation/AuthTransitions`：四个时长各自独立——
  `PushEnterMillis = 340`（新页，整屏，`LinearOutSlowInEasing`）、`PushExitMillis = 360`（被盖页，1/4 屏宽）、
  `PopOutMillis = 220`（返回时上页右滑退出，`FastOutLinearInEasing`）、`PopEnterMillis = 240`（下页从 1/4 偏移处回位）。
  缓动本身没换，`UnderlyingShift = 0.24f` 不变。

**怎么验证**：`tools/agent/build.ps1` → `BUILD OK`；`:app:testDebugUnitTest` 20 例全绿。
`animator_duration_scale=50`（340 ms → 17 s、220 ms → 11 s）下每 ~0.5 s 截一帧、量注册页按钮左缘：
进：981 → 897 → 820 → 754 → 691 → 638 → 584 → 536 … → 58 px，16.4 s 到位（≈330 ms），逐段位移 84 / 77 / 66 / 63 / 57 / 53 / 52 / 48 px 仍单调递减；
回：58 → 64 → 76 → 93 → 114 → 142 → 171 → 205 → … → 1000 px 用 10.1 s（≈200 ms）、10.65 s 完全消失，
即返回比进入快三分之一以上。抽帧后已复原 `animator_duration_scale=1`。

**取舍**：返回用 `FastOutLinearInEasing`（越走越快）而不是减速曲线——退场是「撤走」，加速离开更符合
「快点让开」的意图；下页回位仍用减速曲线，因为它承载内容、需要落稳。两个方向的时长不再互锁，后续单点微调只改一个常量。

---
## `098dc63` fix(auth): let the incoming page start fast and settle

**为什么**：匀速在整屏宽的推进里显得机械——开头没有加速、落位没有收势，像把一页「平移」到位置上。
抽屉那条 `CubicBezierEasing(0.05, 0.7, 0.1, 1)` 又太陡（首帧就走掉大半），看着像闪一下。
要的是介于两者之间：起步快、收尾慢。

**改了什么**

- `ui/navigation/AuthTransitions`：新页面缓动 `LinearEasing` → `LinearOutSlowInEasing`（`cubic-bezier(0, 0, 0.2, 1)`，
  Material 的减速曲线），时长仍是 300 ms；被盖页的 320 ms 慢移与 1/4 屏宽偏移都没动。

**怎么验证**：`tools/agent/build.ps1` → `BUILD OK`；`:app:testDebugUnitTest` 20 例全绿。
`animator_duration_scale=50`（0.3 s → 15 s）下每约 1.4 s 截一帧、量注册页左缘：
825 → 611 → 452 → 323 → 224 → 149 → 92 → 49 px，逐段位移 214 / 159 / 129 / 99 / 75 / 57 / 43 px，
单调递减即「先快后慢」；前 1/6 的时间走掉约 43% 行程（214 px / 1080 px），收尾 4.7 s 只走 49 px。
抽帧后已复原 `animator_duration_scale=1`。

**取舍**：没有回到最初那条 0.05/0.7 的贝塞尔——它和匀速是两个极端，问题（首帧过快）会原样复活；
`LinearOutSlowInEasing` 起点速度约为匀速的 2.2 倍、末段接近 0，既保留「推上来」的力度，又不会一晃而过。
`IncomingEasing` 与 `OutgoingEasing` 现在是同一个曲线，但一个是 300 ms 走整屏、一个是 320 ms 走 1/4 屏，
语义不同，仍分开命名。

---
## `13bbd35` fix(auth): keep the incoming page at a constant speed

**为什么**：上一版新页面用 `CubicBezierEasing(0.05, 0.7, 0.1, 1)`，起步就把大部分位移走完——
实测点「注册」后第一帧新页已经压过来一半，看着像「闪一下就到」，不像被推上来。要求是慢一点、且匀速。

**改了什么**

- `ui/navigation/AuthTransitions`：`IncomingMillis` 240 → 300，缓动换成 `LinearEasing`（全程 3.6 px/ms）；
  被盖页仍是 320 ms `LinearOutSlowInEasing` 慢速左移 1/4 屏宽，两段速度差保留，层级感不变。

**怎么验证**：`tools/agent/build.ps1` → `BUILD OK`；`:app:testDebugUnitTest` 20 例全绿。
`animator_duration_scale=50`（0.3 s → 15 s）下每约 1.4 s 截一帧、量注册页左缘 x（扫描登录按钮的深红胶囊被切处）：
807 → 707 → 605 → 506 → 406 → 299 px，五个区间位移 100 / 102 / 99 / 100 / 107 px，
等时等距即匀速（理论值 1080 px ÷ 15 s × 1.4 s ≈ 101 px）。抽帧后已复原 `animator_duration_scale=1`。

**取舍**：没有改成更慢的 400 ms——`UnderlyingShift` 那 1/4 屏宽的老页位移在 320 ms 内完成，
新页再拖长会让「被盖住的老页早就停了、新页还在走」，速度差变成拖沓；300 ms 与 320 ms 基本同步收尾。
匀速也不加缓入缓出：需求明确要匀速，且匀速在长距离（整屏宽）滑动里反而更稳。

---
## `2998e19` feat(auth): slide the login stack instead of fading

**为什么**：登录 → 注册 / 忘记密码走的是 Navigation 默认的淡入淡出，点「注册」时上一页像被擦掉，
看不出「新的一页压上来了」。按需求改成左右滑动、且有速度差：旧页慢速左移一小段，新页快速从右侧
盖上。两段速度差本身就在提示层级——旧页退到后面，新页在最上层，不需要额外加阴影或缩放。

**改了什么**

- `ui/navigation/AuthTransitions`（新）：一对速度不同的滑动——被盖住的页面 320 ms 只向左挪 1/4 屏宽
  （`UnderlyingShift = 0.24f`），新页面 240 ms 从右侧扫入整屏；进入用 `CubicBezierEasing(0.05, 0.7, 0.1, 1)`
  （起步快、收尾长，和抽屉同一条曲线），被盖页用 `LinearOutSlowInEasing`，返回时反向。
- `ui/LiLinkApp`：只给登录栈声明过渡——登录页 `exitTransition` + `popEnterTransition`，
  注册 / 重置密码页 `enterTransition` + `popExitTransition`；底部三个 tab 不声明，仍走默认过渡。
- `feature/auth/{Login,Register,ResetPassword}Screen`：三个根 `Column` 自己铺 `LiLinkColors.Canvas`。
  10 倍慢放抽帧才发现的问题——根布局透明时，新页面滑到一半会透出下面登录页的字。

**怎么验证**：`tools/agent/build.ps1` → `BUILD OK`；`:app:testDebugUnitTest` 全绿（20 例，本次未新增）。
真机（Xperia 10 IV，`settings put global animator_duration_scale 10` 慢放抽帧）：
`tools/agent/out/reg2-1.png` 登录页左移、注册页占右侧约 62%，登录按钮的胶囊被注册页左缘切齐，无透字；
`reg2-3.png` 落定后注册页完整；`back-1.png` 返回帧注册页右滑退出、登录页从左侧偏移处回来，
`back-3.png` 回到完整登录页。抽帧后已 `settings put global animator_duration_scale 1` 复原。

**取舍**：没做「整页 3D 视差 / 缩放」这类花哨过渡——本期只要一个方向明确、成本低的层级提示；
`UnderlyingShift` 取 1/4 而不是 1/3，是为了让旧页在 320 ms 里始终只挪一小段，视觉上「慢」得住，
新页才能显「快」。过渡只在登录栈声明，是为了不影响已验收的首页 / 抽屉动效。

---

## `4fc36dc` feat(p1): cover the release window, login throttle, skeleton and snackbar

**为什么**：P1 方案里还有三处异常态没落地——503 发布窗口、登录 429、首绘占位。前两个是「服务端已经在
拒绝，界面却要么只弹一行红字、要么什么都没有」；第三个是首装没有快照时只能看转圈。真机取证还暴露出一个
隐性缺陷：503 会被写进表单错误，服务恢复后红字仍挂在登录页上。

**改了什么**

- `core/net/MaintenanceSignals`（新）：把 503 + `Retry-After` 折算成一个带截止时间的窗口（默认 60 s，
  上限 3600 s，重复 503 只延长不缩短）；`probe()` 走一条独立的裸 OkHttp（不带 cookie jar），
  只 `GET {base}/health`、只认 2xx/3xx。
- `ui/MaintenanceScreen`（新）：全屏盖住（含启动态，`MainActivity` 里与 `LiLinkApp` 同级），
  倒计时到点自动探活，成功即撤下、失败续期；「立即重试」手动探活；返回键被吞掉。
- `core/net/ApiClient`：新增 `onMaintenance` 回调，503 时带上 `Retry-After` 通知上层。
- `core/net/ErrorMessages`：`ApiException.inlineMessage()` 对 503 返回 null——维护页已经承载这条信息，
  表单再写一遍就是重复且过期。
- `feature/auth/LoginViewModel`：`retryInSeconds` 从 `Retry-After` 起算（缺省 60 s），倒计时期间按钮
  禁用并显示「N 秒后可重试」，提示条逐秒递减；其余接口只换成 `inlineMessage()`。
- `ui/components/{States,Skeletons}`：`LiLinkSnackbar(hostState)` 与 `LiLinkSkeletonBlock`；
  `HomeScreen` 首绘无快照时用骨架屏，`HomeViewModel` 报名/撤回成功后发一条一次性 message，
  `DashboardScaffold` 用 `snackbarHost` 接着。
- `tools/agent/mock-maintenance.ps1`（新）：本机 TcpListener 假 API，只回 503 / 429 / 401。

**怎么验证**：`tools/agent/build.ps1` → `BUILD OK 1s`；`:app:testDebugUnitTest` 全绿（新增
`MaintenanceSignalsTest` 9 例：默认窗口、`Retry-After` 生效、上限钳制、重复通知不缩短、`extend`、
`clear`、死服务探活失败）。真机（Xperia 10 IV，`adb reverse` + `-Plilink.apiBaseUrl=http://127.0.0.1:8099/v1`）：
冷启动首页 503 → 维护页出现 → 探活 503/503 → 200 后自行撤下回登录；登录提交 503 + `Retry-After: 4`
→ 维护页，恢复后表单只剩用户填的邮箱密码、没有红字；再提交 429 + `Retry-After: 6` → 「请在 4 秒后重试」
+ 灰按钮「4 秒后可重试」，窗口结束复原。收尾改回默认域名重装，`BuildConfig.API_BASE_URL` 为
`https://api.lilink.top/v1`，冷启动正常落到登录页。

**取舍**：验证码/密码自动填充**没做**——Compose 1.7.5 的 `ContentType` 是 `internal`，要 Compose 1.8
且 compileSdk 35，当前工具链只有 android-34，为一行语义升级整条工具链不划算，记在 `docs/overview.md`
的已知缺口里。维护页没能做成路由而是一个盖层：503 可能来自任何页面（含启动恢复），做成路由会丢掉用户
原来所在的页面。

---

## `032c4d5` feat(p1): close the drawer at a constant fast speed

**为什么**：`fc8c413` 给关闭配的是加速曲线 `CubicBezierEasing(0.3, 0, 0.8, 0.15)` + 220ms，
起步一段几乎没有位移，手感上像抽屉「犹豫了一下」才走；用户要求关闭改成匀速、更快。

**改了什么**

- `ui/components/DashboardScaffold`：`DrawerCloseMillis` 220 → **180**，`DrawerCloseEasing` 换成
  `LinearEasing`（`CubicBezierEasing` 仍被打开曲线使用，import 保留）；`ScrimFadeOutMillis` 200 → **180**，
  让遮罩与面板同时离场。打开侧不动（300ms 减速曲线）。

**怎么验证**：`settings put global animator_duration_scale 10`（关闭被拉成 1800ms）后点击遮罩连拍三帧，
面板右缘 761 → 521 → 260 px，间隔约 500ms 时位移各 ≈240 px —— 等间隔等位移，即匀速；
`animator_duration_scale` 复位 1 后正常速度开关一次，抽屉关闭、页面停在首页，`logcat -b crash` 无 FATAL。

**取舍**：匀速没有减速曲线的「收尾」质感，但关闭是一次性动作、不需要留减速段；180ms 比 Material 常用的
200–250ms 再快一档，快而不突兀。

---

## `d34f5d1` feat(p1): three tighter drawer rows, user center behind the avatar

**为什么**：抽屉原本四行 64dp，把「设置向」的用户中心也塞进匹配主环的标签里，视觉上像一张万能菜单；
用户要求窄栏只放主环三项，账户入口挪回右上角头像。

**改了什么**

- `ui/navigation/Destinations`：`TabDestination` 增加 `inDrawer`（默认 `true`），`CENTER` 置 `false`；
  文案「我的匹配 / 我的资料」缩为「匹配 / 资料」。
- `ui/components/DashboardScaffold`：抽屉只渲染 `inDrawer` 的行；行高 64 → **52dp**（行上下内边距 4 → 2dp，
  圆角 14 → 12dp，图标 24 → 22dp）；头像下拉菜单（修改密码 / 退出登录）删除，头像本身改为进入用户中心，
  在该页时加 2dp `Brand` 描边（此时抽屉里没有任何一行是选中态，靠这圈描边指示位置）。
- `ui/LiLinkApp`：`DashboardScaffold` 改传 `onOpenUserCenter`；修改密码与退出登录仍由用户中心页提供
  （`center-reset-password` / `center-logout`），能力没有丢，只是入口下移了一层。

**怎么验证**：本地栈（`adb reverse tcp:4000` + `-Plilink.apiBaseUrl=http://127.0.0.1:4000/v1`）出包装 Xperia 10 IV。
`uiautomator` 读三行文字 bounds：y 依次 385 / 532 / 679，间距 147 px ≈ 56 dp（52 + 2×2），点名「首页 / 匹配 / 资料」
且没有「用户中心」；点「匹配」行 → 抽屉关闭并落到「我的匹配」；点右上角头像 → 用户中心且头像描边出现，
再点一次仍停在原页（`launchSingleTop`）；页内「修改密码」→ 重置密码，`BACK` 回到用户中心。`assembleDebug` 通过。

**取舍**：头像不再有快捷菜单，退出登录要多走一步（头像 → 退出登录）；换来抽屉只表达「匹配主环」。

---

## `fc8c413` feat(p1): slide the drawer its full width and fade the scrim

**为什么**：抽屉只位移面板宽度的 1/4（`slideInHorizontally { -it / 4 }`），起点就已经在屏内，
动起来像「弹出」而不是「滑出」；遮罩用 `if (drawerOpen)` 瞬时出现/消失，和面板节拍完全脱节。

**改了什么**（`ui/components/DashboardScaffold`）

- 进入/退出改成整宽位移（`{ -it }`），并显式给 `animationSpec`：打开 300ms + `CubicBezierEasing(0.05, 0.7, 0.1, 1)`
  （强减速，快起步、长收尾），关闭 220ms + `CubicBezierEasing(0.3, 0, 0.8, 0.15)`（加速离场）。
- 遮罩从 `if (drawerOpen)` 换成 `AnimatedVisibility` + `fadeIn(260ms)` / `fadeOut(200ms)`（`LinearEasing`），
  退出时保持组合直到面板离场，内容不会先变亮。

**怎么验证**：`settings put global animator_duration_scale 5`（Compose 跟随系统动画缩放）后连拍 `screencap`：
面板右缘依次 ≈418 px / ≈758 px / 810 px（1080 宽屏、栏宽 810）。旧实现最快只能到 1080 − 202 = 608 px，
所以 418 px 这一帧本身就证明位移是整栏宽；同时遮罩在中间帧明显加深、离场末帧仍保持。`animator_duration_scale`
复位 1.0 后再走一遍开合，无残影、无闪烁。

---

## `0fae2d1` fix(p1): keep the dashboard view model alive across navigation

**为什么**：`HomeViewModel` 只在 `startRoute` 是 dashboard 路由时才创建。但 `startRoute` 是**一次性**的值——
冷启动落登录页后，`startRoute` 永远是 `LOGIN`；登录成功导航到 `HOME` 时，`HOME` 目的 lambda 里
`checkNotNull(dashboardViewModel)` 拿到 null，直接抛 `IllegalStateException: Required value was null.`
（am_crash 事件缓冲 `LiLinkApp.kt:169`）。也就是**每次从登录进首页都会崩**，真机日志里表现为
「登录成功后应用退出、桌面出现」。

**改了什么**

- `ui/LiLinkApp`：`dashboardViewModel` 改为 shell 生命周期内无条件创建（`viewModel { ... }` 不再依赖 `route`）；
  四处 `checkNotNull` 去掉。未登录的 shell 最多多发一次 `/me` 401 探测，由全局会话处理吸收。

**怎么验证**：本地栈（`adb reverse` + `-Plilink.apiBaseUrl`）清数据后登录 test1，首页正常渲染不再崩；
logcat events 缓冲 `am_crash` 计 0；随后完成抽屉全流程（见下条提交）。

---

## `bddfd45` feat(p1): replace the bottom tab bar with a slide-in drawer

**为什么**：把底部四格标签栏换成点左上角「LiLink」从左侧滑出的折叠栏——用户要求的版式，
四个标签（首页 / 我的匹配 / 我的资料 / 用户中心）在栏里上下排四行。

**改了什么**

- `ui/components/DashboardScaffold`：底栏（`AppTabBar`）删除；页头品牌块（鸽标 + LiLink 字）变可点
  （`header-brand`），点它开抽屉。抽屉宽为屏宽的 3/4（`screenWidth * 0.75`，`AnimatedVisibility` +
  `slideInHorizontally{ -it / 4 }`），全屏 40% 遮罩（`drawer-scrim`）可点关闭，`BackHandler` 让系统返回键
  先关抽屉而不是退出应用；栏内 4 个 `drawer-tab-*` 行（64dp、选中 `BrandTint`），点行关栏并导航。
- 栏内保留 LiLink 标题 + 副标「校园里的，认真相遇」+ 分隔线，页头头像菜单（修改密码 / 退出登录）不变。

**怎么验证**：本地栈（`adb reverse tcp:4000`，`-Plilink.apiBaseUrl=http://127.0.0.1:4000/v1` 出包）。
`flow.ps1` 从首页点 `header-brand`，断言四行 + 副标全在；逐个点 match / center / profile / home 行，
每步断言目标页标题；点遮罩、按返回键都能关栏；`uiautomator` 实测栏宽 809/1080 px（恰 75%），
4 个 tab 行各 56dp 高。`build.ps1 -Quiet` 通过，`assembleDebug` 4s 增量。

**取舍**：用户原话「4/3 屏宽」大于全屏、物理上放不下，按 3/4（75%）实现；未登录时 shell 多一次
`/me` 探测的开销（上一条提交引入）换取导航切换不重建、不重复拉取。

---

## `26fb505` feat(p1): lay the app out like the web mobile shell

**为什么**：P1 的首页只是一个卡片，而网站移动端早就有页头、四个标签和完整的首页信息顺序。
两个客户端读同一份服务端数据，排版却完全不同，用户从浏览器换到 App 会重新学习一遍；
先把版式对齐，之后 P2/P4 的功能才有地方生长。

**改了什么**

- `ui/components/DashboardScaffold`：60dp 页头（鸽标 + LiLink + 头像菜单）与 72dp 四格底栏，
  各自负责自己的状态栏/导航栏 inset；选中格用 `BrandTint` 胶囊底。
- `ui/navigation/Destinations`：`TabDestination`（首页 / 我的匹配 / 我的资料 / 用户中心）被底栏和 NavHost 共用；
  `Routes` 增加三个路由，`LiLinkApp` 用 `popUpTo(HOME){saveState}` + `restoreState` 切换，保留各页滚动位置。
- `feature/home`：问候、活动轮播（3 张，5 秒自动翻页 + 指示点）、本周匹配卡（状态、代号、倒计时、意向、
  揭晓提醒行、主操作）、三步骤参与指引与说明弹层。
- `feature/home/JoinIntentSheet`：底部弹层选择 `FRIEND` / `DATE` / `BOTH`，与服务端 `WEEKLY_INTENTS` 一致。
- `feature/match`、`feature/profile`、`feature/center`：照网站的版式先出结构（参与条、来信空态、过往记录、
  资料分组、VIP 卡、我的权益），编辑与问卷仍标注为后续阶段。
- 资源：网站的活动图与来信插画复制进 `drawable-nodpi`；鸽标和标签图标改写为矢量，不引入位图。

**怎么验证**：`tools/agent/build.ps1 -Quiet` 通过；`assembleDebug` + `testDebugUnitTest` 通过。
真机（Xperia API 34、Alps API 25 480×1120）用 `flow.ps1` 依次点四个标签截图：四页都按网站结构呈现、
小屏无截断；头像菜单可开可关；首页指引弹层可开；意向弹层在 `uiautomator` 里可见可点。
造一条 `revealAt` 在 25 分钟后的 cycle 后，首页显示报名成功、倒计时按秒走、提醒时间已排。

**取舍**

- 「模仿布局，不模仿尺寸」：页边距、圆角、字号走本仓令牌（20dp / 16dp / 19–26sp），
  不照抄网站 px，免得 480×1120 的小屏被大字号挤爆。
- 未提交问卷时首页主按钮是「去完成匹配资料」而不是「修改匹配意向」：服务端本来就拒绝
  （`Submit a complete questionnaire before opting into matching.`），与其让用户点了才报错，不如直接指向缺的那一步。
- 弹层里的英文校验信息一律折叠成中文兜底文案，只放行含中文的服务端提示。

---


**为什么**：P1 收尾的三件事都是「离线/掉线/没人看着手机」时的体验缺口——冷启动必须先联网才显示内容，
离线时看起来像没登录；14 天 Cookie 中途失效只会顶一条错误横幅，用户不知道要重新登录；
而揭晓（周二 21:00）是整个产品最重要的一次「到点」，没有推送通道，本地闹钟是唯一触达手段。

**改了什么**

- `data/home/`：`HomeDtos`（**故意不给 `participants` 建模**，对方的邮箱/联系方式在类型层面就进不了快照）、
  `HomeSnapshot`、`SnapshotStore`（复用 `SecureStore` 的 AES/GCM）、`HomeRepository`
  （`/me/page-bootstrap/home` 全量刷新 + `/me/dashboard` 轻量刷新）。
- `core/reminder/`：`RevealReminderScheduler`（有精确闹钟权限就 `setExactAndAllowWhileIdle`，
  否则 `setWindow(…, 15min)`；距揭晓不足 10 分钟时才打开 App，就把闹钟挂在揭晓时刻而不是过去的时间点）、
  `RevealNotifier`、`RevealAlarmReceiver`（一个 cycle 只提醒一次，过期 cycle 直接忽略）、
  `BootReceiver`（开机/覆盖安装后重挂）、`RevealSyncWorker` + 15 分钟周期兜底。
- `core/net/SessionSignals` + `ApiClient`：只有 `/me*` 的 401 触发全局登出信号；
  `/auth/login` 的 401（密码错）仍然只是表单错误。
- `ui/navigation/Routes` 带 `redirect` 参数，`LiLinkApp` 收到信号后回登录页，登录成功再跳回原页面。
- `HomeScreen` / `HomeViewModel` 替换掉占位屏：问候、本周匹配、倒计时、报名状态、提醒开关、离线横幅。
- `Inputs`：邮箱输入不再被输入法按句首大写（`KeyboardCapitalization.None` + 关自动纠错）。

**怎么验证**：`ReminderScheduleTest`（4 例）+ `HomeFormatTest`（7 例）先过；
真机上停掉本地 API 冷启动 → 缓存卡 + 「当前展示的是缓存内容」横幅；换掉服务端 `JWT_SECRET` 让 Cookie 失效 →
两台设备都回登录页且 `redirect=home`，重新登录后回首页；API 25 精确闹钟在揭晓前 10 分钟与揭晓时刻各验证一次，
API 34 默认 `window=+15m0s0ms`、`appops` 授予后 `window=0 exactAllowReason=permission` 并准点投递；
两台设备都观察到 WorkManager 周期任务真实执行。

**取舍**：快照只存「用户 + 本周周期 + 券数 + 是否有匹配」这几个字段，宁可首页信息少一点，
也不把对方任何资料落到磁盘；提醒只做本地通知，不做「揭晓页自动刷新」这类后台拉起。

---

## `97b78ad` feat(dev): run against a local API stack, not only production

**为什么**：对着线上接口调试有三处硬伤——不能造数据、改完库不能重置、注册验证码要真收邮件。
本机又没有 Docker 也没有管理员权限，所以要一条「用户态起 Postgres + Node」的路径。

**改了什么**

- `app/build.gradle.kts`：API 地址从硬编码改为编译期参数 `-Plilink.apiBaseUrl=...`，缺省仍是线上地址，
  所以**默认产物不受影响**。
- `app/src/main/res/xml/network_security_config.xml`（release，禁止明文）与
  `app/src/debug/res/xml/network_security_config.xml`（debug，允许明文 + 系统信任锚）——
  明文豁免只存在于 debug 变体，不会漏进正式包。
- `tools/agent/flow.ps1`：新增 `clear` 步（`pm clear`，解决登录态残留导致脚本点不到登录页），
  并同时导出 `-final.xml`（之前只有截图，拿不到屏幕文本就无法断言）。
- `docs/local-api.md`：本地栈的启停、初始化、测试账号、`adb reverse` 用法。

**怎么验证**：`adb reverse tcp:4000 tcp:4000` + `-Plilink.apiBaseUrl=http://127.0.0.1:4000/v1` 出包，
设备上完成一次真实注册（验证码从屏幕上的 `开发环境验证码：xxxxxx` 抓取），本地库 `"User"` 表出现
`ACTIVE` 记录。

---

## `626d198` feat(p1): design system, cookie session, and the three auth screens

**为什么**：P1 要交付「能登录、登录后停在一个真实页面」。这一步同时把后续所有页面都要用的
设计令牌、网络层、会话持久化一次性定下来，避免 P2 到处改样式。

**改了什么**

- 设计系统：`ui/theme/{Theme,Tokens}.kt`（颜色/字体/间距/圆角/尺寸）、
  `ui/components/{Buttons,Inputs,Layout,States}.kt`（按钮、输入框、卡片、加载/空/错误态）。
- 网络层：`ApiClient`（统一超时、错误体解析、`Retry-After`）、`ErrorMessages`（30 条英文错误 → 中文）、
  `PersistentCookieJar`（Cookie 快照经 `SecureStore` 加密落盘）。
- 会话：`SessionRepository`（`restore()` 用 `/auth/me` 恢复，401 清会话，离线保留 Cookie）。
- 三屏认证：登录 / 注册（含学校选择、邀请码、条款）/ 找回密码（两步、直接登录）。
- 导航：`LiLinkApp` + `Routes`，启动时先显示 Splash，`restore()` 决定去首页还是登录页。

**怎么验证**：真机 `flow.ps1` 断言「空表单点登录 → 请输入邮箱」「点注册 → 注册屏可见」；
随后用真实账号跑通 登录 → 首页 → 冷重启仍登录 → 退出 → 错误密码提示。

**取舍**：仍用单模块 `:app`，包路径已按 `core/data/feature` 分好，等 P2 再拆 Gradle 模块。

---

## `0f2a670` fix(p0): reach api.lilink.top from API 23-25 and script per-device smoke runs

**为什么**：Android 7.1.2 真机上第一次点「检查后端连通性」就失败了：

```
SSLHandshakeException: Unacceptable certificate: CN=YE2, O=Let
```

根因是 Let's Encrypt 2025 代证书链（leaf ← `CN=YE2` ← `CN=Root YE` ← `ISRG Root X2`）的中间根
不在 Android 7.x 的系统信任库里。服务端零改动，只能在客户端补信任锚。

**改了什么**

- `res/raw/isrg_root_x2.pem`（ISRG Root X2 自签根，2020-09-04 ~ 2040-09-17）+ `core/net/TlsTrust.kt`：
  系统信任库与内置根组成 `CompositeTrustManager`，**只增加信任锚**，不改 HostnameVerifier、不放宽其他 CA。
- `tools/agent/*`：全部支持 `-Serial`（多设备）；`probe.ps1` 增加 `-TapText`/`-Expect`/`-Fresh`，
  能「点一下并断言下一屏文字」，失败返回非零 —— 这样 Agent 才能自证改动有效。
- `docs/dev-environment.md`：两台真机的分工、TLS 问题原文与修法。

**怎么验证**：API 25 上 `HTTP 200`；API 34 复验 `PROBE OK`（该改动对现代设备零回归）。

**踩坑**：`screencap` 在息屏时是全黑图，必须先 `svc power stayon true` + `KEYCODE_WAKEUP`。

---

## `58632d5` feat(p0): Compose skeleton + verified CLI toolchain on Xperia 10 IV

**为什么**：没有 Android Studio，先用命令行证明「这台机器能编译、能装、能起」，
再谈业务代码；否则后面每个问题都会混着工具链问题一起排查。

**改了什么**

- Gradle 工程：`settings/build.gradle.kts`、`gradle/libs.versions.toml`（版本集中管理）、
  `gradle.properties`、wrapper 8.9、`app/build.gradle.kts`（minSdk 23 / targetSdk 34 / JVM 17 / desugaring）。
- Compose 主题与一个「环境自检」冒烟屏：显示设备型号、系统版本、minSdk/targetSdk、API 地址，
  按钮触发一次 `/v1/health` 请求并显示原始响应。
- `tools/agent/{build,deploy,probe,root}.ps1`：构建、安装（含 root 静默安装）、
  「启动 + 截图 + dump + logcat」取证、时间旅行/断网/清数据。

**怎么验证**：`assembleDebug` 2 分 07 秒 → APK 10,958 KB → 装到 Xperia 10 IV → 点按钮返回
`HTTP 200 {"ok":true,"service":"lilink-api",...}`；PC 侧同接口一致。

---

## `09f6326` chore: scaffold LiLink-android (docs + agent tooling placeholders)

**为什么**：先把仓库形态定下来——什么进版本库、什么不进、换行怎么处理、文档放哪。

**改了什么**

- `.gitignore`：忽略 `.gradle/`、`build/`、`local.properties`、`*.jks`、`tools/agent/out/`，
  **保留** `gradle/wrapper/gradle-wrapper.jar`（否则克隆后无法构建）。
- `.gitattributes`：`* text=auto eol=lf`，`*.ps1`/`*.bat` 用 CRLF。
- `README.md`、`docs/plans/2026-11-05-android-app.md`（实施方案从主仓同步过来）。

**怎么验证**：`git status` 干净；`local.properties` 与 `tools/agent/out/` 不出现在待提交列表里。
