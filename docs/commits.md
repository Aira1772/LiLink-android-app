# 提交记录说明

本仓按「阶段 + 目的」提交，一次提交是一个可独立验证的状态。下面按时间倒序，每条说明**为什么做**、
**改了什么**、**怎么验证**。

约定：

- 格式 `type(scope): subject`，type 取 `feat/fix/chore/docs/test`，scope 用阶段号（`p0`/`p1`）或模块名。
- 每条提交都应能通过 `tools/agent/build.ps1 -Quiet`；涉及界面的还要附上真机 `probe` 结论。
- 作者身份目前是占位值 `LiLink Dev <dev@lilink.local>`（未配置全局 git identity），
  需要改成真实身份时用 `git commit --amend --reset-author` 或 `git rebase --exec 'git commit --amend --reset-author --no-edit'`。

---

## `a2a24f7` feat(p1): cache the home screen, recover from 401, and remind at reveal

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
