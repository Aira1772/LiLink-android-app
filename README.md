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

**P1 进行中**：设计系统、网络层、会话持久化、登录 / 注册 / 找回密码三屏、导航骨架已完成并在真机验证；
待做的是启动快照缓存、全局 401 跳转与揭晓提醒。

真机矩阵（端到端，非模拟）：

| 设备 | 结果 |
| --- | --- |
| Xperia 10 IV / Android 14（API 34） | 冷启动 1.4 s；登录 → 首页 → 冷重启仍登录 → 退出 → 错误密码提示「邮箱或密码不正确。」 |
| Alps AI_player / Android 7.1.2（API 25，480×1120） | 冷启动 2.9 s；同样的登录链路通过（需内置 ISRG Root X2 信任锚，见 dev-environment.md） |

`tools/agent/flow.ps1` 用脚本驱动整条链路并断言屏幕文字，例如：

```powershell
.\tools\agent\flow.ps1 -Serial HQ625X4B01 -Tag login -Steps @(
  'launch', 'tap:login-email', 'type:you@school.edu.cn',
  'tap:login-password', 'type:...', 'key:BACK',
  'tap:login-submit', 'expect:<登录后才会出现的文字>'
)
```
