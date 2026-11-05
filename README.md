# LiLink Android

LiLink（校园里的，认真相遇）的 **Android 原生客户端**。Kotlin + Jetpack Compose，不套 WebView，直接对话现有 `https://api.lilink.top/v1` 接口。

- 产品与 Web 端：LiLink 主仓
- 实施方案：[docs/plans/2026-11-05-android-app.md](docs/plans/2026-11-05-android-app.md)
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
.\tools\agent\probe.ps1 -Serial <sn> -Fresh -TapText '检查后端连通性' -Expect 'HTTP 200'
```

## 状态

**P0 地基完成（2026-11-05）**：CLI 工具链、Gradle 工程骨架、Compose 主题、四个 `tools/agent`
脚本，以及一个「环境自检」冒烟屏。已在两台真机上跑通端到端：

| 设备 | 结果 |
| --- | --- |
| Xperia 10 IV / Android 14（API 34） | 安装、启动、`HTTP 200` |
| Alps AI_player / Android 7.1.2（API 25，480×1120） | 安装、启动、`HTTP 200`（需内置 ISRG Root X2 信任锚，见 dev-environment.md） |

尚未开始 P1（导航骨架 + 认证）。
