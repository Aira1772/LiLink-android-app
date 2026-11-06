# Dev environment — verified 2026-11-05

> 日常命令见 [debugging.md](debugging.md)；本文只记录一次性安装过程与踩坑。

Everything below was verified by building and launching the P0 smoke APK on
physical devices. No Android Studio is used anywhere.

## Versions

| Component | Value |
| --- | --- |
| JDK | OpenJDK 21.0.12.1 LTS — `C:\Dev_Env\Jdk21` (`JAVA_HOME`) |
| Git | 2.56.0.windows.2 |
| Android SDK root | `C:\Dev_Env\AndroidSdk` |
| cmdline-tools | `C:\Dev_Env\AndroidSdk\cmdline-tools\latest` (sdkmanager) |
| platform-tools | 37.0.1 (`adb`) |
| platforms | `android-34` (rev 3) |
| build-tools | `34.0.0` |
| Gradle | 8.9 — bootstrap copy at `C:\Dev_Env\Gradle\gradle-8.9`, project uses the wrapper |
| AGP / Kotlin | 8.7.3 / 2.0.21 |
| Compose BOM | 2024.10.01 |

## Test devices

| Serial | Device | OS | Screen | Root | Notes |
| --- | --- | --- | --- | --- | --- |
| `HQ625X4B01` | Sony XQ-CC54 (Xperia 10 IV) | Android 14 / API 34 | 1080×2520 @420dpi | Magisk (`uid=0`, `context=u:r:magisk:s0`) | primary device, target SDK |
| `0123456789ABCDEF` | Alps `AI_player` | Android 7.1.2 / API 25 | 480×1120 @240dpi (320dp wide) | Magisk (`/sbin/su`) | oldest real device on hand, **no GMS**, narrow-screen layout check |

`minSdk 23` is a hard requirement, so API 25 is the floor we can actually test today;
there is no API 23/24 device or emulator image installed yet.

## Getting a shell ready

The machine has no persistent `ANDROID_HOME` / `PATH` entries. Every session needs:

```powershell
$env:JAVA_HOME      = 'C:\Dev_Env\Jdk21'
$env:ANDROID_HOME   = 'C:\Dev_Env\AndroidSdk'
$env:ANDROID_SDK_ROOT = 'C:\Dev_Env\AndroidSdk'
$env:PATH          += ';C:\Dev_Env\AndroidSdk\platform-tools;C:\Dev_Env\AndroidSdk\cmdline-tools\latest\bin'
```

`local.properties` (gitignored) carries `sdk.dir=C\:\\Dev_Env\\AndroidSdk`, so Gradle
finds the SDK even without `ANDROID_HOME`.

## Build / install / inspect

```powershell
.\tools\agent\build.ps1              # debug APK
.\tools\agent\build.ps1 -Release     # release APK
.\tools\agent\deploy.ps1             # adb install -r the newest debug APK
.\tools\agent\probe.ps1              # launch + screenshot + ui dump + logcat

# one-step smoke: cold start, tap a Compose testTag or a visible text, assert the next screen
.\tools\agent\probe.ps1 -Serial HQ625X4B01 -Tag login -Fresh `
    -TapId 'login-submit' -Expect '请输入邮箱'

