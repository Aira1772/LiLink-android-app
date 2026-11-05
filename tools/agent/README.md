# tools/agent

Agent 驱动的开发-调试闭环脚本。设计见实施方案 §8.5。

| 脚本 | 作用 |
| --- | --- |
| `build.ps1` | `./gradlew :app:assembleDebug --console=plain`，失败只输出首个 `e:` 行 |
| `deploy.ps1` | `adb install -r`（root 设备可走 `su -c pm install -r`） |
| `probe.ps1` | `am start -W` + `screencap` + `uiautomator dump` + `logcat` 过滤 |
| `flow.ps1` | `am instrument` 跑主链路 |
| `root.ps1` | 改系统时间、断网、清数据、静默安装 |

产物统一写 `tools/agent/out/`（已在 .gitignore 中忽略）。
