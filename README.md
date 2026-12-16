# Simple screen lock

Minimal Android app with no UI that locks the screen immediately while keeping biometric unlock working.

## How it works
Turns on its Accessibility Service, locks the screen, and disables the service right away.

## Install
Download `app-release.apk` from GitHub Actions, then run via USB:

```bash
adb install app-release.apk
adb shell pm grant io.github.bagau.screenlock android.permission.WRITE_SECURE_SETTINGS
```

If Android blocks the service, allow restricted settings:

```bash
adb shell appops set io.github.bagau.screenlock ACCESS_RESTRICTED_SETTINGS allow
```

## Use
Tap the **Simple screen lock** app icon or add the **Lock screen** Quick Settings tile.
