# CalNyx

**Kotlin + Jetpack Compose + Room** — a fast, lightweight, offline-first
calculator with a set of quiet everyday tools built in. Everything is
stored on the phone; the only network use is the manual update check.

## Features

### Calculators
- **Normal** — everyday calculator with history and Ans
- **Scientific** — advanced functions, pull the keypad down to reveal them
- **CalTape** — tape calculator with sheets and totals, saved automatically
- **Converter** — length, weight, volume and more
- **Base System** — binary, decimal, octal and hex
- **ICT Calculator** — binary arithmetic for ICT study
- **History** — past calculations, kept in Room

### Tools
- **Third Eye** — front/back camera recording and screen recording with
  drawing tools. Videos stay inside the app, in folders you can rename,
  move and export to the gallery.
- **Clipboard** — copied text and images saved offline, automatically.
- **Black Hole** — a hidden vault for photos, videos, documents and audio,
  opened from the calculator with a secret calculation. It closes itself
  the moment you leave the app.
- **App Lock** — lock any app; opening it shows the calculator until the
  secret code is entered.
- **Moan** — ringer modes and media/ringtone/alarm/call volumes.
- **Hardcore** — power menu, lock screen, screen-orientation lock and the
  floating ball.
- **Network** — network switcher and Open in WhatsApp.
- **Floating ball** — a small ball over other apps that opens a quick panel.
- Dark / light theme, remembered between launches.
- Manual update check from the menu (never automatic on launch).

> Screen Share and Camera Live were removed in December 2026. There is no
> live streaming of your screen or camera anywhere in the app.

## Permissions

Nothing is asked on first open. A feature asks only when you use it:

| Permission | Asked when | Why |
|---|---|---|
| Camera, Microphone | First Third Eye recording | Record video, with sound if you allow it |
| Notifications | First recording (Android 13+) | Show the recording status |
| Photos, videos & audio | From About, if you grant it | Find and remove originals when moving files into the vault |
| Display over other apps | Turning the floating ball on | Show the ball over other apps |
| Accessibility | Setting up App Lock | Detect a locked app opening |
| Notification access | Setting up App Lock | Hide locked apps' notifications |
| Modify system settings | Locking orientation | Hold the rotation everywhere |
| Do Not Disturb access | Switching to Silent | Change the ringer mode |
| Install app updates | Installing an update | Install CalNyx's own update |
| Ignore battery optimization | From About, if you grant it | Keep background tools running |

The full list, with Grant buttons, is in **About this app** in the menu.
Unused permissions (Vibrate, Read phone state, data-sync foreground
service) were removed from the manifest in December 2026.

## Welcome

First open shows a short 6-page introduction — swipe or tap Next. It asks
for no permissions and can be skipped at any time.

## App icon

The black **N** logo on white, at medium size inside the adaptive-icon
safe zone, with matching legacy and round icons for every density.

## Build

Requirements: JDK 17 and Android SDK 37.2 (AGP 9.5.3, Gradle 9.9.4, Kotlin 2.5.0).

```bash
./gradlew assembleDebug
```

The debug APK lands in `app/build/outputs/apk/debug/`.
`minSdk` is 26 (Android 8), `targetSdk` is 35, `compileSdk` is 37.2 (Compose UI 1.13.1 needs 37.1+). Library versions are pinned explicitly in `app/build.gradle.kts` (no Compose BOM).

Version name comes from the latest git tag (`vX.Y.Z`) and version code
from the commit count, so a release is: commit → tag → build → push.
See `RELEASE.md` and `release.sh` for the release flow.

## Project structure

```
app/src/main/java/com/calnyx/app/
├── applock/      App Lock (accessibility + notification hiding)
├── ball/         Floating ball service and its panel
├── blackhole/    Hidden vault
├── calculator/   The six calculators and history
├── clipboard/    Clipboard history and background listener
├── core/         MainActivity, Application, theme preference
├── data/         Room entities, DAO, database, repository
├── hardcore/     Power, orientation lock
├── moan/         Sound controls
├── navigation/   Drawer, routes, About dialog
├── network/      Network switcher, Open in WhatsApp
├── onboarding/   First-run welcome and the permission list
├── spy/          Third Eye recorder (camera + screen) and its store
├── theme/        Material 3 colours and typography
└── update/       Manual update check and install
```

## Tech stack

- Kotlin, Jetpack Compose + Material 3, Navigation Compose
- Room for history, worksheets, clipboard and navigation state
- ViewModel + StateFlow, coroutines
- exp4j for expression evaluation
- Release builds are minified and resource-shrunk with R8
