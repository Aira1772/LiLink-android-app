# 本地服务端（用于客户端联调）

> 快速命令见 [debugging.md](debugging.md) 第 4 节。

主仓 `LiLink-main` 默认面向托管环境，但整套服务可以在本机跑起来。这套本地栈的用途只有一个：
**让 Android 客户端对着可随意重置、可看到验证码的 API 联调**，不参与任何发布流程。

## 跑在哪

| 组件 | 位置 | 端口 |
| --- | --- | --- |
| Node 24.22.2 | `C:\Dev_Env\node24`（官方 zip 解压，未进 PATH） | — |
| PostgreSQL 16.10 | `C:\Dev_Env\pgsql16`（EDB 免安装二进制，数据目录 `pgsql16\data`） | 127.0.0.1:5432 |
| API（NestJS） | `LiLink-main\apps\api`，`node dist/src/main.js` | 0.0.0.0:4000 |

不需要 Docker、不需要管理员权限，全部在用户目录下。

## 启停

```powershell
# PostgreSQL
C:\Dev_Env\pgsql16\bin\pg_ctl.exe -D C:\Dev_Env\pgsql16\data -l C:\Dev_Env\pgsql16\server.log start
C:\Dev_Env\pgsql16\bin\pg_ctl.exe -D C:\Dev_Env\pgsql16\data stop

# API（改代码后先 npm run build:api）
cd C:\Ed\LiLink\LiLink-main\apps\api
C:\Dev_Env\node24\node.exe dist/src/main.js
```

`GET http://127.0.0.1:4000/v1/health` 返回 `{"ok":true,...}` 即就绪。

## 首次初始化（已完成，重建时照做）

```powershell
cd C:\Ed\LiLink\LiLink-main
$env:Path = 'C:\Dev_Env\node24;' + $env:Path
npm install
npm run build:shared
npm run db:migrate:deploy    # 45 张表
npm run build:api            # seed 脚本从 dist/prisma/seed.js 加载
npm run db:seed:default      # 只种学校目录 + 问卷，不造匹配周期和用户
```

数据库账号 `lilink/lilink`，库名 `lilink`；`apps/api/.env` 由 `.env.example` 改写而来，
关键项是 `APP_ENV=development`（见下）与 `MAIL_DELIVERY_ENABLED=false`。

## 为什么拿这个栈测客户端

- `APP_ENV=development` + Node 非 production ⇒ `POST /v1/auth/request-code` 的响应里直接带
  `devCode`，注册页会显示「开发环境验证码：xxxxxx」，**不必配 SMTP 也能走完注册**。
- 数据库可随时清空重来：客户端的数据污染不会影响线上。
- 账号密码可以任意造，登录限流（5 次/分钟/IP）打满了重启 API 即可。

已建好的测试账号：

| 邮箱 | 密码 | 说明 |
| --- | --- | --- |
| `android.test1@nefu.edu.cn` | `LocalTest123` | 直接 HTTP 注册 |
| `android.test2@nefu.edu.cn` | `Android123` | 全程走 App 注册 |

## 客户端怎么连

物理设备连 USB 时用 `adb reverse` 把宿主端口映射到设备，**不经过局域网、不用改防火墙**：

```powershell
adb -s HQ625X4B01 reverse tcp:4000 tcp:4000

cd C:\Ed\LiLink\LiLink-android
$env:JAVA_HOME = 'C:\Dev_Env\Jdk21'
.\gradlew.bat :app:assembleDebug "-Plilink.apiBaseUrl=http://127.0.0.1:4000/v1"
.\tools\agent\deploy.ps1 -Serial HQ625X4B01
```

`API_BASE_URL` 是 `buildConfigField`，即编译期常量：不带 `-Plilink.apiBaseUrl` 出包就是线上
`https://api.lilink.top/v1`。明文 HTTP 只在 **debug** 资源里放开
（`app/src/debug/res/xml/network_security_config.xml`），release 仍然禁止明文。

## 已知缺口

- 没有 Mailpit（机器上没装 Docker），因此看不到真实邮件；验证码只能从 `devCode` 或 API 响应里拿。
- Web 端（Next.js）没跑，`CLIENT_ORIGIN` 只配了 `http://localhost:3000`；需要看网页时再
  `npm run dev:web`。
- 没有匹配周期/优惠券数据集；需要造数据时用 `db:seed`（要求 `SEED_TEST_PASSWORD`）或
  `apps/api/scripts/create-match-cycle.mjs`。

