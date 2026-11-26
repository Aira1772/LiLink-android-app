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

### 4.1 造一轮能看的匹配（P3 现场）

`Match` 的对方信息来自 `UserCycleDashboardSnapshot`，但**不要手写快照**：REVEALED 轮只要存在参与记录、
缺快照行时，`DashboardSnapshotService.ensureSnapshots` 会用真实 builder 补一份。所以只需要写
cycle / participation / match / participant 四张表。

```sql
-- 本周 OPEN（报名、改意向）
insert into "MatchCycle" (id, codename, status, "revealAt", "participationDeadline")
values ('cycle_p3_open', '桂花轮', 'OPEN', now() + interval '4 days', now() + interval '3 days');

-- 上一轮 REVEALED（来信、历史）
insert into "MatchCycle" (id, codename, status, "revealAt", "participationDeadline")
values ('cycle_p3_revealed', '梧桐轮', 'REVEALED', now() - interval '2 hours', now() - interval '3 hours');

insert into "CycleParticipation" ("cycleId", "userId", status, intent)
select 'cycle_p3_open', id, 'OPTED_IN', 'BOTH' from "User" where email like 'android.test%';
insert into "CycleParticipation" ("cycleId", "userId", status, intent)
select 'cycle_p3_revealed', id, 'OPTED_IN', 'BOTH' from "User" where email like 'android.test%';

insert into "Match" (id, "cycleId", score, "revealedAt", "introducedAt")
values ('match_p3_demo', 'cycle_p3_revealed', 86.5, now() - interval '2 hours', now() - interval '2 hours');
```

`MatchParticipant` 两条，`profileSnapshot` 决定来信里显示的名字与四项事实，`introducedContactType/Value`
就是「联系方式」那一行：

```json
{"introLine":"喜欢逛旧书店和夜跑，想找一个可以一起安静待着的人。","gender":"男",
 "partnerGenders":["女"],"vipActive":false,"educationVerified":false}
```

- 改完名字/介绍要 `delete from "UserCycleDashboardSnapshot" where "cycleId"='cycle_p3_revealed'` 再重启 App，
  否则看到的是旧快照。
- `latestMatch` 只认**最近一轮** REVEALED，更早的匹配只在历史里；夹具里别再放更近的 REVEALED 轮次。
- 验证完举报要复原三张表：`Report`、`Block`、`UserCycleDashboardSnapshot`（举报会写 Block，只删 Report 不够）。
- 中文 SQL 用 `[System.IO.File]::WriteAllText($path, $sql, (New-Object System.Text.UTF8Encoding($false)))`
  写文件再 `psql -f`；`psql -c` 直接传中文会 `invalid byte sequence for encoding "UTF8"`。
## 5. 验证提醒、401 与快照缓存

三者的共同前提：本机 API 起着、设备 `adb reverse tcp:4000 tcp:4000`、包里 `-Plilink.apiBaseUrl=http://127.0.0.1:4000/v1`。

**揭晓提醒**——线上库造不出数据，本地库直接写一条本周的 cycle（`tools/agent/out/p1-cycle.sql` 是现成模板）：

```powershell
& 'C:\Dev_Env\pgsql16\bin\psql.exe' -U postgres -d lilink -f tools\agent\out\p1-cycle.sql
```

注意 Prisma 的 `DateTime` 落成 `timestamp(3)` **无时区**，SQL 里必须写 `(now() AT TIME ZONE 'UTC')`，
否则 +08:00 服务器会把「13 分钟后」写成 8 小时后。

```powershell
# 闹钟挂上了没有：window=0 表示精确闹钟，window=+15m0s0ms 表示降级窗口
adb -s HQ625X4B01 shell "dumpsys alarm | grep -i -A4 lilink"
# API 34 默认不给精确闹钟权限，想验证精确分支就先手动授予（等价于用户在设置里打开）
adb -s HQ625X4B01 shell "cmd appops set top.lilink.app SCHEDULE_EXACT_ALARM allow"
# 手动投递一次（receiver 是 exported=false，普通 shell 广播会被丢掉，必须 su）
adb -s HQ625X4B01 shell "su -c 'am broadcast -a top.lilink.app.action.REVEAL_REMINDER -n top.lilink.app/top.lilink.app.core.reminder.RevealAlarmReceiver --es extra_cycle_id <cycleId>'"
adb -s HQ625X4B01 logcat -d -v time LiLink.Reminder:D *:S
```

