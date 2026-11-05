# 提交记录说明

本仓按「阶段 + 目的」提交，一次提交是一个可独立验证的状态。下面按时间倒序，每条说明**为什么做**、
**改了什么**、**怎么验证**。

约定：

- 格式 `type(scope): subject`，type 取 `feat/fix/chore/docs/test`，scope 用阶段号（`p0`/`p1`）或模块名。
- 每条提交都应能通过 `tools/agent/build.ps1 -Quiet`；涉及界面的还要附上真机 `probe` 结论。
- 作者身份目前是占位值 `LiLink Dev <dev@lilink.local>`（未配置全局 git identity），
  需要改成真实身份时用 `git commit --amend --reset-author` 或 `git rebase --exec 'git commit --amend --reset-author --no-edit'`。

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