# multi-step flow: form filling, keyboard dismissal, server round-trip assertions
.\tools\agent\flow.ps1 -Serial HQ625X4B01 -Tag login-ok -Steps @(
    'launch',
    'tap:login-email', 'type:you@school.edu.cn',
    'tap:login-password', 'type:...',
    'key:BACK',            # hide the IME so the submit button is not covered
    'tap:login-submit',
    'expect:<text that only appears after signing in>'
)
```

`-TapId` relies on `testTagsAsResourceId` being enabled on the root composable
(`MainActivity.kt`), which exposes each `Modifier.testTag(...)` as a `resource-id` in the
uiautomator dump. Tapping by id survives copy changes; tapping by text does not, so prefer
`-TapId` for anything that is part of a regression gate.

All three scripts take `-Serial <serial>`; with two phones attached a bare `adb`
fails with `more than one device`, so pass it explicitly.

Artifacts land in `tools/agent/out/` (gitignored). `probe.ps1` exits 1 on
`FATAL EXCEPTION`, `ANR in`, a lost foreground window, or a missing `-Expect` text,
which is what makes it usable as a CI gate rather than an eyeball tool.

## TLS on Android 7.x (fixed 2026-11-05)

`api.lilink.top` serves a Let's Encrypt chain of the 2025 generation:

```
api.lilink.top  <-  YE2  <-  Root YE  <-  ISRG Root X2  (cross-signed by ISRG Root X1)
```

API 25's trust store has 156 CAs and contains neither `Root YE` (started 2025) nor
`ISRG Root X2`, so a stock client fails the handshake with:

```
SSLHandshakeException: Unacceptable certificate: CN=YE2, O=Let's Encrypt, C=US
```

The server side must not change (zero-server-change constraint), so the anchor is
shipped with the app: `app/src/main/res/raw/isrg_root_x2.pem` (self-signed ISRG Root X2,
valid to 2040) plus `core/net/TlsTrust.kt`, which composes the platform
`X509TrustManager` with one built from that bundled root and installs the pair into a
single shared `OkHttpClient`. Hostname verification and the platform store are untouched;
on API 26+ the bundled anchor is simply redundant.

Verified on the API 25 device: `HTTP 200 · {"ok":true,"service":"lilink-api",...}`.

## Gotchas found the hard way

1. **sdkmanager layout.** A bare `cmdline-tools` directory is rejected with
   `Error: Could not determine SDK root`; it must sit at `<sdk>/cmdline-tools/latest`.
   The pre-existing `C:\Dev_Env\cmdline-tools` was copied there.
2. **`SDK XML version 4` warning.** The bundled cmdline-tools are older than the
   platform metadata that `sdkmanager` just wrote. Harmless today; update
   cmdline-tools when convenient.
3. **Black screenshots.** If the phone is asleep, `screencap` returns an all-black
   PNG even though the app is running. Always
   `adb shell svc power stayon true` + `adb shell input keyevent KEYCODE_WAKEUP`
   before capturing (handled by `probe.ps1`).
4. **Two adb copies.** `C:\Dev_Env\platform-tools` and
   `C:\Dev_Env\AndroidSdk\platform-tools` are both 37.0.1; the scripts pin the SDK
   one to avoid a server version mismatch later.
5. **No Node.js.** `node`/`npm` are not on `PATH`, so the cross-language parity
   pipeline (§10.1 of the plan) cannot run yet. Install Node 24 before P3.
6. **PowerShell versions.** Windows PowerShell 5.1 was the only shell at scaffold time,
   so every script in `tools/agent/` targets 5.1 (`#requires -Version 5.1`). PowerShell 7.6.9
   is now installed as well and runs them unchanged — avoid PS7-only syntax such as `??`,
   `-Parallel`, or ternary `? :` so both keep working.
7. **Reserved `$pid`.** In PowerShell `$pid` is read-only; a script that binds it dies with
   `无法覆盖变量 PID，因为该变量为只读变量`. Use `$appPid`.
8. **An open notification shade hides the app.** A stray swipe leaves
   `mCurrentFocus=Window{... NotificationShade}` and every later assertion fails with
   "activity not focused" even though `am start` reported `Status: ok`. `probe.ps1` and
   `flow.ps1` now run `cmd statusbar collapse` before launching.
9. **Assertions must poll.** After tapping submit, the button shows a spinner until the
   network returns; a single dump right after the tap sees no error text yet. `flow.ps1`
   polls `-ExpectTimeoutSeconds` (default 10 s) instead of asserting once.
10. **The keyboard covers fields on API 25.** Android 7–10 keep the window at full height
    when the IME opens, so a `LazyColumn` never scrolls the focused field into view.
    `Modifier.keyboardPadding()` (`ui/components/ImeInsets.kt`) computes the gap from
    `getWindowVisibleDisplayFrame` and must be applied to the scroll container — the auth
    screens already did; the profile page (P3 retrospective) did not.
11. **Floating dialogs do not resize for the IME either.** `setSoftInputMode(ADJUST_RESIZE)`
    on a Compose `AlertDialog` window is ignored on API 25 (the window is floating, the
    system only pans it), so a button below a text field ends up under the keyboard. The
    report dialog now submits from the keyboard's Done action (`ImeAction.Done`).
12. **`java.time` needs desugaring.** `LocalDate`/`Instant` work on API 25 only because
    `coreLibraryDesugaring` is enabled; removing it breaks the profile's age line and the
    reminder scheduling at runtime, not at compile time.

## First-build cost (cold)

| Step | Time |
| --- | --- |
| Gradle wrapper bootstrap | 3m 59s |
| `:app:assembleDebug` (downloads AGP/Kotlin/Compose) | 2m 07s |
| Incremental `assembleDebug` | ~20s |