`dumpsys notification --noredact | grep -i top.lilink` 能看到通知记录；正文只允许出现「本周匹配有结果了」这类文案，
**不允许出现对方姓名/联系方式**。

```powershell
# WorkManager 兜底：看下一次计划运行时间与是否真的跑过
adb -s HQ625X4B01 shell "dumpsys jobscheduler | grep -A6 'JOB #u0a408'"
adb -s HQ625X4B01 logcat -d -v time LiLink.Reminder:D WM-WorkerWrapper:I *:S
```

注意 `cmd jobscheduler run -f <pkg> <jobId>` 在本机实测**不可靠**：JobScheduler 会执行一次并重新排队，
但 WorkManager 那份 `SystemIdInfo` 里的 system id 随之漂移，`doWork` 并不会被调用（日志里什么都没有）。
要看兜底是否真的执行，直接等 15 分钟周期，或看 `WM-WorkerWrapper: Worker result` 那一行。

**全局 401**——把服务端的签名密钥换掉即可让现有 Cookie 立刻失效（改完记得改回来）：

```powershell
# apps/api/.env 里临时改 JWT_SECRET，重启 API，然后在首页点「刷新」
adb -s HQ625X4B01 logcat -d -v time LiLink.Session:D *:S
# 期望：session expired on home, returning to login → 登录后 signed in, continuing to home (redirect=home)
```

**首屏快照缓存**——停掉 API 后冷启动，应直接看到上一次的内容加缓存横幅，而不是登录页：

```powershell
.\tools\agent\probe.ps1 -Serial HQ625X4B01 -Fresh -Expect '当前展示的是缓存内容'
```

## 6. 故障排查

| 现象 | 原因 | 处理 |
| --- | --- | --- |
| 截图为全黑 | 设备息屏 | `svc power stayon true` + `input keyevent KEYCODE_WAKEUP`（`probe.ps1` 已内置） |
| `SSLHandshakeException: Unacceptable certificate: CN=YE2` | Android ≤25 系统信任库缺 2025 代中间根 | 已内置 ISRG Root X2 信任锚；若换域名/CA 需更新 `res/raw/*.pem` |
| 脚本报「无法覆盖变量 PID」 | `$pid` 是 PowerShell 只读自动变量 | 用 `$appPid` 等自定义名字 |
| `psql -c 'select * from "School"'` 说表不存在 | PowerShell 5.1 会吞掉传给原生 exe 的双引号 | 把 SQL 写进 `.sql` 文件，用 `-f` 执行 |
| `pg_ctl start` 之后命令一直不返回，杀掉后库连不上 | 前台启动的 postgres 是命令的子进程，连带被杀 | `Start-Process -FilePath pg_ctl.exe -WindowStyle Hidden ...` 让服务脱离 |
| `no node with resource-id ...` | 页面在登录态、不在期望的屏幕 | 流程第一步加 `clear`（`pm clear`）或先 `tap:home-logout` |
| 点击坐标算出来了但没反应 | Compose 语义节点在键盘遮挡区 / 滚出屏幕 | 先 `key:BACK` 收起键盘，或先 `swipe` |
| 邮箱被输入法改成 `Android@...` | 输入法按句首大写 | 字段已声明 `KeyboardCapitalization.None` + 关自动纠错；脚本里仍建议 `type:` 小写后再核对 |
| `am broadcast` 显示 `Broadcast completed` 但通知没出来 | receiver `exported=false`，shell（uid 2000）的广播被丢弃 | 用 `su -c 'am broadcast ...'`；或直接等真闹钟 |
| 闹钟到点没响，`dumpsys alarm` 里还在 | API 31+ 未授予精确闹钟，走 15 分钟窗口，系统会延后 | 正常行为；要准点就 `cmd appops set <pkg> SCHEDULE_EXACT_ALARM allow`，或靠 `RevealSyncWorker` 兜底 |
| `cmd jobscheduler run -f` 说 Running 但 worker 没动 | 强制运行会让 JobScheduler 换新 id，与 WorkManager 的 `SystemIdInfo` 对不上 | 别用强制运行验证兜底，等 15 分钟周期，或看 `WM-WorkerWrapper: Worker result` |
| 后台任务日志里 `worker synced cycle=none` | 服务端已把该 cycle 翻成 `REVEALED`，不再算「本周」 | 造数据时把 `revealAt` 设在未来 3–10 分钟，别设成过去 |
| 杀掉后台 job 后 4000 端口仍被占用 | 后台 pwsh 的 node 子进程成了孤儿 | `$p=(Get-NetTCPConnection -LocalPort 4000 -State Listen).OwningProcess; Stop-Process -Id $p -Force` |
| 数据库里 `revealAt` 比预期晚 8 小时 | `timestamp(3)` 无时区，本地 `now()` 被当成 UTC | SQL 写 `(now() AT TIME ZONE 'UTC')` |
| `adb devices` 缺设备 | 未授权 / 掉线 | 重插、`adb kill-server && adb start-server`；多设备时必须 `-Serial` |
| 构建卡在下载 | Gradle 分发或依赖首次拉取 | 等首次 3–4 分钟；`gradle.properties` 已开 caching/parallel |
| 首页显示「当前展示的是缓存内容」但 `curl 127.0.0.1:4000/v1/health` 正常 | 重新安装 App 后 `adb reverse` 丢失，设备侧连不到 4000 | 每台设备重跑 `adb -s <serial> reverse tcp:4000 tcp:4000`，再在首页点「刷新」 |
| 底部弹层 / 对话框里的 `tap:<tag>` 找不到 | 弹层跑在独立 window，`MainActivity` 上的 `testTagsAsResourceId` 不生效 | 该弹层根节点自行声明 `Modifier.semantics { testTagsAsResourceId = true }`（`JoinIntentSheet` 已加）；或者改用 `tapText:` |
| 点「修改匹配意向」提示「请先完成「资料」中的问卷」 | 服务端要求已提交问卷才允许改参与状态 | 正常行为；未提交问卷时首页只给「去完成匹配资料」入口 |
| `remote object ... not found` / 库表里没有 `Session` | 会话是无状态 JWT Cookie，服务端不落库 | 造 401 改 `apps/api/.env` 的 `JWT_SECRET` 后重启 API（见 §5） |

