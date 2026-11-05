# Dev environment — verified 2026-11-05

Everything below was verified by building and launching the P0 smoke APK on the
physical device. No Android Studio is used anywhere.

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
| Device | Sony XQ-CC54 (Xperia 10 IV), Android 14 / API 34, 1080×2520 @420dpi, Magisk root (`uid=0`, `context=u:r:magisk:s0`) |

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
```

Artifacts land in `tools/agent/out/` (gitignored).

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
6. **Only Windows PowerShell 5.1.** There is no `pwsh` 7 on this machine, so every
   script in `tools/agent/` targets 5.1 (`#requires -Version 5.1`) — avoid PS7-only
   syntax such as `??`, `-Parallel`, or ternary `? :`.

## First-build cost (cold)

| Step | Time |
| --- | --- |
| Gradle wrapper bootstrap | 3m 59s |
| `:app:assembleDebug` (downloads AGP/Kotlin/Compose) | 2m 07s |
| Incremental `assembleDebug` | ~20s |
