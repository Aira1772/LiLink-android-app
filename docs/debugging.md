# 调试手册

从零到「真机上跑起来」的最小路径。全部命令在仓库根目录执行，PowerShell 5.1 与 7.x 都可。

## 0. 一次性环境

| 项 | 值 |
| --- | --- |
| JDK | `C:\Dev_Env\Jdk21`（必须 `$env:JAVA_HOME` 指向它） |
| Android SDK | `C:\Dev_Env\AndroidSdk`（`platforms;android-34`、`build-tools;34.0.0`、`platform-tools`） |
| adb | `C:\Dev_Env\AndroidSdk\platform-tools\adb.exe`（脚本内已固定，可用 `$env:ADB` 覆盖） |
| Node（本地服务端用） | `C:\Dev_Env\node24` |
| PostgreSQL（本地服务端用） | `C:\Dev_Env\pgsql16` |

> `$env:ANDROID_HOME` 是**未设置**的，所以不要依赖它；`local.properties` 里的 `sdk.dir` 指向 SDK。
> 安装过程与踩坑见 [dev-environment.md](dev-environment.md)。

## 1. 构建

```powershell
$env:JAVA_HOME = 'C:\Dev_Env\Jdk21'

# 连线上 API（默认）
.\gradlew.bat :app:assembleDebug --console=plain

# 连本地 API（见第 4 节）
.\gradlew.bat :app:assembleDebug "-Plilink.apiBaseUrl=http://127.0.0.1:4000/v1"
```

产物：`app/build/outputs/apk/debug/app-debug.apk`，首次约 2 分钟，增量约 4 秒。

**API 地址是编译期常量**：不带 `-Plilink.apiBaseUrl` 出包永远指线上，不会因为连着 USB 就自动改。

## 2. 安装到真机

```powershell
.\tools\agent\deploy.ps1                        # 自动选唯一在线设备
.\tools\agent\deploy.ps1 -Serial HQ625X4B01     # 多设备时必须指定
```

`-Root` 走 `su -c pm install -r`（Magisk 设备），跳过系统安装确认框。

## 3. 脚本速查

所有产物落在 `tools/agent/out/`（已 gitignore）。

| 脚本 | 用途 | 关键参数 |
| --- | --- | --- |
| `build.ps1` | 构建（失败只回显错误行） | `-Release`、`-Quiet` |
| `deploy.ps1` | 安装；退出码 2=无设备、3=无 APK | `-Serial`、`-Root` |
| `probe.ps1` | 启动 + 截图 + `uiautomator dump` + logcat，可断言 | `-Serial`、`-Fresh`、`-TapId`/`-TapText`、`-Expect`、`-Tag` |
| `flow.ps1` | 多步交互（tap/type/key/wait/expect/clear/launch） | `-Serial`、`-Tag`、`-Steps` |
| `root.ps1` | 时间旅行、断网、清数据、静默安装 | `-Serial`、`-Action` |

示例：

```powershell
# 冒烟：冷启动 → 点登录 → 断言校验提示
.\tools\agent\probe.ps1 -Serial HQ625X4B01 -Fresh -TapId login-submit -Expect '请输入邮箱'

# 完整登录链路
.\tools\agent\flow.ps1 -Serial HQ625X4B01 -Tag login -Steps @(
  'clear','launch','tap:login-email','type:you@school.edu.cn',
  'tap:login-password','type:YourPass123','key:BACK','tap:login-submit',
  'expect:you@school.edu.cn')
```

`-TapId` 依赖 `MainActivity` 里的 `testTagsAsResourceId = true`；新控件记得加 `Modifier.testTag("...")`。

## 4. 本地服务端（可选，但强烈建议用于注册/资料调试）

线上接口不能造数据、验证码要真收邮件。本地栈能让 `request-code` 直接把 `devCode` 放进响应里。

```powershell
# 起数据库
C:\Dev_Env\pgsql16\bin\pg_ctl.exe -D C:\Dev_Env\pgsql16\data -l C:\Dev_Env\pgsql16\server.log start

# 起 API（改过 api 代码要先 npm run build:api）
cd C:\Ed\LiLink\LiLink-main\apps\api
C:\Dev_Env\node24\node.exe dist/src/main.js

# 让设备通过 USB 访问本机 4000
adb -s HQ625X4B01 reverse tcp:4000 tcp:4000

# 用本地地址出包并安装
.\gradlew.bat :app:assembleDebug "-Plilink.apiBaseUrl=http://127.0.0.1:4000/v1"
.\tools\agent\deploy.ps1 -Serial HQ625X4B01
```

测试账号：`android.test1@nefu.edu.cn / LocalTest123`、`android.test2@nefu.edu.cn / Android123`。
完整说明见 [local-api.md](local-api.md)。

## 5. 故障排查

| 现象 | 原因 | 处理 |
| --- | --- | --- |
| 截图为全黑 | 设备息屏 | `svc power stayon true` + `input keyevent KEYCODE_WAKEUP`（`probe.ps1` 已内置） |
| `SSLHandshakeException: Unacceptable certificate: CN=YE2` | Android ≤25 系统信任库缺 2025 代中间根 | 已内置 ISRG Root X2 信任锚；若换域名/CA 需更新 `res/raw/*.pem` |
| 脚本报「无法覆盖变量 PID」 | `$pid` 是 PowerShell 只读自动变量 | 用 `$appPid` 等自定义名字 |
| `psql -c 'select * from "School"'` 说表不存在 | PowerShell 5.1 会吞掉传给原生 exe 的双引号 | 把 SQL 写进 `.sql` 文件，用 `-f` 执行 |
| `pg_ctl start` 之后命令一直不返回，杀掉后库连不上 | 前台启动的 postgres 是命令的子进程，连带被杀 | `Start-Process -FilePath pg_ctl.exe -WindowStyle Hidden ...` 让服务脱离 |
| `no node with resource-id ...` | 页面在登录态、不在期望的屏幕 | 流程第一步加 `clear`（`pm clear`）或先 `tap:home-logout` |
| 点击坐标算出来了但没反应 | Compose 语义节点在键盘遮挡区 / 滚出屏幕 | 先 `key:BACK` 收起键盘，或先 `swipe` |
| `adb devices` 缺设备 | 未授权 / 掉线 | 重插、`adb kill-server && adb start-server`；多设备时必须 `-Serial` |
| 构建卡在下载 | Gradle 分发或依赖首次拉取 | 等首次 3–4 分钟；`gradle.properties` 已开 caching/parallel |

## 6. 日志

```powershell
# 只看崩溃与业务日志
adb -s HQ625X4B01 logcat -d -v time AndroidRuntime:E LiLink:* *:S
```

业务侧只用 `Log.d("LiLink.Api", "$method $path → $code")`，**不打印 body / header / cookie / 联系方式**。