## 6. 日志

```powershell
# 只看崩溃与业务日志
adb -s HQ625X4B01 logcat -d -v time AndroidRuntime:E LiLink:* *:S
```

业务侧只用 `Log.d("LiLink.Api", "$method $path → $code")`，**不打印 body / header / cookie / 联系方式**。

## 7. 字体：Maple Mono 的中文字距

`app/src/main/res/font/maple_mono_cn_regular.ttf` 不是原版 Maple Mono NL CN。上游把全角字形
（汉字 / 假名 / 全角标点）的步进设成 **1.2em**，也就是「两格拉丁 = 一格中文」——写代码时对齐，
放到正文里每个汉字就比系统中文字宽 20%，整屏看起来「字距偏大」。

`tools/agent/tighten-cjk-font.py` 把这些字形改成 **1em**，并按墨迹重新居中（全角标点保持原来的
相对位置），于是中文节奏与 Classic 一致，拉丁和数字仍是 0.6em，邮箱、英文、数字串不受影响。
工作区里这份 `.ttf` 已经是改过 1em 的版本；脚本是幂等的——对已经改过的字体再跑一次没有可改的字形，
它不会把 1em 变成 0.8em，想换数值必须从上游原版重新开始。

要调松紧（1em 太紧、想留一点气口时），先把原版字体换回来——`tools/agent/out/` 里的
`maple_mono_cn_original.ttf` 是本机留下的 1.2em 原版（gitignore 目录，不进仓库），没有就重新下载
Maple Mono NL CN Regular：

```powershell
python -m pip install fonttools
Copy-Item tools/agent/out/maple_mono_cn_original.ttf app/src/main/res/font/maple_mono_cn_regular.ttf -Force
python tools/agent/tighten-cjk-font.py app/src/main/res/font/maple_mono_cn_regular.ttf 1080
.\tools\agent\build.ps1
```

1000 = 1em（默认，与 Classic 同宽），1200 = 原版。改完记得重新装机看一眼——
`.\tools\agent\probe.ps1 -Serial HQ625X4B01 -Tag font` 能顺手留一张截图。字体是 OFL 1.1，
允许修改后再分发。
