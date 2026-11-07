# tools/agent

Agent 驱动的开发-调试闭环脚本（设计见实施方案 §8.5）。每个脚本都自证，不依赖人看屏幕。

| 脚本 | 作用 | 退出码 |
| --- | --- | --- |
| `build.ps1` | `:app:assembleDebug`（`-Release` 打 release），失败只回显首个 `e:` 行与 FAILURE 块 | Gradle 的退出码 |
| `deploy.ps1` | 装最新 APK；`-Root` 走 `su -c pm install -r` 跳过「未知来源」弹窗 | 2 无设备 / 3 无 APK / adb 的退出码 |
| `probe.ps1` | 亮屏 → `am start -W` → 截图 + `uiautomator dump` + logcat，自动判定 `FATAL EXCEPTION` / `ANR in` / 前台窗口 | 1 判定失败 |
| `root.ps1` | Magisk root 才能做的事：保持亮屏、改系统时间（测揭晓倒计时）、断网、清数据 | — |
| `flow.ps1` | 按 `-Steps launch/tap:<tag>/type:<text>/key:<KEY>/expect:<文本>` 驱动一条链路并断言屏幕文字 | 1 断言失败 |
| `mock-maintenance.ps1` | 本机假 API：只会 503（带 `Retry-After`）/ 429，用来复现维护页与限流 | — |
| `make-icons.ps1` | 从网站 `icon-512.png` 派生 5 档 `mipmap-*` 与 adaptive / 圆形图标（先量字形 bbox 再取景） | — |

产物统一落在 `tools/agent/out/`（已在 `.gitignore` 中忽略）。

## 断言约定

1. **语义优先**：读 `probe.ps1` 打印的可见文案，或直接解析 `<tag>.xml`；截图只作回归。
2. 所有可交互元素必须带 `Modifier.testTag(...)` 与中文 `contentDescription`。
3. 出现 `FATAL EXCEPTION`、`ANR in top.lilink.app` 即为失败，不看功能是否「看起来正常」。
4. debug 日志必须脱敏：不打印 cookie、联系方式、验证码。

## 环境

脚本假定：`JAVA_HOME=C:\Dev_Env\Jdk21`、SDK 在 `C:\Dev_Env\AndroidSdk`、`adb` 用 SDK 内的那份（可用 `$env:ADB` 覆盖）。完整清单见 [docs/dev-environment.md](../../docs/dev-environment.md)。
