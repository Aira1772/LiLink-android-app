# LiLink Android

LiLink（校园里的，认真相遇）的 **Android 原生客户端**。Kotlin + Jetpack Compose，不套 WebView，直接对话现有 `https://api.lilink.top/v1` 接口。

- 产品与 Web 端：LiLink 主仓
- 概览与进度：[docs/overview.md](docs/overview.md)
- 构建 / 装机 / 调试：[docs/debugging.md](docs/debugging.md)
- 提交记录说明：[docs/commits.md](docs/commits.md)
- 完整实施方案：[docs/plans/2026-11-05-android-app.md](docs/plans/2026-11-05-android-app.md)
- 本地服务端联调：[docs/local-api.md](docs/local-api.md)（自带 Postgres 16 + NestJS API，验证码直接可见）
- 分发：GitHub Releases 纯 APK（不上架应用商店，无内购，App 内无支付）

## 约束

| 项 | 值 |
| --- | --- |
| minSdk | 23（硬需求） |
| targetSdk / compileSdk | 34 |
| 服务端改动 | 零——本仓只做现有 API 的客户端 |
| 支付 | App 内不做；VIP 购买/激活跳系统浏览器 |

## 构建（Android SDK Command-line Tools，无需 Android Studio）

```powershell
# 一次性：见 docs/dev-environment.md
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk

# 或者用脚本（支持多设备 -Serial）
.\tools\agent\build.ps1
.\tools\agent\deploy.ps1 -Root
.\tools\agent\probe.ps1 -Serial <sn> -Fresh -TapId login-submit -Expect '请输入邮箱'
```

> `settings.gradle.kts` 把腾讯镜像 `https://mirrors.cloud.tencent.com/nexus/repository/maven-public/`
> 放在 `google()` / `mavenCentral()` 之前：这台机器直连 `repo.maven.apache.org` 与 `dl.google.com` 时
> TLS 握手失败（`CRYPT_E_REVOCATION_OFFLINE` / handshake 中断），而 Gradle 遇到传输错误会直接中止、
> 不会跳到下一个仓库——镜像必须排在最前，ZXing 才能在首次构建时解析成功。

## 状态

**P0 地基完成（2026-11-05）**：CLI 工具链、Gradle 工程骨架、Compose 主题、`tools/agent`
脚本，以及一个「环境自检」冒烟屏。

**P1 完成（2026-11-05）**：设计系统、导航骨架、通用加载/空/错误态、Cookie 会话（加密落盘 + `/auth/me` 恢复）、
登录 / 注册 / 找回密码三屏、**首屏快照缓存**、**全局 401 → 回登录并保留目标页**、**揭晓时刻本地提醒**
（AlarmManager 精确闹钟 + 15 分钟窗口降级 + WorkManager 兜底 + 开机重挂），首页已是真实的「本周匹配」页。

**界面按网站移动端重排（2026-11-05）**：页头（鸽标 + LiLink + 头像菜单）、四标签底栏（首页 / 我的匹配 /
我的资料 / 用户中心）、首页的问候 → 活动轮播 → 本周匹配卡（倒计时 / 意向 / 提醒）→ 三步骤指引，
都与 `LiLink-main/apps/web` 的移动端保持一致；尺寸走本仓令牌而不是照抄网站像素。我的匹配 / 我的资料 /
用户中心先出版式，P2（资料与问卷）和 P4（权益与 VIP）再接数据与编辑。

**P1 收口（2026-11-06）**：补上方案里剩下的三处「异常与反馈」——**维护页**（任一请求 503 + `Retry-After`
就全屏盖住，倒计时结束后自动 `GET /health` 探活，成功即撤下并回到原页面，失败则续期；「立即重试」可手动探活）、
**登录 429 倒计时**（提示条逐秒递减，主按钮同时禁用并显示「N 秒后可重试」）、**操作确认 Snackbar**（报名 /
撤回成功后的轻提示）与**首屏骨架屏**（首装首绘占位，替代转圈的「正在加载本周信息…」）。503 不再写进表单错误，
服务恢复后不会残留「系统正在升级」的红字。

