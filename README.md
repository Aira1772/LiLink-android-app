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

真机矩阵（端到端，非模拟）：

| 设备 | 结果 |
| --- | --- |
| Xperia 10 IV / Android 14（API 34） | 冷启动 1.4 s；登录 → 首页 → 冷重启仍登录 → 退出 → 错误密码提示「邮箱或密码不正确。」；断网冷启动显示缓存快照；401 自动回登录后重新登录回到首页；精确闹钟未授权时降级为 15 分钟窗口；四个标签页与头像菜单可交互 |
| Alps AI_player / Android 7.1.2（API 25，480×1120） | 冷启动 2.9 s；同样的登录链路通过（需内置 ISRG Root X2 信任锚，见 dev-environment.md）；新版四标签页版式在 480×1120 无截断；揭晓提醒按精确闹钟准点弹出，通知不含对方信息 |

`tools/agent/flow.ps1` 用脚本驱动整条链路并断言屏幕文字，例如：

```powershell
.\tools\agent\flow.ps1 -Serial HQ625X4B01 -Tag login -Steps @(
  'launch', 'tap:login-email', 'type:you@school.edu.cn',
  'tap:login-password', 'type:...', 'key:BACK',
  'tap:login-submit', 'expect:<登录后才会出现的文字>'
)
```