`tools/agent/mock-maintenance.ps1` 是这轮的取证工具：本机起一个只会 503/429 的假 API，配合
`adb reverse` 和 `-Plilink.apiBaseUrl=http://127.0.0.1:8099/v1` 就能在两分钟内复现维护页与限流，
不必等线上真进入发布窗口。

**P2 资料 / P3 匹配主环完成（2026-11-06）**：名片、27 题问卷（单选 / 多选 / 量表）、硬性条件、
联系方式（revision CAS）与 VIP 门控的高级筛选都落库；首页报名与改意向、我的匹配（本周参与条、
来信卡、受限卡、过往记录、举报）全部接真实接口。

**P4 权益完成（2026-11-07）**：用户中心接真实 VIP 状态与教育卡，优惠券列表（`/overview` + keyset
`/page` 分页、已读上报）与**核销码弹层**（RFC 6238 TOTP，60 s / 6 位 / SHA1 / ±1 窗口，二维码 + 6 位数字，
每秒刷新、状态轮询退避到 20 s，核销/过期/作废自动收尾）；邀请页（邀请码、6 渠道复制并上报 `SHARE`、
微信 / 二维码分发）；VIP 只读 + 激活码激活（ACTIVATED / EXTENDED / REACTIVATED / ALREADY_REDEEMED
四种结果文案），**购买一律跳系统浏览器**打开云猫小铺 `https://catfk.com/item/ry2djy`；学历认证支持
邀请码 + 学校选择与教育邮箱验证码两条路径。用户中心补齐「身份徽章」（`VIP ✦` / 教育用户）与
**注销账号**（密码 + 输入「注销账号」二次确认；5xx 进入「结果待确认」并用 `/auth/me` 复核，不会
让用户盲目重试）。应用图标也在这轮落地（与网站 `icon-512.png` 同源的
adaptive icon，见 `tools/agent/make-icons.ps1`）。

真机矩阵（端到端，非模拟）：

| 设备 | 结果 |
| --- | --- |
| Xperia 10 IV / Android 14（API 34） | 冷启动 1.4 s；登录 → 首页 → 冷重启仍登录 → 退出 → 错误密码提示「邮箱或密码不正确。」；断网冷启动显示缓存快照；401 自动回登录后重新登录回到首页；精确闹钟未授权时降级为 15 分钟窗口；四个标签页与头像菜单可交互 |
| Alps AI_player / Android 7.1.2（API 25，480×1120） | 冷启动 2.9 s；同样的登录链路通过（需内置 ISRG Root X2 信任锚，见 dev-environment.md）；新版四标签页版式在 480×1120 无截断；揭晓提醒按精确闹钟准点弹出，通知不含对方信息 |

P4 的端到端取证（Xperia 10 IV，本地 Postgres + NestJS，`adb reverse tcp:4000`）：

| 链路 | 结果 |
| --- | --- |
| 优惠券 | 列表可用/历史分段正确；核销码 `ABC234-250775` 与 Python 独立实现同窗口一致（RFC 6238 向量先自检）；`status` 改 `REDEEMED` 后约 30 s 自动切「优惠券已核销。」并移入历史 |
| 邀请 | 邀请码、名额 `0 / 3`、6 渠道分享弹层、扫码二维码均正常；复制即上报 `SHARE` |
| VIP | 激活码 → 「VIP 开通成功」，卡片转「已开通 · 有效期至 2026/12/07 北京时间」，用户中心同步 |
| 学历 | 已认证显示学校；未认证可走「邀请码 + 选择学校」完成认证（成功提示「已通过邀请码完成教育认证。」） |
| 图标 | 应用信息里显示鸽子图标（adaptive，奶油底），圆角/圆形裁剪无白边 |

`tools/agent/flow.ps1` 用脚本驱动整条链路并断言屏幕文字，例如：

```powershell
.\tools\agent\flow.ps1 -Serial HQ625X4B01 -Tag login -Steps @(
  'launch', 'tap:login-email', 'type:you@school.edu.cn',
  'tap:login-password', 'type:...', 'key:BACK',
  'tap:login-submit', 'expect:<登录后才会出现的文字>'
)
```
